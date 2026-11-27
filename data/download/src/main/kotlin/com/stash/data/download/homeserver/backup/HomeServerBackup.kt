package com.stash.data.download.homeserver.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import com.stash.core.data.db.BackupExportScope
import com.stash.core.data.db.BackupImportScope
import com.stash.core.data.db.DatabaseBackupManager
import com.stash.data.download.homeserver.HomeServerConfig
import com.stash.data.download.homeserver.HomeServerStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody

/** What the server holds for this person. */
data class ServerBackupInfo(val exists: Boolean, val updatedAtMs: Long?, val sizeBytes: Long?)

/**
 * Stash Home: the person's whole Stash (library, history, playlists, settings and logins) copied to
 * the home server, sealed with their password ([BackupCrypto]). Everything stays on the phone as
 * well: the phone works the same with the server down, and the next upload carries the changes once
 * it is back ([HomeServerBackupWorker] retries with backoff).
 *
 * The archive is a zip of Stash's own backup ([DatabaseBackupManager], the same file Settings ›
 * Backup makes) and `logins.json` ([LoginVault]).
 */
@Singleton
class HomeServerBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    sharedHttp: OkHttpClient,
    private val store: HomeServerStore,
    private val backupManager: DatabaseBackupManager,
    private val loginVault: LoginVault,
) {
    private val http = sharedHttp.newBuilder()
        .connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS, okhttp3.ConnectionSpec.CLEARTEXT))
        .readTimeout(java.time.Duration.ofMinutes(10))
        .writeTimeout(java.time.Duration.ofMinutes(10))
        .build()
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val random = SecureRandom()

    /** Makes and uploads a backup. Null when it worked, else why not (the worker then retries). */
    suspend fun upload(): String? = lock.withLock {
        withContext(Dispatchers.IO) {
            val cfg = store.current()
            if (!cfg.isConnected) return@withContext "Not signed in to a home server"
            val work = File(context.cacheDir, "homeserver-backup").apply { deleteRecursively(); mkdirs() }
            try {
                val stash = File(work, "stash-backup.zip")
                backupManager.exportDatabase(Uri.fromFile(stash), BackupExportScope.EVERYTHING).getOrElse {
                    return@withContext "Couldn't make the backup: ${it.message}"
                }
                val bundle = File(work, "bundle.zip")
                ZipOutputStream(bundle.outputStream().buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry("stash-backup.zip")); stash.inputStream().use { it.copyTo(zip) }; zip.closeEntry()
                    zip.putNextEntry(ZipEntry("logins.json")); zip.write(loginVault.export()); zip.closeEntry()
                }
                val sealed = File(work, "backup.bin")
                BackupCrypto.encrypt(bundle, sealed, cfg.password)
                val request = authed(cfg, "/v1/backup")?.put(sealed.asRequestBody(OCTET))?.build()
                    ?: return@withContext "Bad server address"
                http.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext "Server said ${resp.code}"
                    val status = runCatching {
                        json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject["subsonic-response"]
                            ?.jsonObject?.get("status")?.jsonPrimitive?.content
                    }.getOrNull()
                    if (status != "ok") return@withContext "The server didn't store the backup"
                }
                store.recordBackup(System.currentTimeMillis())
                Log.i(TAG, "backup uploaded (${sealed.length()} bytes)")
                null
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "backup upload failed: ${e.message}")
                e.message ?: e.javaClass.simpleName
            } finally {
                work.deleteRecursively()
            }
        }
    }

    /** What the server holds, or null when it can't be reached. */
    suspend fun info(config: HomeServerConfig? = null): ServerBackupInfo? = withContext(Dispatchers.IO) {
        val cfg = config ?: store.current()
        if (!cfg.isConnected) return@withContext null
        runCatching {
            val request = authed(cfg, "/v1/backup/meta")?.get()?.build() ?: return@runCatching null
            http.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val o = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject["subsonic-response"]
                    ?.jsonObject?.get("stashBackup")?.jsonObject ?: return@runCatching null
                ServerBackupInfo(
                    exists = o["exists"]?.jsonPrimitive?.booleanOrNull == true,
                    updatedAtMs = o["updatedAt"]?.jsonPrimitive?.content?.toDoubleOrNull()?.toLong(),
                    sizeBytes = o["size"]?.jsonPrimitive?.longOrNull,
                )
            }
        }.getOrNull()
    }

    /**
     * Replaces this phone's Stash with the server's backup: library, settings and logins. Null when
     * it worked (the app must then restart, [needsRestart]); else why not, with nothing changed.
     */
    suspend fun restore(merge: Boolean = false): String? = lock.withLock {
        withContext(Dispatchers.IO) {
            val cfg = store.current()
            if (!cfg.isConnected) return@withContext "Not signed in to a home server"
            val work = File(context.cacheDir, "homeserver-restore").apply { deleteRecursively(); mkdirs() }
            try {
                val sealed = File(work, "backup.bin")
                val request = authed(cfg, "/v1/backup")?.get()?.build() ?: return@withContext "Bad server address"
                http.newCall(request).execute().use { resp ->
                    if (resp.code == 404) return@withContext "There's no backup on the server yet"
                    if (!resp.isSuccessful) return@withContext "Server said ${resp.code}"
                    // A Subsonic error (no backup yet) comes back as JSON, not the backup's bytes.
                    if (resp.header("Content-Type").orEmpty().contains("json")) return@withContext "There's no backup on the server yet"
                    sealed.outputStream().use { out -> resp.body!!.byteStream().copyTo(out) }
                }
                val bundle = File(work, "bundle.zip")
                runCatching { BackupCrypto.decrypt(sealed, bundle, cfg.password) }
                    .getOrElse { return@withContext "The backup didn't open with this password" }
                val stash = File(work, "stash-backup.zip")
                var logins: ByteArray? = null
                ZipInputStream(bundle.inputStream().buffered()).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        when (e.name) {
                            "stash-backup.zip" -> stash.outputStream().use { zip.copyTo(it) }
                            "logins.json" -> logins = zip.readBytes()
                        }
                        e = zip.nextEntry
                    }
                }
                if (!stash.exists()) return@withContext "The backup is incomplete"
                if (merge) {
                    // Merge: the backup's songs, playlists and likes join this phone's library, in place
                    // and without a restart; settings stay this phone's. Logins are written now.
                    backupManager.importDatabase(Uri.fromFile(stash), BackupImportScope.LIBRARY_MERGE).getOrElse {
                        return@withContext "Couldn't merge: ${it.message}"
                    }
                    logins?.let { runCatching { loginVault.import(it) } }
                    return@withContext null
                }
                backupManager.importDatabase(Uri.fromFile(stash), BackupImportScope.EVERYTHING_REPLACE).getOrElse {
                    return@withContext "Couldn't restore: ${it.message}"
                }
                // The settings files were just swapped under the running app: its in-memory copies are
                // stale, and writing through them now would undo the restore. The logins and this
                // sign-in wait outside the restored folders, and [applyPendingAfterRestart] writes them
                // on the next start, which the caller triggers now.
                pendingFile.writeText(
                    json.encodeToString(
                        Pending.serializer(),
                        Pending(cfg.url, cfg.username, cfg.password, logins?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }),
                    ),
                )
                null
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "restore failed: ${e.message}")
                e.message ?: e.javaClass.simpleName
            } finally {
                work.deleteRecursively()
            }
        }
    }

    @kotlinx.serialization.Serializable
    private data class Pending(val url: String, val user: String, val password: String, val logins: String?)

    /** Outside the folders a restore replaces, and never backed up (Android's no-backup dir). */
    private val pendingFile get() = File(context.noBackupFilesDir, "homeserver-restore-pending.json")

    /** Call once at app start, before anything signs in: finishes a restore made before the restart. */
    suspend fun applyPendingAfterRestart() = withContext(Dispatchers.IO) {
        val file = pendingFile
        if (!file.exists()) return@withContext
        runCatching {
            val p = json.decodeFromString(Pending.serializer(), file.readText())
            store.connect(p.url, p.user, p.password)
            store.settleSignIn()
            p.logins?.let { loginVault.import(android.util.Base64.decode(it, android.util.Base64.NO_WRAP)) }
            Log.i(TAG, "restore finished: sign-in and logins applied")
        }.onFailure { Log.w(TAG, "restore follow-up failed: ${it.message}") }
        file.delete()
    }

    /**
     * The Stash Home server's `stashBackup` endpoint, on the server's own address, signed in as
     * this person (Subsonic token auth). [path] picks the call: "/v1/backup" or "/v1/backup/meta".
     */
    private fun authed(cfg: HomeServerConfig, path: String): Request.Builder? {
        val base = cfg.url.toHttpUrlOrNull() ?: return null
        val salt = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        val token = MessageDigest.getInstance("MD5").digest((cfg.password + salt).toByteArray()).joinToString("") { "%02x".format(it) }
        val url = base.newBuilder().addPathSegments("rest/stashBackup.view")
            .addQueryParameter("u", cfg.username).addQueryParameter("t", token).addQueryParameter("s", salt)
            .addQueryParameter("v", "1.16.1").addQueryParameter("c", "stash-home").addQueryParameter("f", "json")
            .apply { if (path.endsWith("/meta")) addQueryParameter("meta", "true") }
            .build()
        return Request.Builder().url(url)
    }

    companion object {
        const val PORT = 4600
        private const val TAG = "HomeServerBackup"
        private val OCTET = "application/octet-stream".toMediaType()
    }
}

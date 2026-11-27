package com.stash.data.download.homeserver.backup

import com.stash.data.download.homeserver.HomeServerConfig
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** One listen, as the server's activity log keeps it. [offline]: it played from a file on the phone. */
@Serializable
data class ActivityPlay(
    val id: Long,
    val at: Long,
    val listenedMs: Long? = null,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0,
    val offline: Boolean = false,
)

/** Sends plays to the Stash Home service's activity log (`POST /v1/plays`), which feeds its web dashboard. */
@Singleton
class ActivityUploader @Inject constructor(sharedHttp: OkHttpClient) {
    private val http = sharedHttp.newBuilder()
        .connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS, okhttp3.ConnectionSpec.CLEARTEXT))
        .build()
    private val json = Json { encodeDefaults = true }
    private val random = SecureRandom()

    /** True when the server stored them. */
    suspend fun send(cfg: HomeServerConfig, plays: List<ActivityPlay>): Boolean = withContext(Dispatchers.IO) {
        val base = cfg.url.toHttpUrlOrNull() ?: return@withContext false
        val url = base.newBuilder().port(HomeServerBackup.PORT).encodedPath("/v1/plays").build()
        val salt = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        val token = MessageDigest.getInstance("MD5").digest((cfg.password + salt).toByteArray()).joinToString("") { "%02x".format(it) }
        val body = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ActivityPlay.serializer()), plays)
            .toRequestBody("application/json".toMediaType())
        runCatching {
            http.newCall(
                Request.Builder().url(url).post(body)
                    .header("x-subsonic-u", cfg.username).header("x-subsonic-t", token).header("x-subsonic-s", salt)
                    .build(),
            ).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}

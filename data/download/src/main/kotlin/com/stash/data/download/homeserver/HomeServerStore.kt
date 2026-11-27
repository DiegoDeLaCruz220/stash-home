package com.stash.data.download.homeserver

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The user's own music server: an octo-fiesta proxy in front of Navidrome, reached as a
 * Subsonic server. [url] is its base address, for example `http://100.95.181.104:5274`.
 */
data class HomeServerConfig(
    val url: String,
    val username: String,
    val password: String,
    /** Download sends the song to the server instead of saving it on the phone. */
    val downloadToServer: Boolean,
    /** A song already on the server streams from it before any other source. */
    val streamFromServer: Boolean,
) {
    val isConnected: Boolean get() = url.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

private val Context.homeServerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "home_server",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class HomeServerStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val store get() = context.homeServerDataStore

    val config: Flow<HomeServerConfig> = store.data.map { p ->
        HomeServerConfig(
            // The octo-fiesta proxy (:5274) is gone: the Stash Home server answers on Navidrome's own port.
            url = p[URL].orEmpty().replace(Regex(":5274$"), ":4533"),
            username = p[USER].orEmpty(),
            password = p[PASSWORD].orEmpty(),
            downloadToServer = p[DOWNLOAD_TO_SERVER] ?: true,
            streamFromServer = p[STREAM_FROM_SERVER] ?: true,
        )
    }

    suspend fun current(): HomeServerConfig = config.first()

    suspend fun connect(url: String, username: String, password: String) {
        store.edit {
            it[URL] = url.trim().trimEnd('/')
            it[USER] = username.trim()
            it[PASSWORD] = password
        }
    }

    suspend fun disconnect() {
        store.edit {
            it.remove(URL)
            it.remove(USER)
            it.remove(PASSWORD)
        }
    }

    /** The sign-in screen was passed: signed in, or "Use Stash without a server". */
    val signInSettled: Flow<Boolean> = store.data.map { it[SIGN_IN_SETTLED] == true }

    suspend fun settleSignIn() { store.edit { it[SIGN_IN_SETTLED] = true } }

    /** When this phone last uploaded its backup (ms), or null when it never has. */
    val lastBackupAt: Flow<Long?> = store.data.map { it[LAST_BACKUP_AT] }

    suspend fun recordBackup(atMs: Long) { store.edit { it[LAST_BACKUP_AT] = atMs } }

    suspend fun setDownloadToServer(on: Boolean) { store.edit { it[DOWNLOAD_TO_SERVER] = on } }

    suspend fun setStreamFromServer(on: Boolean) { store.edit { it[STREAM_FROM_SERVER] = on } }

    private companion object {
        val URL = stringPreferencesKey("url")
        val USER = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val DOWNLOAD_TO_SERVER = booleanPreferencesKey("download_to_server")
        val STREAM_FROM_SERVER = booleanPreferencesKey("stream_from_server")
        val SIGN_IN_SETTLED = booleanPreferencesKey("sign_in_settled")
        val LAST_BACKUP_AT = androidx.datastore.preferences.core.longPreferencesKey("last_backup_at")
    }
}

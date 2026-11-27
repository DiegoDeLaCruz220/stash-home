package com.stash.data.download.homeserver.backup

import android.content.Context
import android.util.Log
import com.stash.core.data.db.StashDatabase
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Stash Home: the person's likes, plays and playlists, copied into their own Navidrome account so
 * they show in every player and on every device. It compares this phone's library with what it
 * last sent, so it works the same after days offline: the phone keeps everything, and this sends
 * what changed once the server answers again. Only songs saved on the server can be starred,
 * counted or listed there; the rest wait until they are.
 */
@Singleton
class NavidromeSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: StashDatabase,
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val activity: ActivityUploader,
) {
    @Serializable
    private data class State(
        val user: String = "",
        /** Server song ids this phone has starred. */
        val starred: Set<String> = emptySet(),
        /** The last listening event sent as a play. */
        val lastPlayId: Long = 0,
        /** The last listening event sent to the activity log (every play, whatever its source). */
        val lastActivityId: Long = 0,
        /** "title|artist" to server song id, or "" for "not on the server" (asked again later). */
        val songIds: Map<String, String> = emptyMap(),
        /** Local playlist id to the server playlist's songs last sent, so unchanged ones aren't sent again. */
        val playlistSongs: Map<Long, List<String>> = emptyMap(),
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val file get() = File(context.filesDir, "homeserver-navidrome-sync.json")
    private val lock = Mutex()

    /** Null when everything that could be sent was; else why it stopped (the worker retries). */
    suspend fun run(): String? = lock.withLock {
        withContext(Dispatchers.IO) {
            val cfg = store.current()
            if (!cfg.isConnected) return@withContext null
            if (client.ping() != null) return@withContext "Server unreachable"
            var state = load().let { if (it.user != cfg.username) State(user = cfg.username) else it }
            val known = state.songIds.toMutableMap()

            suspend fun serverId(title: String, artist: String, durationMs: Long): String? {
                val key = "${title.lowercase()}|${artist.lowercase()}"
                known[key]?.let { return it.ifEmpty { null } }
                val id = client.findOwned(artist, title, (durationMs / 1000).toInt())?.id
                known[key] = id.orEmpty()
                return id
            }

            // Every play, whatever it streamed from → the server's activity log (the family dashboard).
            while (true) {
                val plays = rows(
                    "SELECT e.id, e.started_at, e.listened_ms, t.title, t.artist, t.album, t.duration_ms, " +
                        "CASE WHEN t.file_path IS NOT NULL THEN 1 ELSE 0 END FROM listening_events e " +
                        "JOIN tracks t ON t.id = e.track_id WHERE e.id > ${state.lastActivityId} " +
                        "AND e.origin_device IS NULL ORDER BY e.id LIMIT 500",
                ) {
                    ActivityPlay(
                        id = it.getLong(0), at = it.getLong(1), listenedMs = if (it.isNull(2)) null else it.getLong(2),
                        title = it.getString(3), artist = it.getString(4), album = it.getString(5),
                        durationMs = it.getLong(6), offline = it.getInt(7) == 1,
                    )
                }
                if (plays.isEmpty()) break
                if (!activity.send(cfg, plays)) { save(state); return@withContext "Activity not sent" }
                state = state.copy(lastActivityId = plays.last().id)
                save(state)
            }

            // Likes → favorites.
            val liked = rows(
                "SELECT DISTINCT t.title, t.artist, t.duration_ms FROM tracks t " +
                    "JOIN playlist_tracks pt ON pt.track_id = t.id JOIN playlists p ON p.id = pt.playlist_id " +
                    "WHERE p.type = 'LIKED_SONGS' AND pt.removed_at IS NULL",
            ) { Triple(it.getString(0), it.getString(1), it.getLong(2)) }
            val likedIds = liked.mapNotNull { (t, a, d) -> serverId(t, a, d) }.toSet()
            val toStar = likedIds - state.starred
            val toUnstar = state.starred - likedIds
            if (!client.setStarred(toStar.toList(), true) || !client.setStarred(toUnstar.toList(), false)) {
                save(state.copy(songIds = known)); return@withContext "Likes not sent"
            }
            state = state.copy(starred = likedIds, songIds = known)
            save(state)

            // Plays → history and play counts.
            while (true) {
                val plays = rows(
                    "SELECT e.id, e.started_at, t.title, t.artist, t.duration_ms FROM listening_events e " +
                        "JOIN tracks t ON t.id = e.track_id WHERE e.id > ${state.lastPlayId} " +
                        "AND e.completed_at IS NOT NULL AND e.origin_device IS NULL ORDER BY e.id LIMIT 200",
                ) { listOf(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getLong(4)) }
                if (plays.isEmpty()) break
                for (p in plays) {
                    val id = serverId(p[2] as String, p[3] as String, p[4] as Long)
                    if (id != null && !client.scrobble(id, p[1] as Long)) {
                        save(state.copy(songIds = known)); return@withContext "Plays not sent"
                    }
                    state = state.copy(lastPlayId = p[0] as Long)
                }
                save(state.copy(songIds = known))
            }

            // Playlists (your own, and the ones synced from Spotify or YouTube Music) → playlists of the same name.
            val serverLists = client.playlists() ?: return@withContext "Playlists not read"
            val lists = rows("SELECT id, name FROM playlists WHERE is_active = 1 AND type NOT IN ('LIKED_SONGS', 'STASH_MIX')") {
                it.getLong(0) to it.getString(1)
            }
            val sent = state.playlistSongs.toMutableMap()
            for ((localId, name) in lists) {
                val songs = rows(
                    "SELECT t.title, t.artist, t.duration_ms FROM playlist_tracks pt JOIN tracks t ON t.id = pt.track_id " +
                        "WHERE pt.playlist_id = $localId AND pt.removed_at IS NULL ORDER BY pt.position",
                ) { Triple(it.getString(0), it.getString(1), it.getLong(2)) }
                    .mapNotNull { (t, a, d) -> serverId(t, a, d) }.distinct()
                if (songs.isEmpty() || sent[localId] == songs) continue
                if (!client.savePlaylist(name, serverLists[name], songs)) {
                    save(state.copy(songIds = known, playlistSongs = sent)); return@withContext "Playlist '$name' not sent"
                }
                sent[localId] = songs
            }
            save(state.copy(songIds = known, playlistSongs = sent))
            null
        }
    }

    /** Forget "not on the server" answers, so songs saved since are found. */
    suspend fun forgetMisses() = lock.withLock {
        val s = load()
        save(s.copy(songIds = s.songIds.filterValues { it.isNotEmpty() }))
    }

    private fun <T> rows(sql: String, map: (android.database.Cursor) -> T): List<T> =
        database.openHelper.readableDatabase.query(sql).use { c ->
            buildList { while (c.moveToNext()) add(map(c)) }
        }

    private fun load(): State = runCatching { json.decodeFromString<State>(file.readText()) }.getOrDefault(State())

    private fun save(state: State) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(State.serializer(), state))
            tmp.renameTo(file)
        }.onFailure { Log.w("NavidromeSync", "state not saved: ${it.message}") }
    }
}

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
    private val qobuz: com.stash.data.download.lossless.qbdlx.QbdlxQobuzSource,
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

            /**
             * The server's song for a track: its library file, or else the server's entry for it as a
             * streamed song (Qobuz match first, YouTube video otherwise). Value "kind|id"; kind is
             * "server", "qobuz" or "youtube", for each play's source.
             */
            suspend fun serverRef(r: Row): Pair<String, String>? {
                val key = "${r.title.lowercase()}|${r.artist.lowercase()}"
                // A cached answer: "kind|id", or "" for none. (A bare id is from the octo-fiesta days: asked again.)
                known[key]?.takeIf { it.isEmpty() || '|' in it }?.let { v ->
                    return v.takeIf { it.isNotEmpty() }?.split("|", limit = 2)?.let { it[0] to it[1] }
                }
                val owned = client.findOwned(r.artist, r.title, (r.durationMs / 1000).toInt())
                val ref: Pair<String, String>? = if (owned != null) {
                    "server" to owned.id
                } else {
                    val q = runCatching { qobuz.matchCatalog(r.query()) }.getOrNull()?.takeIf { it.id != 0L }
                    val ext = if (q != null) {
                        client.externalSong("qobuz", q.id.toString(), r.title, r.artist, r.album, r.isrc, (r.durationMs / 1000).toInt(), q.album?.image?.large)
                            ?.let { "qobuz" to it.id }
                    } else null
                    ext ?: r.youtubeId?.takeIf { it.isNotBlank() }?.let { vid ->
                        client.externalSong("youtube", vid, r.title, r.artist, r.album, r.isrc, (r.durationMs / 1000).toInt(), r.artUrl)
                            ?.let { "youtube" to it.id }
                    }
                }
                known[key] = ref?.let { "${it.first}|${it.second}" }.orEmpty()
                return ref
            }

            // Likes → favorites.
            val liked = rows("SELECT DISTINCT $ROW_COLUMNS FROM tracks t " +
                "JOIN playlist_tracks pt ON pt.track_id = t.id JOIN playlists p ON p.id = pt.playlist_id " +
                "WHERE p.type = 'LIKED_SONGS' AND pt.removed_at IS NULL", ::row)
            val likedIds = liked.mapNotNull { serverRef(it)?.second }.toSet()
            val toStar = likedIds - state.starred
            val toUnstar = state.starred - likedIds
            if (!client.setStarred(toStar.toList(), true) || !client.setStarred(toUnstar.toList(), false)) {
                save(state.copy(songIds = known)); return@withContext "Likes not sent"
            }
            state = state.copy(starred = likedIds, songIds = known)
            save(state)

            // Every play, whatever it came from → the person's history and play counts on the server,
            // with its source (a file on the phone counts as "phone").
            while (true) {
                val plays = rows(
                    "SELECT e.id, e.started_at, $ROW_COLUMNS FROM listening_events e " +
                        "JOIN tracks t ON t.id = e.track_id WHERE e.id > ${state.lastPlayId} " +
                        "AND e.completed_at IS NOT NULL AND e.origin_device IS NULL ORDER BY e.id LIMIT 200",
                ) { c -> Triple(c.getLong(0), c.getLong(1), row(c, offset = 2)) }
                if (plays.isEmpty()) break
                for ((eventId, startedAt, r) in plays) {
                    val ref = serverRef(r)
                    if (ref != null) {
                        val source = if (r.onPhone) "phone" else ref.first
                        if (!client.scrobble(ref.second, startedAt, source)) {
                            save(state.copy(songIds = known)); return@withContext "Plays not sent"
                        }
                    }
                    state = state.copy(lastPlayId = eventId)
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
                    "SELECT $ROW_COLUMNS FROM playlist_tracks pt JOIN tracks t ON t.id = pt.track_id " +
                        "WHERE pt.playlist_id = $localId AND pt.removed_at IS NULL ORDER BY pt.position", ::row,
                ).mapNotNull { serverRef(it)?.second }.distinct()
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

    /** A library row as the sync reads it. */
    private data class Row(
        val title: String, val artist: String, val album: String?, val durationMs: Long,
        val isrc: String?, val youtubeId: String?, val artUrl: String?, val onPhone: Boolean,
    ) {
        fun query() = com.stash.data.download.lossless.TrackQuery(
            artist = artist, title = title, album = album?.takeIf { it.isNotBlank() }, isrc = isrc,
            durationMs = durationMs.takeIf { it > 0 },
        )
    }

    private fun row(c: android.database.Cursor): Row = row(c, 0)

    private fun row(c: android.database.Cursor, offset: Int): Row = Row(
        title = c.getString(offset), artist = c.getString(offset + 1), album = c.getString(offset + 2),
        durationMs = c.getLong(offset + 3), isrc = c.getString(offset + 4), youtubeId = c.getString(offset + 5),
        artUrl = c.getString(offset + 6), onPhone = !c.isNull(offset + 7),
    )

    private companion object {
        const val ROW_COLUMNS = "t.title, t.artist, t.album, t.duration_ms, t.isrc, t.youtube_id, t.album_art_url, t.file_path"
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

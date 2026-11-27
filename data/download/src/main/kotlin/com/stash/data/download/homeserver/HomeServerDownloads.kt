package com.stash.data.download.homeserver

import android.util.Log
import com.stash.core.data.sync.TrackDownloadOutcome
import com.stash.core.model.Track
import com.stash.data.download.lossless.TrackQuery
import com.stash.data.download.lossless.forLibrarySource
import com.stash.data.download.lossless.qbdlx.QbdlxQobuzSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends a Download to the home server. The song is matched on Qobuz with Stash's own matcher
 * (ISRC first, then artist and title), and its Qobuz id is starred on the server, which makes
 * octo-fiesta download it from Qobuz into Navidrome.
 */
@Singleton
class HomeServerDownloads @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val qobuz: QbdlxQobuzSource,
    private val library: HomeServerLibrary,
) {
    /**
     * [TrackDownloadOutcome.SentToServer] when the server took the song, or null when the phone
     * should download it as usual: no server, the option off, or no Qobuz match. A server that
     * refuses is a failure, so the song is retried instead of quietly landing on the phone.
     */
    /** Songs whose next Download goes to the phone ("Download to phone" in a song's menu). */
    private val phoneOnce = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun downloadNextToPhone(title: String, artist: String) { phoneOnce += HomeServerLibrary.keyOf(title, artist) }

    /** "Download to server" from a song's menu, whatever the Settings switch says. Null when sent, else why not. */
    suspend fun sendNow(track: Track): String? {
        if (!store.current().isConnected) return "Not signed in to a home server"
        val match = runCatching { qobuz.matchCatalog(queryFor(track)) }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            .getOrNull()
        if (match == null || match.id == 0L) return "Qobuz doesn't have this song"
        if (!client.starQobuzSong(match.id)) return "Your server didn't take the song"
        library.markSaved(track.title, track.artist)
        return null
    }

    suspend fun trySend(track: Track): TrackDownloadOutcome? {
        if (phoneOnce.remove(HomeServerLibrary.keyOf(track.title, track.artist))) return null
        val cfg = store.current()
        if (!cfg.isConnected || !cfg.downloadToServer) return null
        val match = runCatching { qobuz.matchCatalog(queryFor(track)) }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            .getOrNull()
        if (match == null || match.id == 0L) {
            Log.i(TAG, "no Qobuz match for '${track.artist} - ${track.title}', downloading on the phone")
            return null
        }
        return if (client.starQobuzSong(match.id)) {
            library.markSaved(track.title, track.artist)
            TrackDownloadOutcome.SentToServer("ext-qobuz-song-${match.id}")
        } else {
            TrackDownloadOutcome.Failed("The home server did not accept the song")
        }
    }

    /** True when Download should go to the server right now. */
    suspend fun active(): Boolean = store.current().let { it.isConnected && it.downloadToServer }

    /** Saves a Qobuz album, by its own id, on the server in one request. */
    suspend fun sendAlbum(qobuzAlbumId: String): Boolean =
        qobuzAlbumId.isNotBlank() && active() && client.starQobuzAlbum(qobuzAlbumId)

    /**
     * Saves the album a song belongs to (a YouTube Music album page has no Qobuz id): its first
     * song is matched on Qobuz, and that match's album id is sent. Null when nothing matched or
     * the server refused, so the caller can fall back to one song at a time.
     */
    suspend fun sendAlbumOf(artist: String, title: String, album: String?, durationMs: Long?): String? {
        if (!active()) return null
        val query = TrackQuery(artist = artist, title = title, album = album?.takeIf { it.isNotBlank() }, durationMs = durationMs?.takeIf { it > 0 })
        val albumId = runCatching { qobuz.matchCatalog(query) }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
            .getOrNull()?.album?.id?.takeIf { it.isNotBlank() } ?: return null
        return albumId.takeIf { client.starQobuzAlbum(it) }
    }

    private fun queryFor(track: Track): TrackQuery = TrackQuery(
        artist = track.artist,
        title = track.title,
        album = track.album.takeIf { it.isNotBlank() },
        isrc = track.isrc,
        durationMs = track.durationMs.takeIf { it > 0 },
        explicit = track.explicit,
        spotifyUri = track.spotifyUri,
        trackId = track.id,
    ).forLibrarySource(track.source, track.musicVideoType, hasVideoId = !track.youtubeId.isNullOrBlank())

    private companion object { const val TAG = "HomeServer" }
}

package com.stash.core.media.streaming

import android.util.Log
import com.stash.core.data.db.entity.TrackEntity
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerStore
import com.stash.data.download.lossless.TrackQuery
import com.stash.data.download.lossless.qbdlx.QbdlxQobuzSource
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Stash Home: every stream goes through the user's own server first.
 *
 * 1. A song saved on the server (Navidrome) plays from it ([ORIGIN]).
 * 2. Any other song is matched on Qobuz and streamed BY the server ([ORIGIN_QOBUZ]): octo-fiesta
 *    fetches it from Qobuz with the server's own account, at the best quality, and plays it while
 *    it downloads. The phone never talks to Qobuz or YouTube for it.
 *
 * Only when the server is off, unreachable, or Qobuz has no match does the usual chain (Qobuz on
 * the phone, Tidal, YouTube) run, so music keeps playing without the server.
 */
@Singleton
class HomeServerStreams @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val qobuz: QbdlxQobuzSource,
) {
    /** Songs with no server answer recently, so a skip-through doesn't ask again. */
    private val misses = ConcurrentHashMap<Long, Long>()

    /** Server reachability, checked at most every [REACH_TTL_MS], so a dead server costs one short wait. */
    @Volatile private var reachableUntil = 0L
    @Volatile private var unreachableUntil = 0L

    suspend fun find(track: TrackEntity): StreamUrl? {
        val cfg = store.current()
        if (!cfg.isConnected || !cfg.streamFromServer) return null
        val now = System.currentTimeMillis()
        if (now < unreachableUntil) return null
        misses[track.id]?.let { if (now - it < MISS_TTL_MS) return null }
        if (now > reachableUntil) {
            val alive = withTimeoutOrNull(PING_DEADLINE_MS) { client.ping() == null } == true
            if (!alive) { unreachableUntil = now + REACH_TTL_MS; return null }
            reachableUntil = now + REACH_TTL_MS
        }

        // 1. Already saved on the server.
        val owned = withTimeoutOrNull(LOOKUP_DEADLINE_MS) {
            client.findOwned(track.artist, track.title, (track.durationMs / 1000).toInt())
        }
        if (owned != null) {
            val url = client.streamUrl(owned.id) ?: return null
            Log.i(TAG, "'${track.artist} - ${track.title}' from the home server's library")
            return StreamUrl(url = url, expiresAtMs = now + STREAM_TTL_MS, origin = ORIGIN)
        }

        // 2. Streamed by the server from Qobuz.
        val match = withTimeoutOrNull(MATCH_DEADLINE_MS) {
            runCatching {
                qobuz.matchCatalog(
                    TrackQuery(
                        artist = track.artist,
                        title = track.title,
                        album = track.album.takeIf { it.isNotBlank() },
                        isrc = track.isrc,
                        durationMs = track.durationMs.takeIf { it > 0 },
                        explicit = track.explicit,
                        trackId = track.id,
                    ),
                )
            }.getOrNull()
        }
        if (match == null || match.id == 0L) {
            misses[track.id] = now
            return null
        }
        // The server keeps the song as a track of its own (so this play counts there like any other),
        // and streams it from Qobuz with its own account.
        val song = withTimeoutOrNull(LOOKUP_DEADLINE_MS) {
            client.externalSong(
                source = "qobuz", sourceId = match.id.toString(), title = track.title, artist = track.artist,
                album = track.album, isrc = track.isrc, durationSec = (track.durationMs / 1000).toInt(),
                coverUrl = match.album?.image?.large,
            )
        } ?: return null
        val url = client.streamUrl(song.id) ?: return null
        Log.i(TAG, "'${track.artist} - ${track.title}' streamed by the home server from Qobuz")
        return StreamUrl(
            url = url,
            expiresAtMs = now + STREAM_TTL_MS,
            codec = "flac",
            bitsPerSample = match.maximumBitDepth.takeIf { it > 0 },
            sampleRateHz = (match.maximumSamplingRate * 1000).toInt().takeIf { it > 0 },
            coverArtUrl = match.album?.image?.large,
            origin = ORIGIN_QOBUZ,
        )
    }

    companion object {
        const val ORIGIN = "homeserver"
        const val ORIGIN_QOBUZ = "homeserver_qobuz"
        private const val TAG = "HomeServer"
        private const val PING_DEADLINE_MS = 2_000L
        private const val LOOKUP_DEADLINE_MS = 2_500L
        private const val MATCH_DEADLINE_MS = 5_000L
        private const val REACH_TTL_MS = 60_000L
        private const val MISS_TTL_MS = 10 * 60 * 1000L
        private const val STREAM_TTL_MS = 6 * 60 * 60 * 1000L
    }
}

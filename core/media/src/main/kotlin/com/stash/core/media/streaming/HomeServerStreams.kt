package com.stash.core.media.streaming

import android.util.Log
import com.stash.core.data.db.entity.TrackEntity
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerStore
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Stash Home: finds a song on the user's own server (Navidrome behind octo-fiesta) and streams
 * it from there. Asked before every other source, with a short deadline, so a server that is
 * off or unreachable costs at most [LOOKUP_DEADLINE_MS] before the usual chain runs.
 */
@Singleton
class HomeServerStreams @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
) {
    /** Songs looked up recently and not on the server, so a skip-through doesn't ask again. */
    private val misses = ConcurrentHashMap<Long, Long>()

    suspend fun find(track: TrackEntity): StreamUrl? {
        val cfg = store.current()
        if (!cfg.isConnected || !cfg.streamFromServer) return null
        val now = System.currentTimeMillis()
        misses[track.id]?.let { if (now - it < MISS_TTL_MS) return null }
        val song = withTimeoutOrNull(LOOKUP_DEADLINE_MS) {
            client.findOwned(track.artist, track.title, (track.durationMs / 1000).toInt())
        }
        if (song == null) {
            misses[track.id] = now
            return null
        }
        val url = client.streamUrl(song.id) ?: return null
        Log.i(TAG, "playing '${track.artist} - ${track.title}' from the home server")
        return StreamUrl(url = url, expiresAtMs = now + STREAM_TTL_MS, origin = ORIGIN)
    }

    companion object {
        const val ORIGIN = "homeserver"
        private const val TAG = "HomeServer"
        private const val LOOKUP_DEADLINE_MS = 2_500L
        private const val MISS_TTL_MS = 10 * 60 * 1000L
        private const val STREAM_TTL_MS = 6 * 60 * 60 * 1000L
    }
}

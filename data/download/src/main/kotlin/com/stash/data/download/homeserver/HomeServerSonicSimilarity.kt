package com.stash.data.download.homeserver

import com.stash.core.data.radio.SonicNeighbor
import com.stash.core.data.radio.SonicSimilarity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [SonicSimilarity] from the home server: the seed is found in the server's library, then
 * Navidrome's similar songs (answered by the AudioMuse-AI plugin) are returned.
 */
@Singleton
class HomeServerSonicSimilarity @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
) : SonicSimilarity {

    override suspend fun similarTo(artist: String, title: String, limit: Int): List<SonicNeighbor> {
        if (!store.current().isConnected) return emptyList()
        return withTimeoutOrNull(DEADLINE_MS) {
            val seed = client.findOwned(artist, title, durationSec = null) ?: return@withTimeoutOrNull emptyList()
            client.similarSongs(seed.id, limit).map { SonicNeighbor(artist = it.artist, title = it.title) }
        }.orEmpty()
    }

    private companion object { const val DEADLINE_MS = 6_000L }
}

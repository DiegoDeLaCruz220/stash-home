package com.stash.core.data.radio

/** A song that sounds like the seed, nearest first. */
data class SonicNeighbor(val artist: String, val title: String)

/**
 * Stash Home: songs that sound like a seed, from AudioMuse-AI's sonic analysis on the user's own
 * server. Empty when there is no server, the seed isn't on it, or it hasn't been analysed, and
 * the radio then builds its station from Last.fm as it always has.
 */
interface SonicSimilarity {
    suspend fun similarTo(artist: String, title: String, limit: Int): List<SonicNeighbor>

    /** No server: never any neighbors. For tests and hand-built generators. */
    object None : SonicSimilarity {
        override suspend fun similarTo(artist: String, title: String, limit: Int): List<SonicNeighbor> = emptyList()
    }
}

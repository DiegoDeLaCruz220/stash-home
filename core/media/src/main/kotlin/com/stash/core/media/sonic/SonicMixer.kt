package com.stash.core.media.sonic

import com.stash.core.data.repository.MusicRepository
import com.stash.core.media.PlayerRepository
import com.stash.core.model.MusicSource
import com.stash.core.model.Track
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerStore
import com.stash.data.download.homeserver.ServerSong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Stash Home: a mix of songs that sound like several seeds, from AudioMuse-AI on the user's
 * server. Each seed is found in the server's library, its sonic neighbors are fetched, and the
 * lists are woven together (seed, then one neighbor of each in turn) without repeats. The songs
 * play from the server ([com.stash.core.media.streaming.HomeServerStreams]).
 */
@Singleton
class SonicMixer @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val musicRepository: MusicRepository,
    private val playerRepository: PlayerRepository,
) {
    /** Null when the mix is playing, else a short line saying why it isn't. */
    suspend fun playMix(seeds: List<Track>, perSeed: Int = PER_SEED): String? {
        if (!store.current().isConnected) return "Connect your home server first"
        if (seeds.isEmpty()) return "Pick a few songs"
        val lists = coroutineScope {
            seeds.take(MAX_SEEDS).map { seed ->
                async {
                    val owned = client.findOwned(seed.artist, seed.title, (seed.durationMs / 1000).toInt())
                    if (owned == null) emptyList() else listOf(owned) + client.similarSongs(owned.id, perSeed)
                }
            }.awaitAll()
        }
        if (lists.all { it.isEmpty() }) return "None of these songs are analysed on your server yet"
        val woven = weave(lists)
        val tracks = woven.map { song -> song.toTrack().let { it.copy(id = musicRepository.ensureTrackPersisted(it)) } }
        playerRepository.setQueue(tracks, 0)
        return null
    }

    /** Round-robin over the seeds' lists, keeping each song once. */
    private fun weave(lists: List<List<ServerSong>>): List<ServerSong> {
        val seen = HashSet<String>()
        val out = ArrayList<ServerSong>()
        val longest = lists.maxOf { it.size }
        for (i in 0 until longest) {
            for (list in lists) {
                val song = list.getOrNull(i) ?: continue
                if (seen.add(song.id)) out += song
            }
        }
        return out
    }

    private fun ServerSong.toTrack() = Track(
        id = 0L,
        title = title,
        artist = artist,
        durationMs = durationSec * 1000L,
        youtubeId = null,
        source = MusicSource.YOUTUBE,
        isStreamable = true,
    )

    private companion object {
        const val PER_SEED = 15
        const val MAX_SEEDS = 10
    }
}

package com.stash.core.media.sonic

import com.stash.core.data.repository.MusicRepository
import com.stash.core.media.PlayerRepository
import com.stash.core.model.MusicSource
import com.stash.core.model.Track
import com.stash.data.download.homeserver.HomeServerClient
import com.stash.data.download.homeserver.HomeServerDownloads
import com.stash.data.download.homeserver.HomeServerStore
import com.stash.data.download.homeserver.ServerSong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What "More like this" shows: the seed, and its sonic neighbors once they arrive. */
data class SimilarSongs(val seed: Track, val songs: List<Track>?, val message: String? = null)

/**
 * Stash Home: the work behind a song menu's server options ([com.stash.core.ui.components.HomeServerActions]).
 * The app wraps it with the current sign-in for the menu, shows [similar] as a sheet and [messages] as toasts.
 */
@Singleton
class HomeServerActionsImpl @Inject constructor(
    private val store: HomeServerStore,
    private val client: HomeServerClient,
    private val downloads: HomeServerDownloads,
    private val musicRepository: MusicRepository,
    private val playerRepository: PlayerRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _similar = MutableStateFlow<SimilarSongs?>(null)
    val similar: StateFlow<SimilarSongs?> = _similar.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val connected = store.config

    fun downloadToServer(track: Track) {
        scope.launch {
            _messages.emit(downloads.sendNow(track)?.let { it } ?: "Saving \"${track.title}\" on your server")
        }
    }

    fun phoneOnly(track: Track) = downloads.downloadNextToPhone(track.title, track.artist)

    fun moreLikeThis(track: Track) {
        _similar.value = SimilarSongs(track, null)
        scope.launch {
            val owned = client.findOwned(track.artist, track.title, (track.durationMs / 1000).toInt())
            if (owned == null) {
                _similar.value = SimilarSongs(track, emptyList(), "This song isn't on your server yet. Download it to the server, then try again.")
                return@launch
            }
            val songs = client.similarSongs(owned.id, 40).map { it.toTrack() }
            _similar.value = SimilarSongs(
                track,
                songs,
                if (songs.isEmpty()) "No sound-alikes yet. Run AudioMuse-AI's analysis on your server." else null,
            )
        }
    }

    fun dismissSimilar() { _similar.value = null }

    /** Plays the list from [index]: the seed first, then its neighbors. */
    fun playSimilar(index: Int) {
        val sheet = _similar.value ?: return
        val list = listOf(sheet.seed) + sheet.songs.orEmpty()
        scope.launch {
            val persisted = list.map { t -> if (t.id != 0L) t else t.copy(id = musicRepository.ensureTrackPersisted(t)) }
            playerRepository.setQueue(persisted, index.coerceIn(0, persisted.size - 1))
        }
        _similar.value = null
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
}

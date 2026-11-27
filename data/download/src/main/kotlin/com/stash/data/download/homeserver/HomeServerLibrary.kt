package com.stash.data.download.homeserver

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Stash Home: which songs the home server holds, for the "On your server" marks. A copy is kept
 * on the phone ([file]), so the marks show offline too, and refreshed from the server when it
 * answers ([refresh], at start and after a song is sent there).
 */
@Singleton
class HomeServerLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: HomeServerClient,
    private val store: HomeServerStore,
) {
    private val _keys = MutableStateFlow(load())
    /** Normalized "title|artist" of every saved song. */
    val keys: StateFlow<Set<String>> = _keys.asStateFlow()
    private val lock = Mutex()

    fun contains(title: String, artist: String): Boolean = keyOf(title, artist) in _keys.value

    /** Reads the server's library again. False when it couldn't be reached (the old copy stays). */
    suspend fun refresh(): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            if (!store.current().isConnected) { _keys.value = emptySet(); return@withContext true }
            val songs = client.allSongs() ?: return@withContext false
            val set = songs.mapTo(HashSet()) { keyOf(it.title, it.artist) }
            _keys.value = set
            runCatching { file.writeText(set.joinToString("\n")) }
            true
        }
    }

    /** A song just sent to the server: marked at once, before the next refresh confirms it. */
    fun markSaved(title: String, artist: String) { _keys.value = _keys.value + keyOf(title, artist) }

    private val file get() = File(context.filesDir, "homeserver-library.txt")

    private fun load(): Set<String> = runCatching { file.readLines().filterTo(HashSet()) { it.isNotBlank() } }.getOrDefault(emptySet())

    companion object {
        /** Title and first artist, lowercased, without bracketed versions or punctuation. */
        fun keyOf(title: String, artist: String): String {
            fun n(s: String) = s.lowercase().replace(Regex("\\(.*?\\)|\\[.*?]"), "")
                .replace(Regex("[^\\p{L}\\p{N} ]"), "").replace(Regex("\\s+"), " ").trim()
            return "${n(title)}|${n(artist.substringBefore(",").substringBefore(" & ").substringBefore(" feat"))}"
        }
    }
}

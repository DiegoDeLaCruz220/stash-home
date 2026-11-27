package com.stash.data.download.homeserver

import android.util.Log
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** A song the home server already holds (a Navidrome id, not an `ext-` one). */
data class ServerSong(val id: String, val title: String, val artist: String, val durationSec: Int)

/**
 * A small Subsonic client for the user's home server. Only what the fork needs:
 * [ping], [star] (which makes octo-fiesta download an `ext-qobuz-…` id into Navidrome),
 * [findOwned] and [streamUrl].
 */
@Singleton
class HomeServerClient @Inject constructor(
    sharedHttp: OkHttpClient,
    private val store: HomeServerStore,
) {
    /**
     * The shared client is TLS-only; the home server is plain http over Tailscale (which encrypts
     * the traffic itself), so this one also allows cleartext. Android's network security config
     * still limits cleartext to the server's Tailscale address and ts.net names.
     */
    private val http: OkHttpClient = sharedHttp.newBuilder()
        .connectionSpecs(listOf(okhttp3.ConnectionSpec.MODERN_TLS, okhttp3.ConnectionSpec.CLEARTEXT))
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val random = SecureRandom()

    /** Null when the server answered ok, else a short reason for Settings. */
    suspend fun ping(config: HomeServerConfig? = null): String? {
        val cfg = config ?: store.current()
        if (!cfg.isConnected) return "Not connected"
        return runCatching {
            val body = get(cfg, "ping") ?: return "The server did not answer"
            val response = body["subsonic-response"]?.jsonObject ?: return "Not a Subsonic server"
            if (response["status"]?.jsonPrimitive?.contentOrNull == "ok") null
            else response["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "Login refused"
        }.getOrElse { it.message ?: it.javaClass.simpleName }
    }

    /** Star a Qobuz song on the server, which saves it to the library. True when accepted. */
    suspend fun starQobuzSong(qobuzTrackId: Long): Boolean = star("id", "ext-qobuz-song-$qobuzTrackId")

    /** Star a Qobuz album on the server, which saves the whole album. True when accepted. */
    suspend fun starQobuzAlbum(qobuzAlbumId: String): Boolean = star("albumId", "ext-qobuz-album-$qobuzAlbumId")

    private suspend fun star(param: String, id: String): Boolean {
        val cfg = store.current()
        if (!cfg.isConnected) return false
        return runCatching {
            val response = get(cfg, "star", mapOf(param to id))?.get("subsonic-response")?.jsonObject
            (response?.get("status")?.jsonPrimitive?.contentOrNull == "ok").also {
                if (!it) Log.w(TAG, "server refused star for $id")
            }
        }.getOrElse { Log.w(TAG, "star failed: ${it.message}"); false }
    }

    /**
     * The server's own copy of a song, matched on title, artist and length. octo-fiesta mixes
     * Qobuz results into search answers under `ext-` ids; only the others are already saved.
     */
    suspend fun findOwned(artist: String, title: String, durationSec: Int?): ServerSong? {
        val cfg = store.current()
        if (!cfg.isConnected) return null
        val songs = runCatching {
            get(cfg, "search3", mapOf("query" to "$artist $title", "songCount" to "10", "albumCount" to "0", "artistCount" to "0"))
                ?.get("subsonic-response")?.jsonObject?.get("searchResult3")?.jsonObject?.get("song")
                ?.let { (it as? JsonArray) ?: JsonArray(listOf(it)) }
                ?.mapNotNull { it.asSong() }
                .orEmpty()
        }.getOrElse { Log.w(TAG, "search failed: ${it.message}"); emptyList() }
        return songs.firstOrNull { song ->
            !song.id.startsWith("ext-") &&
                song.title.normalized() == title.normalized() &&
                song.artist.normalized().contains(artist.normalized().substringBefore(",").trim()) &&
                (durationSec == null || durationSec <= 0 || kotlin.math.abs(song.durationSec - durationSec) <= 3)
        }
    }

    /**
     * Songs that sound like the saved song [songId], nearest first. Navidrome answers
     * `getSimilarSongs2` from its first sonic agent, the AudioMuse-AI plugin, so these come from
     * AudioMuse's analysis. Empty when the server has no analysis for the song.
     */
    suspend fun similarSongs(songId: String, count: Int): List<ServerSong> {
        val cfg = store.current()
        if (!cfg.isConnected) return emptyList()
        return runCatching {
            get(cfg, "getSimilarSongs2", mapOf("id" to songId, "count" to count.toString()))
                ?.get("subsonic-response")?.jsonObject?.get("similarSongs2")?.jsonObject?.get("song")
                ?.let { (it as? JsonArray) ?: JsonArray(listOf(it)) }
                ?.mapNotNull { it.asSong() }
                ?.filterNot { it.id == songId }
                .orEmpty()
        }.getOrElse { Log.w(TAG, "similar songs failed: ${it.message}"); emptyList() }
    }

    /**
     * Every song saved on the server (title, artist), paged through `search3` with an empty query,
     * which Navidrome answers with its whole library. Null when the server can't be reached.
     */
    suspend fun allSongs(): List<ServerSong>? {
        val cfg = store.current()
        if (!cfg.isConnected) return null
        val out = ArrayList<ServerSong>()
        var offset = 0
        while (offset < 200_000) {
            val page = runCatching {
                get(cfg, "search3", mapOf("query" to "", "songCount" to "500", "songOffset" to "$offset", "albumCount" to "0", "artistCount" to "0"))
                    ?.get("subsonic-response")?.jsonObject?.get("searchResult3")?.jsonObject?.get("song")
                    ?.let { (it as? JsonArray) ?: JsonArray(listOf(it)) }
                    ?.mapNotNull { it.asSong() }
                    .orEmpty()
            }.getOrNull() ?: return null
            out += page.filterNot { it.id.startsWith("ext-") }
            if (page.size < 500) break
            offset += 500
        }
        return out
    }

    /** Stars or unstars saved songs. True when the server accepted. */
    suspend fun setStarred(songIds: List<String>, starred: Boolean): Boolean {
        if (songIds.isEmpty()) return true
        val cfg = store.current()
        if (!cfg.isConnected) return false
        return songIds.chunked(50).all { chunk ->
            ok(getMulti(cfg, if (starred) "star" else "unstar", chunk.map { "id" to it }))
        }
    }

    /** Records a play of a saved song at [atMs] in the person's history and play counts. */
    suspend fun scrobble(songId: String, atMs: Long): Boolean {
        val cfg = store.current()
        if (!cfg.isConnected) return false
        return ok(getMulti(cfg, "scrobble", listOf("id" to songId, "time" to atMs.toString(), "submission" to "true")))
    }

    /** The person's playlists on the server: name to id. Null when the server can't be reached. */
    suspend fun playlists(): Map<String, String>? {
        val cfg = store.current()
        if (!cfg.isConnected) return null
        return runCatching {
            val list = get(cfg, "getPlaylists")?.get("subsonic-response")?.jsonObject?.get("playlists")?.jsonObject?.get("playlist")
                ?: return@runCatching emptyMap()
            ((list as? JsonArray) ?: JsonArray(listOf(list))).mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                id to (o["name"]?.jsonPrimitive?.contentOrNull.orEmpty())
            }.associate { (id, name) -> name to id }
        }.getOrNull()
    }

    /** Creates a playlist, or replaces the songs of [playlistId], in this order. True when accepted. */
    suspend fun savePlaylist(name: String, playlistId: String?, songIds: List<String>): Boolean {
        val cfg = store.current()
        if (!cfg.isConnected) return false
        val params = buildList {
            if (playlistId != null) add("playlistId" to playlistId) else add("name" to name)
            songIds.forEach { add("songId" to it) }
        }
        return ok(getMulti(cfg, "createPlaylist", params))
    }

    private fun ok(body: JsonObject?): Boolean =
        body?.get("subsonic-response")?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull == "ok"

    /** Like [get], but with repeated parameters (`id=1&id=2`), which Subsonic uses for lists. */
    private suspend fun getMulti(cfg: HomeServerConfig, method: String, params: List<Pair<String, String>>): JsonObject? =
        runCatching {
            withContext(Dispatchers.IO) {
                val base = buildUrl(cfg, method, emptyMap()) ?: return@withContext null
                val url = base.newBuilder().apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
                http.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    resp.body?.string()?.let { json.parseToJsonElement(it).jsonObject }
                }
            }
        }.getOrNull()

    /** A playable address for a saved song. Credentials ride in the query, as Subsonic requires. */
    suspend fun streamUrl(songId: String): String? {
        val cfg = store.current()
        if (!cfg.isConnected) return null
        return buildUrl(cfg, "stream", mapOf("id" to songId, "format" to "raw"))?.toString()
    }

    private suspend fun get(cfg: HomeServerConfig, method: String, params: Map<String, String> = emptyMap()): JsonObject? =
        withContext(Dispatchers.IO) {
            val url = buildUrl(cfg, method, params) ?: return@withContext null
            http.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string()?.let { json.parseToJsonElement(it).jsonObject }
            }
        }

    private fun buildUrl(cfg: HomeServerConfig, method: String, params: Map<String, String>): HttpUrl? {
        val base = cfg.url.toHttpUrlOrNull() ?: return null
        val salt = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        val token = MessageDigest.getInstance("MD5").digest((cfg.password + salt).toByteArray())
            .joinToString("") { "%02x".format(it) }
        return base.newBuilder()
            .addPathSegments("rest/$method.view")
            .addQueryParameter("u", cfg.username)
            .addQueryParameter("t", token)
            .addQueryParameter("s", salt)
            .addQueryParameter("v", "1.16.1")
            .addQueryParameter("c", "stash-home")
            .addQueryParameter("f", "json")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()
    }

    private fun JsonElement.asSong(): ServerSong? {
        val o = this as? JsonObject ?: return null
        return ServerSong(
            id = o["id"]?.jsonPrimitive?.contentOrNull ?: return null,
            title = o["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artist = o["artist"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            durationSec = o["duration"]?.jsonPrimitive?.intOrNull ?: 0,
        )
    }

    private fun String.normalized(): String =
        lowercase().replace(Regex("\\(.*?\\)|\\[.*?]"), "").replace(Regex("[^\\p{L}\\p{N} ]"), "").replace(Regex("\\s+"), " ").trim()

    private companion object { const val TAG = "HomeServer" }
}

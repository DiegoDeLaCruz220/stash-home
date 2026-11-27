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

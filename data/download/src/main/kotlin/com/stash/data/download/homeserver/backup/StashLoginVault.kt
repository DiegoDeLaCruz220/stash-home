package com.stash.data.download.homeserver.backup

import android.util.Log
import com.stash.core.auth.model.ServiceToken
import com.stash.core.auth.model.UserInfo
import com.stash.core.auth.spotify.SpotifyProfile
import com.stash.core.auth.store.EncryptedTokenStore
import com.stash.core.data.lastfm.LastFmSession
import com.stash.core.data.lastfm.LastFmSessionPreference
import com.stash.data.download.lossless.qbdlx.QbdlxCredentialStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The logins Stash Home carries between phones. Device-bound identities (the Community key, the web
 * link's key, the install id) and the Ko-fi supporter token stay on their phone, as Stash intends.
 * Cloud storage accounts and add-ons are signed in to again on a new phone.
 */
@Singleton
class StashLoginVault @Inject constructor(
    private val tokens: EncryptedTokenStore,
    private val qobuz: QbdlxCredentialStore,
    private val lastFm: LastFmSessionPreference,
    private val listenBrainz: com.stash.core.data.listenbrainz.ListenBrainzPreference,
) : LoginVault {

    @Serializable data class Token(val access: String, val refresh: String, val expires: Long, val scope: String)
    @Serializable data class User(val id: String, val name: String, val image: String? = null)
    @Serializable data class Spotify(val token: Token, val user: User?, val accountId: String?, val accountName: String?)
    @Serializable data class SpotifyExtra(val rowId: Long, val token: Token, val accountId: String, val accountName: String)
    @Serializable data class Qobuz(val token: String, val appId: String, val appSecret: String, val email: String?)
    @Serializable data class Logins(
        val spotify: Spotify? = null,
        val spotifyExtras: List<SpotifyExtra> = emptyList(),
        val youTube: Token? = null,
        val youTubeUser: User? = null,
        val discord: Token? = null,
        val discordUser: User? = null,
        val soundCloud: String? = null,
        val qobuz: Qobuz? = null,
        val lastFmUser: String? = null,
        val lastFmKey: String? = null,
        val listenBrainzToken: String? = null,
        val listenBrainzSince: Long? = null,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    override suspend fun export(): ByteArray {
        val main = runCatching { tokens.readSpotifySignIn() }.getOrNull()
        val logins = Logins(
            spotify = main?.token?.let {
                Spotify(it.dto(), tokens.spotifyUser.first()?.dto(), main.account?.userId, main.account?.displayName)
            },
            spotifyExtras = runCatching { tokens.spotifyExtraRowIds() }.getOrDefault(emptySet()).mapNotNull { row ->
                val s = runCatching { tokens.readSpotifyExtraSignIn(row) }.getOrNull() ?: return@mapNotNull null
                val t = s.token ?: return@mapNotNull null
                val a = s.account ?: return@mapNotNull null
                SpotifyExtra(row, t.dto(), a.userId, a.displayName)
            },
            youTube = tokens.youTubeToken.first()?.dto(),
            youTubeUser = tokens.youTubeUser.first()?.dto(),
            discord = tokens.discordToken.first()?.dto(),
            discordUser = tokens.discordUser.first()?.dto(),
            soundCloud = tokens.soundCloudSession.first()?.let { json.encodeToString(com.stash.core.auth.soundcloud.SoundCloudSession.serializer(), it) },
            qobuz = qobuz.loginCredential()?.let { Qobuz(it.token, it.appId, it.appSecret, qobuz.connectedEmail()) },
            lastFmUser = lastFm.session.first()?.username,
            lastFmKey = lastFm.session.first()?.sessionKey,
            listenBrainzToken = listenBrainz.tokenNow(),
            listenBrainzSince = listenBrainz.connectedAtNow(),
        )
        return json.encodeToString(Logins.serializer(), logins).toByteArray()
    }

    override suspend fun import(bytes: ByteArray) {
        val l = json.decodeFromString(Logins.serializer(), bytes.decodeToString())
        fun step(name: String, block: suspend () -> Unit) = suspend { runCatching { block() }.onFailure { Log.w(TAG, "$name not restored: ${it.message}") } }
        listOf(
            step("Spotify") {
                l.spotify?.let { s ->
                    val profile = if (s.accountId != null) SpotifyProfile(s.accountId, s.accountName.orEmpty()) else null
                    tokens.saveSpotifyConnection(s.token.model(), s.user?.model() ?: UserInfo(s.accountId.orEmpty(), s.accountName.orEmpty()), profile)
                }
            },
            step("Spotify extra accounts") {
                l.spotifyExtras.forEach { tokens.saveSpotifyExtra(it.rowId, it.token.model(), SpotifyProfile(it.accountId, it.accountName)) }
            },
            step("YouTube Music") { l.youTube?.let { tokens.saveYouTubeToken(it.model(), l.youTubeUser?.model()) } },
            step("Discord") { l.discord?.let { tokens.saveDiscordToken(it.model(), l.discordUser?.model()) } },
            step("SoundCloud") {
                l.soundCloud?.let { tokens.saveSoundCloudSession(json.decodeFromString(com.stash.core.auth.soundcloud.SoundCloudSession.serializer(), it)) }
            },
            step("Qobuz") { l.qobuz?.let { qobuz.setUserCredential(it.token, it.appId, it.appSecret, it.email) } },
            step("Last.fm") { if (l.lastFmUser != null && l.lastFmKey != null) lastFm.save(LastFmSession(l.lastFmUser, l.lastFmKey)) },
            step("ListenBrainz") { l.listenBrainzToken?.let { listenBrainz.connect(it, l.listenBrainzSince ?: System.currentTimeMillis()) } },
        ).forEach { it() }
    }

    private fun ServiceToken.dto() = Token(accessToken, refreshToken, expiresAtEpoch, scope)
    private fun Token.model() = ServiceToken(access, refresh, expires, scope)
    private fun UserInfo.dto() = User(id, displayName, imageUrl)
    private fun User.model() = UserInfo(id, name, image)

    private companion object { const val TAG = "StashLoginVault" }
}

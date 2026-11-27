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
    private val cloudDao: com.stash.core.data.db.dao.CloudDao,
    private val addons: com.stash.data.download.lossless.addon.EncryptedUserAddons,
) : LoginVault {

    /** A cloud storage account's token, keyed as CloudTokenManager keys it (the restored database keeps the row ids). */
    @Serializable data class Cloud(val key: String, val token: Token)
    @Serializable data class Addon(
        val manifestUrl: String, val token: String?, val enabled: Boolean, val kind: String,
        val id: String?, val name: String?, val consent: Set<String>?, val addedAt: Long?,
    )

    private suspend fun cloudKeys(): List<String> = cloudDao.getAccounts().map { a ->
        val provider = com.stash.core.model.CloudProvider.entries.firstOrNull { it.id == a.provider || it.name == a.provider }?.id ?: a.provider
        "${provider}_${a.id}"
    }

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
        val cloud: List<Cloud> = emptyList(),
        val addons: List<Addon> = emptyList(),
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
            cloud = runCatching { cloudKeys() }.getOrDefault(emptyList()).mapNotNull { key ->
                runCatching { tokens.getCloudToken(key) }.getOrNull()?.let { Cloud(key, it.dto()) }
            },
            addons = runCatching { addons.loadedEntries() }.getOrDefault(emptyList()).map {
                Addon(it.manifestUrl, it.token, it.enabled, it.kind.name, it.id, it.name, it.consent, it.addedAt)
            },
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
            step("Cloud storage") { l.cloud.forEach { tokens.saveCloudToken(it.key, it.token.model()) } },
            step("Add-ons") {
                l.addons.forEach { a ->
                    addons.put(
                        com.stash.core.addons.UserAddonEntry(
                            manifestUrl = a.manifestUrl, token = a.token, enabled = a.enabled,
                            kind = com.stash.core.addons.UserAddonKind.entries.firstOrNull { it.name == a.kind }
                                ?: com.stash.core.addons.UserAddonKind.MANIFEST,
                            id = a.id, name = a.name, consent = a.consent, addedAt = a.addedAt,
                        ),
                    )
                }
            },
        ).forEach { it() }
    }

    private fun ServiceToken.dto() = Token(accessToken, refreshToken, expiresAtEpoch, scope)
    private fun Token.model() = ServiceToken(access, refresh, expires, scope)
    private fun UserInfo.dto() = User(id, displayName, imageUrl)
    private fun User.model() = UserInfo(id, name, image)

    private companion object { const val TAG = "StashLoginVault" }
}

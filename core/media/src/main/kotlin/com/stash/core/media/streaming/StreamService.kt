package com.stash.core.media.streaming

/**
 * The listener-facing name of the service a stream came from, keyed on
 * [StreamUrl.origin] (carried to Now Playing as `Track.streamOrigin`).
 *
 * qbdlx (the listener's own Qobuz account) serves Qobuz files. Tidal FLAC and
 * Tidal's AAC both resolve with [TidalStreamResolver.ORIGIN].
 *
 * Returns null for no origin (a downloaded or local file has none: the source
 * is not stored) and for an origin with no service a listener would know.
 */
object StreamService {
    const val QOBUZ = "Qobuz"
    const val TIDAL = "Tidal"
    const val JIOSAAVN = "JioSaavn"
    const val YOUTUBE = "YouTube"
    const val HOME_SERVER = "Home server"
    const val HOME_SERVER_QOBUZ = "Home server · Qobuz"

    fun displayName(origin: String?): String? = when (origin) {
        HomeServerStreams.ORIGIN -> HOME_SERVER
        HomeServerStreams.ORIGIN_QOBUZ -> HOME_SERVER_QOBUZ
        // QbdlxStreamResolver's ORIGIN (a private companion), pinned by StreamServiceTest.
        "qbdlx" -> QOBUZ
        TidalStreamResolver.ORIGIN -> TIDAL
        JioSaavnStreamResolver.ORIGIN -> JIOSAAVN
        YouTubeStreamResolver.ORIGIN -> YOUTUBE
        else -> null
    }
}

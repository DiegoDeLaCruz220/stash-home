package com.stash.core.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import com.stash.core.model.Track

/** Stash Home: what a song's menu can ask of the home server. The app provides it while signed in. */
interface HomeServerActions {
    /** Signed in to a home server: the menu shows its options. */
    val connected: Boolean

    /** Save this song on the server, from Qobuz at its best quality. */
    fun downloadToServer(track: Track)

    /** The next Download of this song saves it on this phone, even with "Download to server" on. */
    fun phoneOnly(track: Track)

    /** Show songs that sound like this one. */
    fun moreLikeThis(track: Track)

    object None : HomeServerActions {
        override val connected = false
        override fun downloadToServer(track: Track) = Unit
        override fun phoneOnly(track: Track) = Unit
        override fun moreLikeThis(track: Track) = Unit
    }
}

val LocalHomeServerActions = staticCompositionLocalOf<HomeServerActions> { HomeServerActions.None }

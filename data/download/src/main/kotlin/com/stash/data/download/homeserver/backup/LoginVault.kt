package com.stash.data.download.homeserver.backup

/**
 * Stash Home: the person's logins, read in plain form on one phone and written back on another.
 * Stash seals its logins with a key tied to the phone, so its own backup can't carry them; this
 * goes inside the sealed home-server backup instead ([HomeServerBackup]).
 */
interface LoginVault {
    /** The logins as JSON bytes. */
    suspend fun export(): ByteArray

    /** Writes the logins back. Ones that can't be restored are skipped. */
    suspend fun import(bytes: ByteArray)
}

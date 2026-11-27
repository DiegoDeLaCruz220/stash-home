package com.stash.data.download.homeserver.backup

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Stash Home: the backup is sealed on the phone before it leaves, with a key made from the
 * person's server password, so the server only ever holds ciphertext.
 *
 * File: "SHB1" | salt (16) | iv (12) | AES-256-GCM ciphertext and tag.
 * Key: PBKDF2-HMAC-SHA256(password, salt, [ITERATIONS]).
 */
object BackupCrypto {
    private val MAGIC = "SHB1".toByteArray()
    private const val ITERATIONS = 120_000
    private val random = SecureRandom()

    fun encrypt(plain: File, sealed: File, password: String) {
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        }
        sealed.outputStream().buffered().use { out ->
            out.write(MAGIC); out.write(salt); out.write(iv)
            CipherOutputStream(NonClosing(out), cipher).use { sealedOut ->
                plain.inputStream().buffered().use { it.copyTo(sealedOut) }
            }
        }
    }

    /** Throws [javax.crypto.AEADBadTagException] (an IOException's cause) on a wrong password or a damaged file. */
    fun decrypt(sealed: File, plain: File, password: String) {
        sealed.inputStream().buffered().use { input ->
            val magic = input.readNBytesCompat(4)
            require(magic.contentEquals(MAGIC)) { "Not a Stash Home backup" }
            val salt = input.readNBytesCompat(16)
            val iv = input.readNBytesCompat(12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
            }
            plain.outputStream().buffered().use { out -> CipherInputStream(input, cipher).use { it.copyTo(out) } }
        }
    }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }

    private fun InputStream.readNBytesCompat(n: Int): ByteArray {
        val buf = ByteArray(n)
        var read = 0
        while (read < n) {
            val r = read(buf, read, n - read)
            require(r > 0) { "Backup file is cut short" }
            read += r
        }
        return buf
    }

    /** Lets the cipher stream finish (writing the tag) without closing the file under it twice. */
    private class NonClosing(private val out: OutputStream) : OutputStream() {
        override fun write(b: Int) = out.write(b)
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun flush() = out.flush()
        override fun close() = out.flush()
    }
}

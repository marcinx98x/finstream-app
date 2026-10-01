package com.finstream.shared.session

import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-GCM encryption for desktop access tokens. Key lives in ~/.finstream/.token_key
 * with owner-only permissions when the OS allows.
 */
internal class DesktopAccessTokenCrypto(storageDir: File) {
    private val keyFile = File(storageDir, ".token_key")

    fun seal(plain: String): String {
        if (plain.isBlank() || plain.startsWith(PREFIX)) return plain
        val key = loadOrCreateKey()
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(iv + encrypted)
    }

    fun open(stored: String): String {
        if (!stored.startsWith(PREFIX)) return stored
        val raw = runCatching {
            Base64.getDecoder().decode(stored.removePrefix(PREFIX))
        }.getOrNull() ?: return ""
        if (raw.size <= IV_BYTES) return ""
        val iv = raw.copyOfRange(0, IV_BYTES)
        val cipherBytes = raw.copyOfRange(IV_BYTES, raw.size)
        val key = loadOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return runCatching {
            cipher.doFinal(cipherBytes).toString(Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun loadOrCreateKey(): ByteArray {
        if (keyFile.exists()) {
            val existing = keyFile.readBytes()
            if (existing.size == KEY_BYTES) return existing
        }
        val key = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(key)
        runCatching {
            keyFile.setReadable(false, false)
            keyFile.setReadable(true, true)
            keyFile.setWritable(false, false)
            keyFile.setWritable(true, true)
        }
        return key
    }

    companion object {
        private const val PREFIX = "enc1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_BYTES = 32
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }
}

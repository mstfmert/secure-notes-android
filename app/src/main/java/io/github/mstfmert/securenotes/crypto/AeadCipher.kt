package io.github.mstfmert.securenotes.crypto

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM authenticated encryption.
 *
 * Output layout: `nonce (12 bytes) || ciphertext || tag (16 bytes)`.
 * A fresh random nonce is drawn for every message; keys are per-session and per-direction,
 * so the 2^-32 random-nonce collision bound is never approached in practice.
 */
class AeadCipher(private val random: SecureRandom = SecureRandom()) {

    fun encrypt(key: ByteArray, plaintext: ByteArray, associatedData: ByteArray = EMPTY): ByteArray {
        requireKey(key)
        val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(associatedData)
        }
        return nonce + cipher.doFinal(plaintext)
    }

    /** @throws GeneralSecurityException if the message was modified or the key/AAD is wrong. */
    fun decrypt(key: ByteArray, message: ByteArray, associatedData: ByteArray = EMPTY): ByteArray {
        requireKey(key)
        if (message.size < NONCE_SIZE + TAG_BITS / 8) {
            throw GeneralSecurityException("Ciphertext too short")
        }
        val nonce = message.copyOfRange(0, NONCE_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(associatedData)
        }
        return cipher.doFinal(message, NONCE_SIZE, message.size - NONCE_SIZE)
    }

    private fun requireKey(key: ByteArray) {
        require(key.size == KEY_SIZE) { "AES-256-GCM needs a 32-byte key" }
    }

    companion object {
        const val KEY_SIZE = 32
        const val NONCE_SIZE = 12
        private const val TAG_BITS = 128
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private val EMPTY = ByteArray(0)
    }
}

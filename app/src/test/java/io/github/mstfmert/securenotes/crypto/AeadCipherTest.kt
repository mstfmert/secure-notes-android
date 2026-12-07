package io.github.mstfmert.securenotes.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.GeneralSecurityException
import java.security.SecureRandom

class AeadCipherTest {
    private val cipher = AeadCipher()
    private val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
    private val aad = "header".encodeToByteArray()

    @Test
    fun `round trip restores the plaintext`() {
        val message = "meet at 6".encodeToByteArray()
        val sealed = cipher.encrypt(key, message, aad)
        assertThat(cipher.decrypt(key, sealed, aad)).isEqualTo(message)
    }

    @Test
    fun `output is nonce plus ciphertext plus tag`() {
        val sealed = cipher.encrypt(key, ByteArray(10), aad)
        assertThat(sealed.size).isEqualTo(AeadCipher.NONCE_SIZE + 10 + 16)
    }

    @Test
    fun `same plaintext encrypts differently every time`() {
        val message = "same".encodeToByteArray()
        assertThat(cipher.encrypt(key, message)).isNotEqualTo(cipher.encrypt(key, message))
    }

    @Test
    fun `flipping one ciphertext bit fails authentication`() {
        val sealed = cipher.encrypt(key, "secret".encodeToByteArray(), aad)
        sealed[sealed.size - 1] = (sealed[sealed.size - 1].toInt() xor 0x01).toByte()
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(key, sealed, aad) }
    }

    @Test
    fun `different associated data fails authentication`() {
        val sealed = cipher.encrypt(key, "secret".encodeToByteArray(), aad)
        assertThrows(GeneralSecurityException::class.java) {
            cipher.decrypt(key, sealed, "other".encodeToByteArray())
        }
    }

    @Test
    fun `wrong key fails authentication`() {
        val sealed = cipher.encrypt(key, "secret".encodeToByteArray())
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(ByteArray(32), sealed) }
    }

    @Test
    fun `truncated message is rejected`() {
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(key, ByteArray(20)) }
    }

    @Test
    fun `non 256-bit keys are refused`() {
        assertThrows(IllegalArgumentException::class.java) { cipher.encrypt(ByteArray(16), ByteArray(1)) }
    }
}

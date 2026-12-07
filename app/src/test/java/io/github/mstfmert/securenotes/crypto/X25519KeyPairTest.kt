package io.github.mstfmert.securenotes.crypto

import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.core.hexToBytes
import io.github.mstfmert.securenotes.core.toHex
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.InvalidKeyException

class X25519KeyPairTest {

    /** RFC 7748 section 6.1 test vector. */
    @Test
    fun `RFC 7748 Diffie-Hellman test vector`() {
        val alice = X25519KeyPair.fromPrivateKey("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a".hexToBytes())
        val bob = X25519KeyPair.fromPrivateKey("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb".hexToBytes())

        assertThat(alice.publicKey.toHex()).isEqualTo("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        assertThat(bob.publicKey.toHex()).isEqualTo("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")

        val expected = "4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742"
        assertThat(alice.agree(bob.publicKey).toHex()).isEqualTo(expected)
        assertThat(bob.agree(alice.publicKey).toHex()).isEqualTo(expected)
    }

    @Test
    fun `generated pairs agree on the same secret`() {
        val a = X25519KeyPair.generate()
        val b = X25519KeyPair.generate()
        assertThat(a.agree(b.publicKey)).isEqualTo(b.agree(a.publicKey))
    }

    @Test
    fun `low-order public key is rejected`() {
        val a = X25519KeyPair.generate()
        assertThrows(InvalidKeyException::class.java) { a.agree(ByteArray(32)) }
    }

    @Test
    fun `wrong length public key is rejected`() {
        assertThrows(InvalidKeyException::class.java) { X25519KeyPair.generate().agree(ByteArray(31)) }
    }
}

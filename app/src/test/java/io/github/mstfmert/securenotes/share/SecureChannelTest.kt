package io.github.mstfmert.securenotes.share

import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import io.github.mstfmert.securenotes.share.protocol.Frame
import io.github.mstfmert.securenotes.share.protocol.SecureChannel
import io.github.mstfmert.securenotes.share.protocol.SecureMessage
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.GeneralSecurityException

class SecureChannelTest {
    private val aliceId = X25519KeyPair.generate()
    private val bobId = X25519KeyPair.generate()
    private val aliceEph = X25519KeyPair.generate()
    private val bobEph = X25519KeyPair.generate()

    private val alice = SecureChannel.establish(aliceId, aliceEph, SecureChannel.hello("Bob", bobId, bobEph))
    private val bob = SecureChannel.establish(bobId, bobEph, SecureChannel.hello("Alice", aliceId, aliceEph))

    private fun encrypted(bytes: ByteArray) = Frame.decode(bytes) as Frame.Encrypted

    @Test
    fun `messages decrypt in both directions`() {
        val note = SecureMessage.SharedNote("id-1", "Title", "Body", 42L)
        assertThat(bob.open(encrypted(alice.seal(note)))).isEqualTo(note)

        val ack = SecureMessage.Ack("id-1")
        assertThat(alice.open(encrypted(bob.seal(ack)))).isEqualTo(ack)
    }

    @Test
    fun `both sides see the same safety number and the peer name`() {
        assertThat(alice.safetyNumber).isEqualTo(bob.safetyNumber)
        assertThat(alice.peerDisplayName).isEqualTo("Bob")
        assertThat(alice.peerIdentityKey).isEqualTo(bobId.publicKey)
    }

    @Test
    fun `ciphertext does not contain the plaintext`() {
        val bytes = alice.seal(SecureMessage.SharedNote("id", "TOP-SECRET-TITLE", "body", 1))
        assertThat(bytes.decodeToString()).doesNotContain("TOP-SECRET-TITLE")
    }

    @Test
    fun `replayed frame is rejected`() {
        val frame = alice.seal(SecureMessage.Ack("x"))
        bob.open(encrypted(frame))
        assertThrows(GeneralSecurityException::class.java) { bob.open(encrypted(frame)) }
    }

    @Test
    fun `changing the sequence number in the header breaks authentication`() {
        val frame = alice.seal(SecureMessage.Ack("x"))
        frame[9] = 7 // last byte of the big-endian sequence number
        assertThrows(GeneralSecurityException::class.java) { bob.open(encrypted(frame)) }
    }

    @Test
    fun `a frame encrypted for the other direction is rejected`() {
        val frame = alice.seal(SecureMessage.Ack("x"))
        assertThrows(GeneralSecurityException::class.java) { alice.open(encrypted(frame)) }
    }

    @Test
    fun `malformed frames are rejected`() {
        assertThrows(GeneralSecurityException::class.java) { Frame.decode(byteArrayOf(1)) }
        assertThrows(GeneralSecurityException::class.java) { Frame.decode(byteArrayOf(9, 1)) }
        assertThrows(GeneralSecurityException::class.java) { Frame.decode(byteArrayOf(1, 1) + "{not json".encodeToByteArray()) }
        assertThrows(GeneralSecurityException::class.java) { Frame.decode(byteArrayOf(1, 5)) }
    }

    @Test
    fun `hello with a short key is rejected`() {
        val hello = SecureChannel.hello("Bob", bobId, bobEph).copy(identityKey = "AAAA")
        assertThrows(GeneralSecurityException::class.java) { SecureChannel.establish(aliceId, aliceEph, hello) }
    }

    @Test
    fun `hello round trips through the wire format`() {
        val hello = SecureChannel.hello("Bob", bobId, bobEph)
        val decoded = Frame.decode(Frame.Hello(hello).encode()) as Frame.Hello
        assertThat(decoded.message).isEqualTo(hello)
    }
}

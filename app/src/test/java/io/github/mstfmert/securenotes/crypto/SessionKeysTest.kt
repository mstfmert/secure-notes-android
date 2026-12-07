package io.github.mstfmert.securenotes.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.InvalidKeyException

class SessionKeysTest {
    private val aliceId = X25519KeyPair.generate()
    private val bobId = X25519KeyPair.generate()
    private val aliceEph = X25519KeyPair.generate()
    private val bobEph = X25519KeyPair.generate()

    private fun alice(remoteId: ByteArray = bobId.publicKey, remoteEph: ByteArray = bobEph.publicKey) =
        SessionKeys.derive(aliceId, aliceEph, remoteId, remoteEph)

    private fun bob(remoteId: ByteArray = aliceId.publicKey, remoteEph: ByteArray = aliceEph.publicKey) =
        SessionKeys.derive(bobId, bobEph, remoteId, remoteEph)

    @Test
    fun `both sides derive matching directional keys`() {
        val a = alice()
        val b = bob()
        assertThat(a.sendKey).isEqualTo(b.receiveKey)
        assertThat(a.receiveKey).isEqualTo(b.sendKey)
        assertThat(a.sendKey).isNotEqualTo(a.receiveKey)
        assertThat(a.isRoleA).isNotEqualTo(b.isRoleA)
    }

    @Test
    fun `new ephemeral keys give new session keys (forward secrecy)`() {
        val first = alice()
        val second = SessionKeys.derive(aliceId, X25519KeyPair.generate(), bobId.publicKey, bobEph.publicKey)
        assertThat(first.sendKey).isNotEqualTo(second.sendKey)
    }

    @Test
    fun `an attacker who swaps in their own identity key cannot match the keys`() {
        val mallory = X25519KeyPair.generate()
        val malloryEph = X25519KeyPair.generate()
        // Alice thinks she talks to Bob but Mallory replaced the identity key in Bob's hello.
        val aliceView = alice(remoteId = mallory.publicKey)
        // Bob is honest and computes keys for Alice.
        val bobView = bob()
        assertThat(aliceView.sendKey).isNotEqualTo(bobView.receiveKey)
        // Mallory, without Bob's identity private key, cannot impersonate Bob either.
        val malloryView = SessionKeys.derive(mallory, malloryEph, aliceId.publicKey, aliceEph.publicKey)
        assertThat(malloryView.receiveKey).isNotEqualTo(alice().sendKey)
    }

    @Test
    fun `reflected own identity key is rejected`() {
        assertThrows(InvalidKeyException::class.java) {
            SessionKeys.derive(aliceId, aliceEph, aliceId.publicKey, bobEph.publicKey)
        }
    }
}

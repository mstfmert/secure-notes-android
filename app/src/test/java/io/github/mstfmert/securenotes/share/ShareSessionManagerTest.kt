package io.github.mstfmert.securenotes.share

import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.core.toHex
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.testutil.FakeNoteRepository
import io.github.mstfmert.securenotes.testutil.FakePeerRepository
import io.github.mstfmert.securenotes.testutil.FixedIdentityProvider
import io.github.mstfmert.securenotes.testutil.InMemoryTransport
import io.github.mstfmert.securenotes.testutil.MutableClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Runs two real session managers against each other over an in-memory transport:
 * discovery -> connection -> X25519 handshake -> encrypted note -> encrypted ack.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ShareSessionManagerTest {

    private class Device(name: String, val transport: InMemoryTransport, scope: TestScope) {
        val identity = FixedIdentityProvider()
        val notes = FakeNoteRepository()
        val peers = FakePeerRepository()
        val manager = ShareSessionManager(transport, identity, notes, peers, MutableClock(), CoroutineScope(scope.backgroundScope.coroutineContext + UnconfinedTestDispatcher(scope.testScheduler))) { name }
    }

    private fun TestScope.devices(): Pair<Device, Device> {
        val (ta, tb) = InMemoryTransport.pair()
        val alice = Device("Alice", ta, this)
        val bob = Device("Bob", tb, this)
        runCurrent() // start collecting transport events
        return alice to bob
    }

    private suspend fun TestScope.connect(alice: Device, bob: Device) {
        bob.manager.startAdvertising()
        alice.manager.startDiscovery()
        advanceUntilIdle()
        val endpoint = alice.manager.state.value.endpoints.single()
        assertThat(endpoint.name).isEqualTo("Bob")
        alice.manager.connect(endpoint)
        advanceUntilIdle()
    }

    private val note = Note(id = 7, title = "Door code", body = "4821", createdAt = 1L, updatedAt = 1L)

    @Test
    fun `handshake gives both sides a secure session with the same safety number`() = runTest {
        val (alice, bob) = devices()
        connect(alice, bob)

        val a = alice.manager.state.value.session!!
        val b = bob.manager.state.value.session!!
        assertThat(a.status).isEqualTo(SessionStatus.Secure)
        assertThat(b.status).isEqualTo(SessionStatus.Secure)
        assertThat(a.peerName).isEqualTo("Bob")
        assertThat(b.peerName).isEqualTo("Alice")
        assertThat(a.safetyNumber).isEqualTo(b.safetyNumber)
        assertThat(a.trust).isEqualTo(PeerTrust.New)
        assertThat(a.peerKeyHex).isEqualTo(bob.identity.keyPair.publicKey.toHex())
        assertThat(alice.peers.peers.value).containsKey(bob.identity.keyPair.publicKey.toHex())
    }

    @Test
    fun `a shared note arrives decrypted and the sender gets a delivery ack`() = runTest {
        val (alice, bob) = devices()
        connect(alice, bob)

        assertThat(alice.manager.sendNote(note)).isTrue()
        advanceUntilIdle()

        val received = bob.notes.notes.value.single()
        assertThat(received.title).isEqualTo("Door code")
        assertThat(received.body).isEqualTo("4821")
        assertThat(received.receivedFrom).isEqualTo("Alice")
        assertThat(received.receivedFromKey).isEqualTo(alice.identity.keyPair.publicKey.toHex())
        assertThat(alice.manager.state.value.lastEvent).isEqualTo(ShareEvent.NoteDelivered("Door code"))

        // Nothing readable went over the wire.
        alice.transport.sent.forEach { assertThat(it.decodeToString()).doesNotContain("4821") }
    }

    @Test
    fun `verifying a peer is remembered for the next session`() = runTest {
        val (alice, bob) = devices()
        connect(alice, bob)
        alice.manager.markPeerVerified()
        assertThat(alice.manager.state.value.session!!.trust).isEqualTo(PeerTrust.Verified)

        alice.manager.disconnect()
        advanceUntilIdle()
        connect(alice, bob)
        assertThat(alice.manager.state.value.session!!.trust).isEqualTo(PeerTrust.Verified)
    }

    @Test
    fun `a verified name with a new identity key is flagged as key changed`() = runTest {
        val (alice, bob) = devices()
        // Alice verified someone called "Bob" before, with a different key.
        alice.peers.recordSeen("ab".repeat(32), "Bob", 0)
        alice.peers.setVerified("ab".repeat(32), true)

        connect(alice, bob)
        assertThat(alice.manager.state.value.session!!.trust).isEqualTo(PeerTrust.KeyChanged)
    }

    @Test
    fun `a tampered frame closes the session and nothing is stored`() = runTest {
        val (alice, bob) = devices()
        connect(alice, bob)

        alice.transport.interceptor = { bytes -> bytes.copyOf().also { it[it.size - 1] = (it.last().toInt() xor 1).toByte() } }
        alice.manager.sendNote(note)
        advanceUntilIdle()

        assertThat(bob.notes.notes.value).isEmpty()
        assertThat(bob.manager.state.value.lastEvent).isInstanceOf(ShareEvent.SecurityError::class.java)
        assertThat(bob.manager.state.value.session).isNull()
    }

    @Test
    fun `an encrypted frame before the handshake is rejected`() = runTest {
        val (_, bob) = devices()
        bob.transport.injectFromPeer(byteArrayOf(1, 2) + ByteArray(40))
        advanceUntilIdle()
        assertThat(bob.manager.state.value.lastEvent).isInstanceOf(ShareEvent.SecurityError::class.java)
    }

    @Test
    fun `sending without a session does nothing`() = runTest {
        val (alice, _) = devices()
        assertThat(alice.manager.sendNote(note)).isFalse()
    }
}

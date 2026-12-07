package io.github.mstfmert.securenotes.testutil

import io.github.mstfmert.securenotes.core.Clock
import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.data.NoteRepository
import io.github.mstfmert.securenotes.data.Peer
import io.github.mstfmert.securenotes.data.PeerRepository
import io.github.mstfmert.securenotes.security.IdentityKeyProvider
import io.github.mstfmert.securenotes.security.KeyWrapper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class MutableClock(var now: Long = 1_700_000_000_000L) : Clock {
    override fun nowMillis(): Long = now
}

class FakeNoteRepository : NoteRepository {
    val notes = MutableStateFlow<List<Note>>(emptyList())
    private var nextId = 1L

    override fun observeNotes(query: String): Flow<List<Note>> = notes.map { list ->
        list.filter { query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true) }
            .sortedByDescending { it.updatedAt }
    }

    override suspend fun get(id: Long): Note? = notes.value.firstOrNull { it.id == id }

    override suspend fun save(note: Note): Long {
        return if (note.id == 0L) {
            val id = nextId++
            notes.value = notes.value + note.copy(id = id)
            id
        } else {
            notes.value = notes.value.map { if (it.id == note.id) note else it }
            note.id
        }
    }

    override suspend fun delete(id: Long) {
        notes.value = notes.value.filterNot { it.id == id }
    }

    override suspend fun deleteExpired(now: Long): Int {
        val before = notes.value.size
        notes.value = notes.value.filterNot { it.isExpired(now) }
        return before - notes.value.size
    }
}

class FakePeerRepository : PeerRepository {
    val peers = MutableStateFlow<Map<String, Peer>>(emptyMap())

    override fun observePeers(): Flow<List<Peer>> = peers.map { it.values.toList() }
    override suspend fun get(identityKeyHex: String): Peer? = peers.value[identityKeyHex]
    override suspend fun findVerifiedByName(name: String): List<Peer> =
        peers.value.values.filter { it.displayName == name && it.verified }

    override suspend fun recordSeen(identityKeyHex: String, displayName: String, now: Long): Peer {
        val peer = peers.value[identityKeyHex]?.copy(displayName = displayName, lastSeenAt = now)
            ?: Peer(identityKeyHex, displayName, now, now, verified = false)
        peers.value = peers.value + (identityKeyHex to peer)
        return peer
    }

    override suspend fun setVerified(identityKeyHex: String, verified: Boolean) {
        peers.value[identityKeyHex]?.let { peers.value = peers.value + (identityKeyHex to it.copy(verified = verified)) }
    }

    override suspend fun forget(identityKeyHex: String) {
        peers.value = peers.value - identityKeyHex
    }
}

class FixedIdentityProvider(val keyPair: X25519KeyPair = X25519KeyPair.generate()) : IdentityKeyProvider {
    override suspend fun identity(): X25519KeyPair = keyPair
}

/** XOR "wrapping" - only for tests, proves the stored bytes are not the plaintext. */
class FakeKeyWrapper : KeyWrapper {
    override fun wrap(plaintext: ByteArray): ByteArray = byteArrayOf(0x7A) + plaintext.map { (it.toInt() xor 0x5C).toByte() }
    override fun unwrap(wrapped: ByteArray): ByteArray {
        require(wrapped[0] == 0x7A.toByte())
        return wrapped.drop(1).map { (it.toInt() xor 0x5C).toByte() }.toByteArray()
    }
}

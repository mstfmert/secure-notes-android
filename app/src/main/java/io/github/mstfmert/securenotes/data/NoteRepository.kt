package io.github.mstfmert.securenotes.data

import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeNotes(query: String = ""): Flow<List<Note>>
    suspend fun get(id: Long): Note?
    /** Inserts when [Note.id] is 0, otherwise updates. Returns the note id. */
    suspend fun save(note: Note): Long
    suspend fun delete(id: Long)
    suspend fun deleteExpired(now: Long): Int
}

interface PeerRepository {
    fun observePeers(): Flow<List<Peer>>
    suspend fun get(identityKeyHex: String): Peer?
    suspend fun findVerifiedByName(name: String): List<Peer>
    /** Records that we completed a handshake with [identityKeyHex]; keeps the verified flag. */
    suspend fun recordSeen(identityKeyHex: String, displayName: String, now: Long): Peer
    suspend fun setVerified(identityKeyHex: String, verified: Boolean)
    suspend fun forget(identityKeyHex: String)
}

package io.github.mstfmert.securenotes.data

import io.github.mstfmert.securenotes.data.db.NoteDao
import io.github.mstfmert.securenotes.data.db.PeerDao
import io.github.mstfmert.securenotes.data.db.PeerEntity
import io.github.mstfmert.securenotes.data.db.toEntity
import io.github.mstfmert.securenotes.data.db.toNote
import io.github.mstfmert.securenotes.data.db.toPeer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RoomNoteRepository @Inject constructor(private val dao: NoteDao) : NoteRepository {

    override fun observeNotes(query: String): Flow<List<Note>> {
        val source = if (query.isBlank()) dao.observeAll() else dao.search(query.trim())
        return source.map { list -> list.map { it.toNote() } }
    }

    override suspend fun get(id: Long): Note? = dao.getById(id)?.toNote()

    override suspend fun save(note: Note): Long =
        if (note.id == 0L) dao.insert(note.toEntity()) else note.id.also { dao.update(note.toEntity()) }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun deleteExpired(now: Long): Int = dao.deleteExpired(now)
}

class RoomPeerRepository @Inject constructor(private val dao: PeerDao) : PeerRepository {

    override fun observePeers(): Flow<List<Peer>> = dao.observeAll().map { list -> list.map { it.toPeer() } }

    override suspend fun get(identityKeyHex: String): Peer? = dao.getByKey(identityKeyHex)?.toPeer()

    override suspend fun findVerifiedByName(name: String): List<Peer> = dao.findVerifiedByName(name).map { it.toPeer() }

    override suspend fun recordSeen(identityKeyHex: String, displayName: String, now: Long): Peer {
        val existing = dao.getByKey(identityKeyHex)
        val entity = existing?.copy(displayName = displayName, lastSeenAt = now)
            ?: PeerEntity(identityKeyHex, displayName, firstSeenAt = now, lastSeenAt = now, verified = false)
        dao.upsert(entity)
        return entity.toPeer()
    }

    override suspend fun setVerified(identityKeyHex: String, verified: Boolean) {
        dao.setVerified(identityKeyHex, verified)
    }

    override suspend fun forget(identityKeyHex: String) {
        dao.delete(identityKeyHex)
    }
}

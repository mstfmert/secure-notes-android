package io.github.mstfmert.securenotes.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.db.AppDatabase
import io.github.mstfmert.securenotes.data.db.NoteDao
import io.github.mstfmert.securenotes.data.db.NoteEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * DAO tests on an in-memory Room database (Robolectric). The SQLCipher layer is exercised by the
 * instrumented `EncryptedDatabaseTest`, because the native library does not load on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class NoteDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: NoteDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.noteDao()
    }

    @After
    fun tearDown() = db.close()

    private fun entity(title: String, body: String = "", updatedAt: Long = 0, expiresAt: Long? = null) =
        NoteEntity(0, title, body, createdAt = 0, updatedAt = updatedAt, expiresAt = expiresAt, receivedFrom = null, receivedFromKey = null)

    @Test
    fun insertAndReadBack() = runTest {
        val id = dao.insert(entity("Hello", "World"))
        val loaded = dao.getById(id)!!
        assertThat(loaded.title).isEqualTo("Hello")
        assertThat(loaded.body).isEqualTo("World")
    }

    @Test
    fun observeAllIsOrderedByUpdatedAtDescending() = runTest {
        dao.insert(entity("a", updatedAt = 1))
        dao.insert(entity("c", updatedAt = 3))
        dao.insert(entity("b", updatedAt = 2))
        assertThat(dao.observeAll().first().map { it.title }).containsExactly("c", "b", "a").inOrder()
    }

    @Test
    fun searchMatchesTitleAndBody() = runTest {
        dao.insert(entity("Groceries", "milk, eggs"))
        dao.insert(entity("Passwords", "router: hunter2"))
        assertThat(dao.search("milk").first().map { it.title }).containsExactly("Groceries")
        assertThat(dao.search("pass").first().map { it.title }).containsExactly("Passwords")
    }

    @Test
    fun updateChangesTheRow() = runTest {
        val id = dao.insert(entity("v1"))
        dao.update(dao.getById(id)!!.copy(title = "v2"))
        assertThat(dao.getById(id)!!.title).isEqualTo("v2")
    }

    @Test
    fun deleteExpiredRemovesOnlyExpiredNotes() = runTest {
        dao.insert(entity("keep forever"))
        dao.insert(entity("expired", expiresAt = 100))
        dao.insert(entity("expires exactly now", expiresAt = 200))
        dao.insert(entity("future", expiresAt = 300))

        val deleted = dao.deleteExpired(now = 200)

        assertThat(deleted).isEqualTo(2)
        assertThat(dao.observeAll().first().map { it.title }).containsExactly("keep forever", "future")
    }

    @Test
    fun repositoryInsertsThenUpdates() = runTest {
        val repository = RoomNoteRepository(dao)
        val id = repository.save(Note(title = "t", body = "b", createdAt = 1, updatedAt = 1))
        repository.save(repository.get(id)!!.copy(body = "changed"))
        assertThat(repository.observeNotes().first().single().body).isEqualTo("changed")
    }
}

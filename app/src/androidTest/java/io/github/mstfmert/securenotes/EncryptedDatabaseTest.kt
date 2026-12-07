package io.github.mstfmert.securenotes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.db.AppDatabase
import io.github.mstfmert.securenotes.data.db.NoteEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.security.SecureRandom

/** Runs against the real SQLCipher native library on a device or emulator. */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "encrypted-test-${System.nanoTime()}.db"
    private val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test
    fun databaseFileIsNotPlainSqlite() = runBlocking {
        val db = AppDatabase.encrypted(context, passphrase, name)
        db.noteDao().insert(NoteEntity(0, "MARKER-TITLE", "MARKER-BODY", 1, 1, null, null, null))
        db.close()

        val bytes = context.getDatabasePath(name).readBytes()
        val header = bytes.copyOfRange(0, 16).decodeToString()
        assertThat(header).isNotEqualTo("SQLite format 3\u0000")
        assertThat(bytes.decodeToString(throwOnInvalidSequence = false)).doesNotContain("MARKER-BODY")
    }

    @Test
    fun dataSurvivesReopeningWithTheSamePassphrase() = runBlocking {
        AppDatabase.encrypted(context, passphrase, name).apply {
            noteDao().insert(NoteEntity(0, "kept", "", 1, 1, null, null, null))
            close()
        }
        val reopened = AppDatabase.encrypted(context, passphrase, name)
        assertThat(reopened.noteDao().getById(1)?.title).isEqualTo("kept")
        reopened.close()
    }

    @Test
    fun wrongPassphraseCannotOpenTheDatabase() {
        runBlocking {
            AppDatabase.encrypted(context, passphrase, name).apply {
                noteDao().insert(NoteEntity(0, "secret", "", 1, 1, null, null, null))
                close()
            }
        }
        val wrong = AppDatabase.encrypted(context, ByteArray(32), name)
        assertThrows(Exception::class.java) { runBlocking { wrong.noteDao().getById(1) } }
        wrong.close()
    }
}

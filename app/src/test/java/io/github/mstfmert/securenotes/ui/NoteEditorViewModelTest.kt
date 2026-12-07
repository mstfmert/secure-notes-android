package io.github.mstfmert.securenotes.ui

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.testutil.FakeNoteRepository
import io.github.mstfmert.securenotes.testutil.MainDispatcherRule
import io.github.mstfmert.securenotes.testutil.MutableClock
import io.github.mstfmert.securenotes.ui.editor.ExpiryOption
import io.github.mstfmert.securenotes.ui.editor.NoteEditorViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class NoteEditorViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = MutableClock(now = 1_000_000)
    private val repository = FakeNoteRepository()

    private fun viewModel(noteId: Long = 0) =
        NoteEditorViewModel(SavedStateHandle(mapOf("noteId" to noteId)), repository, clock)

    @Test
    fun `blank note cannot be saved`() = runTest {
        val vm = viewModel()
        assertThat(vm.uiState.value.canSave).isFalse()
        assertThat(vm.saveNow()).isNull()
        assertThat(repository.notes.value).isEmpty()
    }

    @Test
    fun `new note is inserted with timestamps`() = runTest {
        val vm = viewModel()
        vm.onTitleChange("  Shopping  ")
        vm.onBodyChange("milk")
        vm.save()

        val saved = repository.notes.value.single()
        assertThat(saved.title).isEqualTo("Shopping")
        assertThat(saved.body).isEqualTo("milk")
        assertThat(saved.createdAt).isEqualTo(clock.now)
        assertThat(saved.expiresAt).isNull()
        assertThat(vm.uiState.value.isSaved).isTrue()
    }

    @Test
    fun `self-destruct timer sets an absolute expiry`() = runTest {
        val vm = viewModel()
        vm.onTitleChange("Door code")
        vm.onExpiryChange(ExpiryOption.OneHour)
        vm.saveNow()
        assertThat(repository.notes.value.single().expiresAt).isEqualTo(clock.now + 3_600_000)
    }

    @Test
    fun `editing an existing note keeps its expiry and creation time`() = runTest {
        val id = repository.save(Note(title = "Old", body = "x", createdAt = 5, updatedAt = 5, expiresAt = 9_999_999))
        val vm = viewModel(id)
        assertThat(vm.uiState.value.title).isEqualTo("Old")
        // An expiring note shows its countdown instead of pre-selecting a timer chip.
        assertThat(vm.uiState.value.expiry).isNull()

        clock.now += 1_000
        vm.onTitleChange("New")
        vm.saveNow()

        val saved = repository.notes.value.single()
        assertThat(saved.title).isEqualTo("New")
        assertThat(saved.createdAt).isEqualTo(5)
        assertThat(saved.updatedAt).isEqualTo(clock.now)
        assertThat(saved.expiresAt).isEqualTo(9_999_999)
    }

    @Test
    fun `delete removes an existing note`() = runTest {
        val id = repository.save(Note(title = "Bye", body = "", createdAt = 1, updatedAt = 1))
        val vm = viewModel(id)
        vm.delete()
        assertThat(repository.notes.value).isEmpty()
        assertThat(vm.uiState.value.isDeleted).isTrue()
    }

    @Test
    fun `choosing Never removes an existing expiry`() = runTest {
        val id = repository.save(Note(title = "Temp", body = "", createdAt = 1, updatedAt = 1, expiresAt = 9_999_999))
        val vm = viewModel(id)
        vm.onExpiryChange(ExpiryOption.Never)
        vm.saveNow()
        assertThat(repository.notes.value.single().expiresAt).isNull()
    }

    @Test
    fun `title length is capped`() = runTest {
        val vm = viewModel()
        vm.onTitleChange("x".repeat(500))
        assertThat(vm.uiState.value.title).hasLength(NoteEditorViewModel.MAX_TITLE)
    }
}

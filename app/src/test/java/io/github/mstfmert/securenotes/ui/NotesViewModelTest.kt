package io.github.mstfmert.securenotes.ui

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.testutil.FakeNoteRepository
import io.github.mstfmert.securenotes.testutil.MainDispatcherRule
import io.github.mstfmert.securenotes.testutil.MutableClock
import io.github.mstfmert.securenotes.ui.notes.NotesViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class NotesViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val clock = MutableClock(now = 10_000)
    private val repository = FakeNoteRepository()

    private fun note(id: Long, title: String, updatedAt: Long, expiresAt: Long? = null) =
        Note(id = id, title = title, body = "", createdAt = 0, updatedAt = updatedAt, expiresAt = expiresAt)

    @Test
    fun `shows notes newest first and hides expired ones`() = runTest {
        repository.notes.value = listOf(
            note(1, "old", updatedAt = 1),
            note(2, "new", updatedAt = 5),
            note(3, "expired", updatedAt = 9, expiresAt = 9_999),
            note(4, "expires later", updatedAt = 3, expiresAt = 20_000),
        )
        val viewModel = NotesViewModel(repository, clock)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.isLoading).isFalse()
            assertThat(state.notes.map { it.title }).containsExactly("new", "expires later", "old").inOrder()
        }
    }

    @Test
    fun `search filters by title and body`() = runTest {
        repository.notes.value = listOf(note(1, "Groceries", 1), note(2, "Wi-Fi password", 2))
        val viewModel = NotesViewModel(repository, clock)

        viewModel.uiState.test {
            skipItems(1)
            viewModel.onQueryChange("wi-fi")
            val state = expectMostRecentItem()
            assertThat(state.query).isEqualTo("wi-fi")
            assertThat(state.notes.map { it.title }).containsExactly("Wi-Fi password")
        }
    }

    @Test
    fun `delete removes the note`() = runTest {
        repository.notes.value = listOf(note(1, "a", 1), note(2, "b", 2))
        val viewModel = NotesViewModel(repository, clock)
        viewModel.delete(1)
        assertThat(repository.notes.value.map { it.id }).containsExactly(2L)
    }
}

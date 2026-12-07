package io.github.mstfmert.securenotes.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.ui.notes.NotesScreen
import io.github.mstfmert.securenotes.ui.notes.NotesTestTags
import io.github.mstfmert.securenotes.ui.notes.NotesUiState
import io.github.mstfmert.securenotes.ui.theme.SecureNotesTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI tests, run on the JVM with Robolectric (no emulator needed in CI). */
@RunWith(AndroidJUnit4::class)
class NotesScreenTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_700_000_000_000L

    private fun setContent(
        state: NotesUiState,
        onOpenNote: (Long) -> Unit = {},
        onNewNote: () -> Unit = {},
        onQueryChange: (String) -> Unit = {},
    ) = compose.setContent {
        SecureNotesTheme(dynamicColor = false) {
            NotesScreen(
                state = state,
                onQueryChange = onQueryChange,
                onOpenNote = onOpenNote,
                onNewNote = onNewNote,
                onOpenShare = {},
                onOpenIdentity = {},
                now = now,
            )
        }
    }

    @Test
    fun emptyStateExplainsEncryption() {
        setContent(NotesUiState(isLoading = false))
        compose.onNodeWithTag(NotesTestTags.EMPTY).assertIsDisplayed()
        compose.onNodeWithText("encrypted database", substring = true).assertIsDisplayed()
    }

    @Test
    fun notesShowTitleAndBadges() {
        setContent(
            NotesUiState(
                isLoading = false,
                notes = listOf(
                    Note(1, "Door code", "4821", now, now, expiresAt = now + 2 * 60 * 60 * 1000),
                    Note(2, "From a friend", "hi", now, now - 1, receivedFrom = "Pixel 9"),
                ),
            ),
        )
        compose.onNodeWithText("Door code").assertIsDisplayed()
        compose.onNodeWithText("2 h").assertIsDisplayed()
        compose.onNodeWithText("From Pixel 9").assertIsDisplayed()
    }

    @Test
    fun clickingANoteOpensIt() {
        var opened = -1L
        setContent(NotesUiState(isLoading = false, notes = listOf(Note(42, "Tap me", "", now, now))), onOpenNote = { opened = it })
        compose.onNodeWithTag(NotesTestTags.note(42)).performClick()
        assertThat(opened).isEqualTo(42L)
    }

    @Test
    fun fabCreatesANewNote() {
        var created = false
        setContent(NotesUiState(isLoading = false), onNewNote = { created = true })
        compose.onNodeWithTag(NotesTestTags.NEW_NOTE).performClick()
        assertThat(created).isTrue()
    }

    @Test
    fun typingInSearchReportsTheQuery() {
        var query = ""
        setContent(NotesUiState(isLoading = false), onQueryChange = { query = it })
        compose.onNodeWithTag(NotesTestTags.SEARCH).performTextInput("wifi")
        assertThat(query).isEqualTo("wifi")
    }
}

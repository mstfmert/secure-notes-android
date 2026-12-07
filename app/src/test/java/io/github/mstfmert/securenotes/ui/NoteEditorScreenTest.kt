package io.github.mstfmert.securenotes.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.ui.editor.EditorTestTags
import io.github.mstfmert.securenotes.ui.editor.ExpiryOption
import io.github.mstfmert.securenotes.ui.editor.NoteEditorScreen
import io.github.mstfmert.securenotes.ui.editor.NoteEditorUiState
import io.github.mstfmert.securenotes.ui.theme.SecureNotesTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoteEditorScreenTest {
    @get:Rule val compose = createComposeRule()

    private var saved = false

    private fun setStatefulContent(initial: NoteEditorUiState = NoteEditorUiState()) = compose.setContent {
        var state by remember { mutableStateOf(initial) }
        SecureNotesTheme(dynamicColor = false) {
            NoteEditorScreen(
                state = state,
                onTitleChange = { state = state.copy(title = it) },
                onBodyChange = { state = state.copy(body = it) },
                onExpiryChange = { state = state.copy(expiry = it) },
                onSave = { saved = true },
                onDelete = {},
                onShare = {},
                onBack = {},
            )
        }
    }

    @Test
    fun saveIsDisabledUntilSomethingIsTyped() {
        setStatefulContent()
        compose.onNodeWithTag(EditorTestTags.SAVE).assertIsNotEnabled()
        compose.onNodeWithTag(EditorTestTags.TITLE).performTextInput("Groceries")
        compose.onNodeWithTag(EditorTestTags.SAVE).assertIsEnabled().performClick()
        assertThat(saved).isTrue()
    }

    @Test
    fun choosingATimerSelectsIt() {
        setStatefulContent()
        compose.onNodeWithTag(EditorTestTags.expiry(ExpiryOption.OneDay)).performClick()
        compose.onNodeWithTag(EditorTestTags.expiry(ExpiryOption.OneDay)).assertIsSelected()
    }

    @Test
    fun receivedNotesShowTheirOrigin() {
        setStatefulContent(NoteEditorUiState(noteId = 3, title = "Hi", receivedFrom = "Pixel 9"))
        compose.onNodeWithText("Received from Pixel 9", substring = true).assertExists()
        compose.onNodeWithTag(EditorTestTags.DELETE).assertExists()
    }
}

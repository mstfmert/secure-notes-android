package io.github.mstfmert.securenotes

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.mstfmert.securenotes.ui.editor.EditorTestTags
import io.github.mstfmert.securenotes.ui.notes.NotesTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Full stack on a device: Compose UI -> ViewModel -> Room -> SQLCipher, keys in the Android Keystore. */
@RunWith(AndroidJUnit4::class)
class CreateNoteEndToEndTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun createdNoteAppearsInTheList() {
        val title = "E2E note ${System.nanoTime()}"
        compose.onNodeWithTag(NotesTestTags.NEW_NOTE).performClick()
        compose.onNodeWithTag(EditorTestTags.TITLE).performTextInput(title)
        compose.onNodeWithTag(EditorTestTags.BODY).performTextInput("stored encrypted at rest")
        compose.onNodeWithTag(EditorTestTags.SAVE).performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(title).assertExists()
    }
}

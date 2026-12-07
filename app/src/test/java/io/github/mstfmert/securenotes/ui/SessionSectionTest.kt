package io.github.mstfmert.securenotes.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.crypto.SafetyNumber
import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import io.github.mstfmert.securenotes.share.PeerSession
import io.github.mstfmert.securenotes.share.PeerTrust
import io.github.mstfmert.securenotes.share.SessionStatus
import io.github.mstfmert.securenotes.ui.components.SAFETY_NUMBER_TAG
import io.github.mstfmert.securenotes.ui.share.SessionSection
import io.github.mstfmert.securenotes.ui.share.ShareTestTags
import io.github.mstfmert.securenotes.ui.theme.SecureNotesTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionSectionTest {
    @get:Rule val compose = createComposeRule()

    private val number = SafetyNumber.of(X25519KeyPair.generate().publicKey, X25519KeyPair.generate().publicKey)

    private fun setContent(trust: PeerTrust, canSend: Boolean = true, onVerify: () -> Unit = {}) = compose.setContent {
        SecureNotesTheme(dynamicColor = false) {
            Column {
                SessionSection(
                    session = PeerSession("e1", "Pixel 9", SessionStatus.Secure, number, "00".repeat(32), trust),
                    canSend = canSend,
                    onVerify = onVerify,
                    onSendNote = {},
                    onDisconnect = {},
                )
            }
        }
    }

    @Test
    fun showsAllTwelveSafetyNumberGroups() {
        setContent(PeerTrust.New)
        compose.onNodeWithTag(SAFETY_NUMBER_TAG).assertExists()
        number.groups.forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun unverifiedPeerCanBeVerified() {
        var verified = false
        setContent(PeerTrust.New, onVerify = { verified = true })
        compose.onNodeWithTag(ShareTestTags.VERIFY).performClick()
        assertThat(verified).isTrue()
    }

    @Test
    fun verifiedPeerHidesTheVerifyButton() {
        setContent(PeerTrust.Verified)
        compose.onNodeWithTag(ShareTestTags.VERIFY).assertDoesNotExist()
        compose.onNodeWithText("Verified device").assertExists()
    }

    @Test
    fun changedKeyShowsAWarning() {
        setContent(PeerTrust.KeyChanged)
        compose.onNodeWithText("verified before with a different key", substring = true).assertExists()
    }

    @Test
    fun sendIsDisabledWithoutANote() {
        setContent(PeerTrust.Verified, canSend = false)
        compose.onNodeWithTag(ShareTestTags.SEND).assertIsNotEnabled()
    }
}

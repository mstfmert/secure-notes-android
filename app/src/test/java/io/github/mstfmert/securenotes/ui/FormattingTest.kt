package io.github.mstfmert.securenotes.ui

import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.ui.components.relativeTime
import io.github.mstfmert.securenotes.ui.components.remainingTime
import org.junit.Test

class FormattingTest {
    private val minute = 60_000L

    @Test
    fun `remaining time rounds up`() {
        assertThat(remainingTime(expiresAt = 24 * 60 * minute - 1, now = 0)).isEqualTo("24 h")
        assertThat(remainingTime(expiresAt = 7 * 24 * 60 * minute - 5 * minute, now = 0)).isEqualTo("7 d")
        assertThat(remainingTime(expiresAt = 59 * minute, now = 0)).isEqualTo("59 min")
        assertThat(remainingTime(expiresAt = 59 * minute + 1, now = 0)).isEqualTo("1 h")
        assertThat(remainingTime(expiresAt = 30_000, now = 0)).isEqualTo("1 min")
    }

    @Test
    fun `fresh notes say just now`() {
        assertThat(relativeTime(timestamp = 1_000, now = 1_500)).isEqualTo("Just now")
    }

    @Test
    fun `expired notes show less than a minute`() {
        assertThat(remainingTime(expiresAt = 0, now = 10)).isEqualTo("<1 min")
    }
}

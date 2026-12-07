package io.github.mstfmert.securenotes.crypto

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SafetyNumberTest {
    private val a = X25519KeyPair.generate().publicKey
    private val b = X25519KeyPair.generate().publicKey

    @Test
    fun `is the same on both devices`() {
        assertThat(SafetyNumber.of(a, b)).isEqualTo(SafetyNumber.of(b, a))
    }

    @Test
    fun `has twelve groups of five digits`() {
        val number = SafetyNumber.of(a, b)
        assertThat(number.groups).hasSize(12)
        number.groups.forEach { assertThat(it).matches("\\d{5}") }
        assertThat(number.digits).hasLength(60)
        assertThat(number.formatted().lines()).hasSize(3)
    }

    @Test
    fun `changes when either key changes`() {
        val c = X25519KeyPair.generate().publicKey
        assertThat(SafetyNumber.of(a, c)).isNotEqualTo(SafetyNumber.of(a, b))
        assertThat(SafetyNumber.of(c, b)).isNotEqualTo(SafetyNumber.of(a, b))
    }

    @Test
    fun `is deterministic`() {
        assertThat(SafetyNumber.of(a, b).digits).isEqualTo(SafetyNumber.of(a.copyOf(), b.copyOf()).digits)
    }
}

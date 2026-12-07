package io.github.mstfmert.securenotes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.security.AndroidKeystoreKeyWrapper
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class AndroidKeystoreKeyWrapperTest {
    private val alias = "test-${System.nanoTime()}"
    private val wrapper = AndroidKeystoreKeyWrapper(alias)

    @Test
    fun wrapAndUnwrapRoundTrip() {
        val secret = ByteArray(32) { it.toByte() }
        val wrapped = wrapper.wrap(secret)
        assertThat(wrapped).isNotEqualTo(secret)
        assertThat(wrapper.unwrap(wrapped)).isEqualTo(secret)
    }

    @Test
    fun everyWrapUsesAFreshIv() {
        val secret = ByteArray(32)
        assertThat(wrapper.wrap(secret)).isNotEqualTo(wrapper.wrap(secret))
    }

    @Test
    fun tamperedBlobIsRejected() {
        val wrapped = wrapper.wrap(ByteArray(32))
        wrapped[wrapped.size - 1] = (wrapped.last().toInt() xor 1).toByte()
        assertThrows(Exception::class.java) { wrapper.unwrap(wrapped) }
    }

    @Test
    fun keyMaterialIsNotExportable() {
        wrapper.wrap(ByteArray(1)) // creates the key
        val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(alias, null)
        assertThat(key.encoded).isNull()
    }
}

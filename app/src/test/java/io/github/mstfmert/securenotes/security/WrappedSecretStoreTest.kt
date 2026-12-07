package io.github.mstfmert.securenotes.security

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.mstfmert.securenotes.testutil.FakeKeyWrapper
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import android.content.Context

@RunWith(AndroidJUnit4::class)
class WrappedSecretStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.noBackupFilesDir, "keys/test-${System.nanoTime()}.key")

    @Test
    fun createsTheSecretOnceAndReusesIt() {
        val store = WrappedSecretStore(file, FakeKeyWrapper())
        val first = store.getOrCreate(32)
        val second = WrappedSecretStore(file, FakeKeyWrapper()).getOrCreate(32)
        assertThat(first).hasLength(32)
        assertThat(second).isEqualTo(first)
    }

    @Test
    fun onlyTheWrappedFormIsWrittenToDisk() {
        val secret = WrappedSecretStore(file, FakeKeyWrapper()).getOrCreate(32)
        val onDisk = file.readBytes()
        assertThat(onDisk).isNotEqualTo(secret)
        assertThat(FakeKeyWrapper().unwrap(onDisk)).isEqualTo(secret)
    }

    @Test
    fun identityKeyIsStableAcrossProviders() = runTest {
        val first = KeystoreIdentityKeyProvider(WrappedSecretStore(file, FakeKeyWrapper())).identity()
        val second = KeystoreIdentityKeyProvider(WrappedSecretStore(file, FakeKeyWrapper())).identity()
        assertThat(second.publicKey).isEqualTo(first.publicKey)
    }
}

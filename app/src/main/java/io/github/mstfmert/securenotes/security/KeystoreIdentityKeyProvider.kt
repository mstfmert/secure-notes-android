package io.github.mstfmert.securenotes.security

import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The identity private key is generated once, then stored wrapped by the Android Keystore.
 * (The Keystore cannot hold X25519 keys on every API level, so it guards the key instead.)
 */
class KeystoreIdentityKeyProvider(private val store: WrappedSecretStore) : IdentityKeyProvider {

    private val mutex = Mutex()
    @Volatile private var cached: X25519KeyPair? = null

    override suspend fun identity(): X25519KeyPair = cached ?: mutex.withLock {
        cached ?: withContext(Dispatchers.IO) {
            val existing = store.getOrNull()
            val pair = if (existing != null) {
                X25519KeyPair.fromPrivateKey(existing)
            } else {
                X25519KeyPair.generate().also { store.put(it.privateKey) }
            }
            existing?.fill(0)
            pair
        }.also { cached = it }
    }
}

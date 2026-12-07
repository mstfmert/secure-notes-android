package io.github.mstfmert.securenotes.security

import io.github.mstfmert.securenotes.crypto.X25519KeyPair

/** Supplies this device's long-term X25519 identity key pair. */
interface IdentityKeyProvider {
    suspend fun identity(): X25519KeyPair
}

package io.github.mstfmert.securenotes.security

/**
 * Encrypts small secrets (database passphrase, identity private key) with a key that never
 * leaves secure hardware. Production uses [AndroidKeystoreKeyWrapper]; tests use a fake.
 */
interface KeyWrapper {
    fun wrap(plaintext: ByteArray): ByteArray
    fun unwrap(wrapped: ByteArray): ByteArray
}

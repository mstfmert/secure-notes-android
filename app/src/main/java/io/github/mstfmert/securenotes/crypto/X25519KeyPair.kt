package io.github.mstfmert.securenotes.crypto

import com.google.crypto.tink.subtle.X25519
import java.security.InvalidKeyException

/** An X25519 (Curve25519 Diffie-Hellman) key pair. Raw 32-byte keys, as in RFC 7748. */
class X25519KeyPair(val privateKey: ByteArray, val publicKey: ByteArray) {

    init {
        require(privateKey.size == KEY_SIZE && publicKey.size == KEY_SIZE) { "X25519 keys are 32 bytes" }
    }

    /**
     * Computes the shared secret with [peerPublicKey].
     * Rejects low-order peer points (all-zero output), as recommended by RFC 7748 section 6.1.
     */
    fun agree(peerPublicKey: ByteArray): ByteArray {
        if (peerPublicKey.size != KEY_SIZE) throw InvalidKeyException("Peer key must be 32 bytes")
        val shared = X25519.computeSharedSecret(privateKey, peerPublicKey)
        if (shared.all { it == 0.toByte() }) throw InvalidKeyException("Low-order peer public key")
        return shared
    }

    companion object {
        const val KEY_SIZE = 32

        fun generate(): X25519KeyPair = fromPrivateKey(X25519.generatePrivateKey())

        fun fromPrivateKey(privateKey: ByteArray): X25519KeyPair =
            X25519KeyPair(privateKey.copyOf(), X25519.publicFromPrivate(privateKey))
    }
}

package io.github.mstfmert.securenotes.crypto

import java.security.InvalidKeyException
import java.security.MessageDigest

/**
 * Directional AES-256 keys for one sharing session between two devices.
 *
 * Handshake (both sides send `identityKey` + a fresh `ephemeralKey`, see `HelloMessage`):
 *
 * 1. Roles are fixed without an initiator: the side whose identity key sorts lower is **A**.
 * 2. Three X25519 agreements, combined like X3DH / Noise KK:
 *    `ikm = DH(eA, eB) || DH(iA, eB) || DH(eA, iB)`
 *    - `DH(eA, eB)` gives forward secrecy (ephemeral keys are discarded after the session).
 *    - `DH(iA, eB)` and `DH(eA, iB)` bind both identity keys, so only the holders of the
 *      identity private keys can compute the session keys (implicit mutual authentication).
 * 3. `salt = SHA-256(eA_pub || eB_pub)`, `info = "SecureNotes/v1/session"`,
 *    `okm = HKDF-SHA256(ikm, salt, info, 64)` -> `keyAtoB = okm[0..32]`, `keyBtoA = okm[32..64]`.
 *
 * Users then compare the [SafetyNumber] of the identity keys to rule out a man in the middle.
 */
class SessionKeys private constructor(
    val sendKey: ByteArray,
    val receiveKey: ByteArray,
    val isRoleA: Boolean,
) {
    companion object {
        private val INFO = "SecureNotes/v1/session".encodeToByteArray()

        fun derive(
            localIdentity: X25519KeyPair,
            localEphemeral: X25519KeyPair,
            remoteIdentityKey: ByteArray,
            remoteEphemeralKey: ByteArray,
        ): SessionKeys {
            val order = compareUnsigned(localIdentity.publicKey, remoteIdentityKey)
            if (order == 0) throw InvalidKeyException("Peer presented our own identity key (reflection)")
            val isRoleA = order < 0

            val ikm = if (isRoleA) {
                localEphemeral.agree(remoteEphemeralKey) +   // DH(eA, eB)
                    localIdentity.agree(remoteEphemeralKey) + // DH(iA, eB)
                    localEphemeral.agree(remoteIdentityKey)   // DH(eA, iB)
            } else {
                localEphemeral.agree(remoteEphemeralKey) +   // DH(eB, eA)
                    localEphemeral.agree(remoteIdentityKey) + // DH(eB, iA)
                    localIdentity.agree(remoteEphemeralKey)   // DH(iB, eA)
            }

            val ephA = if (isRoleA) localEphemeral.publicKey else remoteEphemeralKey
            val ephB = if (isRoleA) remoteEphemeralKey else localEphemeral.publicKey
            val salt = MessageDigest.getInstance("SHA-256").digest(ephA + ephB)

            val okm = Hkdf.derive(ikm, salt, INFO, 2 * AeadCipher.KEY_SIZE)
            ikm.fill(0)
            val keyAtoB = okm.copyOfRange(0, AeadCipher.KEY_SIZE)
            val keyBtoA = okm.copyOfRange(AeadCipher.KEY_SIZE, okm.size)
            okm.fill(0)

            return if (isRoleA) SessionKeys(keyAtoB, keyBtoA, true) else SessionKeys(keyBtoA, keyAtoB, false)
        }
    }
}

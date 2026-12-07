package io.github.mstfmert.securenotes.share.protocol

import io.github.mstfmert.securenotes.crypto.AeadCipher
import io.github.mstfmert.securenotes.crypto.SafetyNumber
import io.github.mstfmert.securenotes.crypto.SessionKeys
import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import java.security.GeneralSecurityException
import java.util.Base64

/**
 * An established end-to-end encrypted channel with one peer.
 *
 * - Separate keys per direction (see [SessionKeys]).
 * - Strictly increasing sequence numbers per direction: replayed or reordered frames are rejected.
 * - Plaintext is a JSON [SecureMessage]; the transport only ever sees [Frame.Encrypted] bytes.
 */
class SecureChannel private constructor(
    private val keys: SessionKeys,
    val peerIdentityKey: ByteArray,
    val peerDisplayName: String,
    val safetyNumber: SafetyNumber,
    private val cipher: AeadCipher,
) {
    private var nextSendSequence = 0L
    private var lastReceivedSequence = -1L

    @Synchronized
    fun seal(message: SecureMessage): ByteArray {
        val sequence = nextSendSequence++
        val plaintext = ProtocolJson.encodeToString(SecureMessage.serializer(), message).encodeToByteArray()
        val sealed = cipher.encrypt(keys.sendKey, plaintext, Frame.header(sequence))
        return Frame.Encrypted(sequence, sealed).encode()
    }

    @Synchronized
    @Throws(GeneralSecurityException::class)
    fun open(frame: Frame.Encrypted): SecureMessage {
        if (frame.sequence <= lastReceivedSequence) {
            throw GeneralSecurityException("Replayed or out-of-order frame ${frame.sequence}")
        }
        val plaintext = cipher.decrypt(keys.receiveKey, frame.sealed, frame.header)
        lastReceivedSequence = frame.sequence
        return try {
            ProtocolJson.decodeFromString(SecureMessage.serializer(), plaintext.decodeToString())
        } catch (e: IllegalArgumentException) {
            throw GeneralSecurityException("Malformed message", e)
        }
    }

    fun close() {
        keys.sendKey.fill(0)
        keys.receiveKey.fill(0)
    }

    companion object {
        const val PROTOCOL_VERSION = 1
        private val encoder = Base64.getEncoder().withoutPadding()
        private val decoder = Base64.getDecoder()

        fun hello(displayName: String, identity: X25519KeyPair, ephemeral: X25519KeyPair) = HelloMessage(
            protocolVersion = PROTOCOL_VERSION,
            displayName = displayName,
            identityKey = encoder.encodeToString(identity.publicKey),
            ephemeralKey = encoder.encodeToString(ephemeral.publicKey),
        )

        @Throws(GeneralSecurityException::class)
        fun establish(
            identity: X25519KeyPair,
            ephemeral: X25519KeyPair,
            remoteHello: HelloMessage,
            cipher: AeadCipher = AeadCipher(),
        ): SecureChannel {
            if (remoteHello.protocolVersion != PROTOCOL_VERSION) {
                throw GeneralSecurityException("Unsupported protocol version ${remoteHello.protocolVersion}")
            }
            val remoteIdentity = decodeKey(remoteHello.identityKey)
            val remoteEphemeral = decodeKey(remoteHello.ephemeralKey)
            val keys = SessionKeys.derive(identity, ephemeral, remoteIdentity, remoteEphemeral)
            return SecureChannel(
                keys = keys,
                peerIdentityKey = remoteIdentity,
                peerDisplayName = remoteHello.displayName.take(MAX_NAME_LENGTH),
                safetyNumber = SafetyNumber.of(identity.publicKey, remoteIdentity),
                cipher = cipher,
            )
        }

        private fun decodeKey(value: String): ByteArray {
            val bytes = try {
                decoder.decode(value)
            } catch (e: IllegalArgumentException) {
                throw GeneralSecurityException("Invalid key encoding", e)
            }
            if (bytes.size != X25519KeyPair.KEY_SIZE) throw GeneralSecurityException("Invalid key length")
            return bytes
        }

        private const val MAX_NAME_LENGTH = 40
    }
}

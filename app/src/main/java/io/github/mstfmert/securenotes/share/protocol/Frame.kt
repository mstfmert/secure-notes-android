package io.github.mstfmert.securenotes.share.protocol

import java.nio.ByteBuffer
import java.security.GeneralSecurityException

/**
 * Wire format of every payload sent over the transport.
 *
 * ```
 * Hello:     [version:1][type=0x01][UTF-8 JSON HelloMessage]
 * Encrypted: [version:1][type=0x02][seq:8, big endian][nonce:12][ciphertext || tag:16]
 * ```
 * For encrypted frames the 10-byte header (version, type, seq) is the AEAD associated data,
 * so the sequence number cannot be changed without breaking authentication.
 */
sealed interface Frame {
    fun encode(): ByteArray

    data class Hello(val message: HelloMessage) : Frame {
        override fun encode(): ByteArray =
            byteArrayOf(VERSION, TYPE_HELLO) + ProtocolJson.encodeToString(HelloMessage.serializer(), message).encodeToByteArray()
    }

    class Encrypted(val sequence: Long, val sealed: ByteArray) : Frame {
        val header: ByteArray get() = header(sequence)
        override fun encode(): ByteArray = header + sealed
    }

    companion object {
        const val VERSION: Byte = 1
        const val TYPE_HELLO: Byte = 1
        const val TYPE_ENCRYPTED: Byte = 2
        const val HEADER_SIZE = 10

        fun header(sequence: Long): ByteArray =
            ByteBuffer.allocate(HEADER_SIZE).put(VERSION).put(TYPE_ENCRYPTED).putLong(sequence).array()

        @Throws(GeneralSecurityException::class)
        fun decode(bytes: ByteArray): Frame {
            if (bytes.size < 2) throw GeneralSecurityException("Frame too short")
            if (bytes[0] != VERSION) throw GeneralSecurityException("Unsupported protocol version ${bytes[0]}")
            return when (bytes[1]) {
                TYPE_HELLO -> try {
                    Hello(ProtocolJson.decodeFromString(HelloMessage.serializer(), bytes.decodeToString(2, bytes.size)))
                } catch (e: IllegalArgumentException) {
                    throw GeneralSecurityException("Malformed hello", e)
                }
                TYPE_ENCRYPTED -> {
                    if (bytes.size < HEADER_SIZE) throw GeneralSecurityException("Encrypted frame too short")
                    val sequence = ByteBuffer.wrap(bytes, 2, 8).long
                    Encrypted(sequence, bytes.copyOfRange(HEADER_SIZE, bytes.size))
                }
                else -> throw GeneralSecurityException("Unknown frame type ${bytes[1]}")
            }
        }
    }
}

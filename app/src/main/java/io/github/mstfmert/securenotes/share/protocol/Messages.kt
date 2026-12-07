package io.github.mstfmert.securenotes.share.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Sent in the clear as the first frame. Contains only public keys. */
@Serializable
data class HelloMessage(
    val protocolVersion: Int,
    val displayName: String,
    /** Base64 (no padding) of the 32-byte X25519 identity public key. */
    val identityKey: String,
    /** Base64 (no padding) of a fresh 32-byte X25519 ephemeral public key. */
    val ephemeralKey: String,
)

/** Messages carried inside encrypted frames. */
@Serializable
sealed interface SecureMessage {
    @Serializable
    @SerialName("note")
    data class SharedNote(val shareId: String, val title: String, val body: String, val createdAt: Long) : SecureMessage

    @Serializable
    @SerialName("ack")
    data class Ack(val shareId: String) : SecureMessage
}

internal val ProtocolJson = Json {
    ignoreUnknownKeys = true
    classDiscriminator = "type"
}

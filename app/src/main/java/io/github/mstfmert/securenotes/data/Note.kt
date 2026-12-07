package io.github.mstfmert.securenotes.data

data class Note(
    val id: Long = 0,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Epoch millis after which the note is hidden and later deleted by the cleanup worker. */
    val expiresAt: Long? = null,
    /** Set when the note arrived from another device over an encrypted nearby session. */
    val receivedFrom: String? = null,
    val receivedFromKey: String? = null,
) {
    fun isExpired(now: Long): Boolean = expiresAt != null && expiresAt <= now
    val isReceived: Boolean get() = receivedFrom != null
}

data class Peer(
    val identityKeyHex: String,
    val displayName: String,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val verified: Boolean,
)

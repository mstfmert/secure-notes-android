package io.github.mstfmert.securenotes.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.mstfmert.securenotes.data.Peer

@Entity(tableName = "peers")
data class PeerEntity(
    @PrimaryKey @ColumnInfo(name = "identity_key") val identityKeyHex: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "first_seen_at") val firstSeenAt: Long,
    @ColumnInfo(name = "last_seen_at") val lastSeenAt: Long,
    val verified: Boolean,
)

fun PeerEntity.toPeer() = Peer(identityKeyHex, displayName, firstSeenAt, lastSeenAt, verified)

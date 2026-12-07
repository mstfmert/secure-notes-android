package io.github.mstfmert.securenotes.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.mstfmert.securenotes.data.Note

@Entity(tableName = "notes", indices = [Index("updated_at"), Index("expires_at")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "expires_at") val expiresAt: Long?,
    @ColumnInfo(name = "received_from") val receivedFrom: String?,
    @ColumnInfo(name = "received_from_key") val receivedFromKey: String?,
)

fun NoteEntity.toNote() = Note(id, title, body, createdAt, updatedAt, expiresAt, receivedFrom, receivedFromKey)

fun Note.toEntity() = NoteEntity(id, title, body, createdAt, updatedAt, expiresAt, receivedFrom, receivedFromKey)

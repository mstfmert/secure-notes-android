package io.github.mstfmert.securenotes.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PeerDao {
    @Query("SELECT * FROM peers ORDER BY last_seen_at DESC")
    fun observeAll(): Flow<List<PeerEntity>>

    @Query("SELECT * FROM peers WHERE identity_key = :keyHex")
    suspend fun getByKey(keyHex: String): PeerEntity?

    @Query("SELECT * FROM peers WHERE display_name = :name AND verified = 1")
    suspend fun findVerifiedByName(name: String): List<PeerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(peer: PeerEntity)

    @Query("UPDATE peers SET verified = :verified WHERE identity_key = :keyHex")
    suspend fun setVerified(keyHex: String, verified: Boolean): Int

    @Query("DELETE FROM peers WHERE identity_key = :keyHex")
    suspend fun delete(keyHex: String): Int
}

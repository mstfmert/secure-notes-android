package io.github.mstfmert.securenotes.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.github.mstfmert.securenotes.core.toHex
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(entities = [NoteEntity::class, PeerEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun peerDao(): PeerDao

    companion object {
        const val NAME = "secure-notes.db"

        /**
         * Opens the database encrypted with SQLCipher (AES-256, page-level, HMAC-SHA512 per page).
         * [key] is a random 32-byte key that itself is wrapped by the Android Keystore.
         *
         * Because the key is already uniformly random, it is passed as a SQLCipher *raw key*
         * (`x'<64 hex chars>'`). That skips the password KDF (PBKDF2 with 256k iterations),
         * which only adds value for low-entropy passwords and costs ~1 s on every cold start.
         */
        fun encrypted(context: Context, key: ByteArray, name: String = NAME): AppDatabase {
            require(key.size == 32) { "SQLCipher raw key must be 32 bytes" }
            System.loadLibrary("sqlcipher")
            val rawKey = "x'${key.toHex()}'".encodeToByteArray()
            val factory = SupportOpenHelperFactory(rawKey)
            return Room.databaseBuilder(context, AppDatabase::class.java, name)
                .openHelperFactory(factory)
                .build()
        }
    }
}

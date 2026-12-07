package io.github.mstfmert.securenotes.security

import android.util.AtomicFile
import java.io.File
import java.security.SecureRandom

/**
 * Stores one random secret on disk, encrypted by a [KeyWrapper].
 *
 * Files live in `noBackupFilesDir`: they would be useless on another device anyway, because the
 * Keystore key that wraps them cannot be exported.
 */
class WrappedSecretStore(
    private val file: File,
    private val wrapper: KeyWrapper,
    private val random: SecureRandom = SecureRandom(),
) {
    @Synchronized
    fun getOrCreate(size: Int): ByteArray {
        val atomicFile = AtomicFile(file)
        if (file.exists()) {
            return wrapper.unwrap(atomicFile.readFully())
        }
        val secret = ByteArray(size).also(random::nextBytes)
        write(atomicFile, wrapper.wrap(secret))
        return secret
    }

    @Synchronized
    fun put(secret: ByteArray) = write(AtomicFile(file), wrapper.wrap(secret))

    @Synchronized
    fun getOrNull(): ByteArray? = if (file.exists()) wrapper.unwrap(AtomicFile(file).readFully()) else null

    private fun write(atomicFile: AtomicFile, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val out = atomicFile.startWrite()
        try {
            out.write(bytes)
            atomicFile.finishWrite(out)
        } catch (e: Exception) {
            atomicFile.failWrite(out)
            throw e
        }
    }
}

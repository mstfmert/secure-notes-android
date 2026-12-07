package io.github.mstfmert.securenotes.crypto

import java.security.MessageDigest

/**
 * A 60-digit "safety number" derived from the two identity public keys of a conversation,
 * in the spirit of Signal's safety numbers.
 *
 * Both devices compute the same number regardless of who is "local", because the keys are
 * sorted before hashing. Users compare the digits out loud (or side by side); if they match,
 * nobody is sitting in the middle of the exchange.
 *
 * Derivation: `d0 = SHA-512(version || lowKey || highKey)`, then `ITERATIONS` rounds of
 * `d = SHA-512(d || lowKey || highKey)`. The first 60 bytes are cut into twelve 5-byte chunks;
 * each chunk becomes a 5-digit group (`big-endian uint40 mod 100000`).
 */
class SafetyNumber private constructor(val groups: List<String>) {

    val digits: String get() = groups.joinToString("")

    /** Human friendly form: three lines of four groups. */
    fun formatted(): String = groups.chunked(4).joinToString("\n") { it.joinToString(" ") }

    override fun equals(other: Any?): Boolean = other is SafetyNumber && other.groups == groups
    override fun hashCode(): Int = groups.hashCode()
    override fun toString(): String = groups.joinToString(" ")

    companion object {
        private const val VERSION: Byte = 1
        private const val ITERATIONS = 5200
        private const val GROUPS = 12
        private const val BYTES_PER_GROUP = 5

        fun of(keyA: ByteArray, keyB: ByteArray): SafetyNumber {
            require(keyA.size == X25519KeyPair.KEY_SIZE && keyB.size == X25519KeyPair.KEY_SIZE)
            val (low, high) = if (compareUnsigned(keyA, keyB) <= 0) keyA to keyB else keyB to keyA
            val sha = MessageDigest.getInstance("SHA-512")
            sha.update(VERSION)
            sha.update(low)
            sha.update(high)
            var digest = sha.digest()
            repeat(ITERATIONS) {
                sha.update(digest)
                sha.update(low)
                sha.update(high)
                digest = sha.digest()
            }
            val groups = (0 until GROUPS).map { index ->
                var value = 0L
                for (i in 0 until BYTES_PER_GROUP) {
                    value = (value shl 8) or (digest[index * BYTES_PER_GROUP + i].toLong() and 0xFF)
                }
                (value % 100_000).toString().padStart(5, '0')
            }
            return SafetyNumber(groups)
        }
    }
}

/** Lexicographic comparison of byte arrays treating bytes as unsigned. */
internal fun compareUnsigned(a: ByteArray, b: ByteArray): Int {
    for (i in 0 until minOf(a.size, b.size)) {
        val diff = (a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF)
        if (diff != 0) return diff
    }
    return a.size - b.size
}

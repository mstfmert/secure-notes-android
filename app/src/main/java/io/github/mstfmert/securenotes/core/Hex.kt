package io.github.mstfmert.securenotes.core

private const val HEX_DIGITS = "0123456789abcdef"

fun ByteArray.toHex(): String = buildString(size * 2) {
    for (b in this@toHex) {
        val v = b.toInt() and 0xFF
        append(HEX_DIGITS[v ushr 4])
        append(HEX_DIGITS[v and 0x0F])
    }
}

fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "Hex string must have an even length" }
    return ByteArray(length / 2) { i ->
        val hi = Character.digit(this[2 * i], 16)
        val lo = Character.digit(this[2 * i + 1], 16)
        require(hi >= 0 && lo >= 0) { "Invalid hex character" }
        ((hi shl 4) or lo).toByte()
    }
}

/** Short, human readable key fingerprint: first 8 bytes of the key, grouped, e.g. `3f2a 91c0 ...`. */
fun ByteArray.shortFingerprint(): String = copyOfRange(0, minOf(8, size)).toHex().chunked(4).joinToString(" ")

package io.github.mstfmert.securenotes.core

/** Wall-clock abstraction so time-dependent code (expiry, cleanup) is testable. */
fun interface Clock {
    fun nowMillis(): Long

    companion object {
        val System: Clock = Clock { java.lang.System.currentTimeMillis() }
    }
}

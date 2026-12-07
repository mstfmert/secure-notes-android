package io.github.mstfmert.securenotes.ui.components

import android.text.format.DateUtils

fun relativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String =
    if (now - timestamp < DateUtils.MINUTE_IN_MILLIS) {
        "Just now"
    } else {
        DateUtils.getRelativeTimeSpanString(timestamp, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }

/** Time left until a self-destructing note expires, rounded up ("24 h", not "23 h"). */
fun remainingTime(expiresAt: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = ceilDiv((expiresAt - now).coerceAtLeast(0), 60_000)
    return when {
        minutes < 1 -> "<1 min"
        minutes < 60 -> "$minutes min"
        minutes <= 48 * 60 -> "${ceilDiv(minutes, 60)} h"
        else -> "${ceilDiv(minutes, 24 * 60)} d"
    }
}

private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b

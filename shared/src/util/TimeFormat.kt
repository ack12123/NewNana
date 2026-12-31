package com.tutupai.newnana.util

private const val MILLIS_PER_SECOND = 1000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3600L
private const val TIME_PART_WIDTH = 2

internal fun formatTime(ms: Long): String {
    val total = (ms / MILLIS_PER_SECOND).coerceAtLeast(0L)
    val hours = total / SECONDS_PER_HOUR
    val minutes = (total % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = total % SECONDS_PER_MINUTE
    return if (hours > 0L) {
        "$hours:${minutes.toString().padStart(TIME_PART_WIDTH, '0')}:${seconds.toString().padStart(TIME_PART_WIDTH, '0')}"
    } else {
        "$minutes:${seconds.toString().padStart(TIME_PART_WIDTH, '0')}"
    }
}

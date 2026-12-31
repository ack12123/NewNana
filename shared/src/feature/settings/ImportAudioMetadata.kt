package com.tutupai.newnana.feature.settings

import com.tutupai.newnana.data.ImportedTrack
import com.tutupai.newnana.util.formatTime

private const val BYTES_PER_KILOBYTE = 1024L
private const val BYTES_PER_MEGABYTE = 1024L * 1024L
private const val BITS_PER_KILOBIT = 500L
private const val BITS_PER_KILOBYTE = 1000L
private const val DECIMAL_SCALE = 10L

internal fun importedAudioMetadataSummary(track: ImportedTrack): String {
    val fields = mutableListOf<String>()
    fields += track.format.name
    if (track.durationMs > 0L) fields += formatTime(track.durationMs)
    if (track.bitrateBps > 0) fields += "${(track.bitrateBps.toLong() + BITS_PER_KILOBIT) / BITS_PER_KILOBYTE} kbps"
    when {
        track.sizeBytes >= BYTES_PER_MEGABYTE -> fields += "${decimalOne(track.sizeBytes, BYTES_PER_MEGABYTE)} MB"
        track.sizeBytes >= BYTES_PER_KILOBYTE -> fields += "${decimalOne(track.sizeBytes, BYTES_PER_KILOBYTE)} KB"
        track.sizeBytes > 0L -> fields += "${track.sizeBytes} B"
    }
    return fields.joinToString(" · ")
}

private fun decimalOne(
    value: Long,
    unit: Long,
): String {
    val tenth = ((value % unit) * DECIMAL_SCALE + unit / 2L) / unit
    return "${value / unit + tenth / DECIMAL_SCALE}.${tenth % DECIMAL_SCALE}"
}

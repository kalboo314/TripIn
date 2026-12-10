package com.njxzu.tripin.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun String.capitalizedWords(): String =
    split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) } }

fun clock(minutes: Int): String = String.format(Locale.US, "%02d:%02d", (minutes / 60) % 24, minutes % 60)

fun Double.oneDecimal(): String = String.format(Locale.US, "%.1f", this)

/** Material date pickers use UTC-midnight millis. */
fun LocalDate.toPickerMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
fun Long.fromPickerMillis(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

fun formatDiaryDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))

fun sceneEmoji(tag: String): String = when (tag) {
    "beach" -> "🏖"
    "nature" -> "🌿"
    "cultural" -> "🏛"
    else -> "🧭"
}

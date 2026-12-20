package com.alekseevich47.notes.ui.notes

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val stampZone: ZoneId = ZoneId.systemDefault()

// Shared by every row. A formatter built inside the function would allocate on each card.
private val stampFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("ru"))

private val noteClockFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

private val noteDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

internal fun formatStamp(epoch: Long, zone: ZoneId = stampZone): String {
    return stampFormatter.format(Instant.ofEpochMilli(epoch).atZone(zone))
}

/** Today/yesterday keep a clock; older days keep the calendar date. */
internal fun formatNoteStamp(
    epoch: Long,
    zone: ZoneId = stampZone,
    nowMillis: Long = System.currentTimeMillis(),
): String {
    val moment = Instant.ofEpochMilli(epoch).atZone(zone)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val day = moment.toLocalDate()
    val clock = noteClockFormatter.format(moment)
    return when (day) {
        today -> "сегодня $clock"
        today.minusDays(1) -> "вчера $clock"
        else -> noteDateTimeFormatter.format(moment)
    }
}

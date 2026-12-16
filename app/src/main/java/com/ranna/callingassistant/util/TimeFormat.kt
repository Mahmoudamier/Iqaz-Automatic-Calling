package com.ranna.callingassistant.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormat {
    fun formatTimeOfDay(
        epochMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatter = DateTimeFormatter.ofPattern("h:mm a", locale)
        return Instant.ofEpochMilli(epochMillis).atZone(zone).format(formatter)
    }

    fun dateOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    fun dayLabel(
        date: LocalDate,
        today: LocalDate = LocalDate.now(),
        todayLabel: String = "Today",
        yesterdayLabel: String = "Yesterday",
        locale: Locale = Locale.getDefault(),
    ): String = when (date) {
        today -> todayLabel
        today.minusDays(1) -> yesterdayLabel
        else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", locale))
    }

    /** Formats a talk time as m:ss or h:mm:ss. */
    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}

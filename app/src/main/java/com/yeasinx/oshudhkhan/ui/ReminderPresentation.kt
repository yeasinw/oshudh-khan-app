package com.yeasinx.oshudhkhan.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun reminderClock() = flow {
    while (true) {
        val now = ZonedDateTime.now()
        emit(now)
        delay(60_000L - now.toInstant().toEpochMilli() % 60_000L)
    }
}

@Composable
internal fun reminderTimeFormat(): DateTimeFormatter {
    val twentyFourHour = DateFormat.is24HourFormat(LocalContext.current)
    val locale = Locale.getDefault()
    return remember(twentyFourHour, locale) {
        DateTimeFormatter.ofPattern(if (twentyFourHour) "HH:mm" else "h:mm a", locale)
    }
}

internal fun reminderDayLabel(date: LocalDate, today: LocalDate): String {
    val pattern = if (date.year == today.year) "EEE, MMM d" else "EEE, MMM d, uuuu"
    val shortDate = date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow · $shortDate"
        else -> shortDate
    }
}

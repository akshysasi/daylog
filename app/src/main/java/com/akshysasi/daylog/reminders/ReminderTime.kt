package com.akshysasi.daylog.reminders

import java.time.Duration
import java.time.LocalDateTime

/**
 * Milliseconds from [now] until the next local occurrence of [hour]:[minute]
 * (tomorrow when today's time has already passed). Pure java.time logic.
 */
fun nextReminderDelayMillis(hour: Int, minute: Int, now: LocalDateTime): Long {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    var next = now.withHour(safeHour).withMinute(safeMinute).withSecond(0).withNano(0)
    if (!next.isAfter(now)) next = next.plusDays(1)
    return Duration.between(now, next).toMillis().coerceAtLeast(1)
}

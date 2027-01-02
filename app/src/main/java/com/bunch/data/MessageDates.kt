package com.bunch.data

import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val ISO_FALLBACK_FMT = ThreadLocal.withInitial {
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
}
private val TIME_24_FMT = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.US) }
private val DAY_NAME_FMT = ThreadLocal.withInitial { SimpleDateFormat("EEE", Locale.US) }
private val DATE_HEADER_FMT = ThreadLocal.withInitial { SimpleDateFormat("d MMM yyyy", Locale.US) }

/** Parses server ISO-8601 timestamps without depending on transport/DTO types. */
internal fun parseIsoTimestamp(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
        ?: runCatching { ISO_FALLBACK_FMT.get()?.parse(raw)?.time }.getOrNull()
}

internal fun formatTime24(ms: Long): String =
    TIME_24_FMT.get()!!.format(Date(ms))

internal fun formatDateHeader(ms: Long, nowMs: Long = System.currentTimeMillis()): String {
    val dayStart = Calendar.getInstance().apply {
        timeInMillis = nowMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diffDays = ((dayStart.timeInMillis - Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis) / (24 * 60 * 60 * 1000L)).toInt()
    return when (diffDays) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> {
            if (diffDays in 2..6) {
                DAY_NAME_FMT.get()!!.format(Date(ms))
            } else {
                DATE_HEADER_FMT.get()!!.format(Date(ms))
            }
        }
    }
}

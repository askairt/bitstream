package com.bitstream.app.ui.components

import com.bitstream.app.ui.i18n.BitStringsExtra

/** "12m ago" / "3h ago" / "5d ago", shared by the Library and the home row. */
internal fun timeAgo(extra: BitStringsExtra, ms: Long): String {
    val minutes = ((System.currentTimeMillis() - ms).coerceAtLeast(0L)) / 60_000
    return when {
        minutes < 1 -> extra.timeAgoNow
        minutes < 60 -> extra.timeAgoMinutes(minutes.toInt())
        minutes < 60 * 24 -> extra.timeAgoHours((minutes / 60).toInt())
        else -> extra.timeAgoDays((minutes / (60 * 24)).toInt())
    }
}

/** "45m left" / "2h left", or null when the position is unknown. */
internal fun remainingLabel(extra: BitStringsExtra, ms: Long): String? {
    if (ms <= 0L) return null
    val minutes = (ms + 59_999L) / 60_000L
    return if (minutes < 60) extra.timeMinutesLeft(minutes.toInt())
    else extra.timeHoursLeft((minutes / 60L).toInt())
}
package com.mobileshop.manager.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Fmt {
    /** "Rs 1,250,000" - whole rupees with thousands separators. */
    fun money(value: Long): String {
        val sign = if (value < 0) "-" else ""
        val abs = if (value == Long.MIN_VALUE) Long.MAX_VALUE else Math.abs(value)
        return sign + "Rs " + String.format(Locale.US, "%,d", abs)
    }

    fun date(millis: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(millis))

    fun dateTime(millis: Long): String = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(millis))

    fun percent(part: Long, whole: Long): String =
        if (whole <= 0L) "-" else String.format(Locale.US, "%.1f%%", part * 100.0 / whole)
}

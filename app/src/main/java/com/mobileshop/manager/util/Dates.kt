package com.mobileshop.manager.util

import java.util.Calendar
import java.util.TimeZone

object Dates {
    /**
     * Converts the UTC-midnight value returned by the Material date picker into a timestamp in
     * the shop's time zone: "now" if the chosen day is today, otherwise noon of that day.
     */
    fun fromPickerUtcMillis(
        utcMillis: Long,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault()
    ): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
        val y = utc.get(Calendar.YEAR)
        val m = utc.get(Calendar.MONTH)
        val d = utc.get(Calendar.DAY_OF_MONTH)
        val today = Calendar.getInstance(tz).apply { timeInMillis = now }
        if (today.get(Calendar.YEAR) == y && today.get(Calendar.MONTH) == m && today.get(Calendar.DAY_OF_MONTH) == d) {
            return now
        }
        return Calendar.getInstance(tz).apply {
            clear()
            set(y, m, d, 12, 0, 0)
        }.timeInMillis
    }

    /** Inverse of the above: the UTC-midnight value the date picker expects for a local timestamp. */
    fun toPickerUtcMillis(millis: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(tz).apply { timeInMillis = millis }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }
}

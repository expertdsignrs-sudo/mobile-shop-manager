package com.mobileshop.manager.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Plain rules for the automatic daily backup: file names, how many to keep, when it counts as overdue. No Android code, so it is unit tested. */
object AutoBackupCore {
    const val PREFIX = "mobile-shop-auto-"
    const val DEFAULT_KEEP = 7
    val KEEP_CHOICES = listOf(3, 7, 14, 30)
    const val OVERDUE_DAYS = 3

    fun fileName(nowMillis: Long, protected: Boolean): String =
        PREFIX + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(nowMillis)) + (if (protected) "-protected" else "") + ".json"

    fun isAutoBackupName(name: String): Boolean = name.startsWith(PREFIX) && name.endsWith(".json")

    /** The oldest automatic backups beyond [keep]. Files that are not ours are never listed, so nothing else in the folder is touched. */
    fun namesToDelete(names: List<String>, keep: Int): List<String> =
        names.filter { isAutoBackupName(it) }.sortedDescending().drop(keep.coerceAtLeast(1))

    fun normalizeKeep(keep: Int): Int = if (keep in KEEP_CHOICES) keep else DEFAULT_KEEP

    /** True when the last good backup is older than a day, so the app should catch up when it opens. */
    fun isDue(lastSuccessAt: Long, nowMillis: Long): Boolean = nowMillis - lastSuccessAt >= DAY_MS || lastSuccessAt > nowMillis

    /** True when no good backup has been made for several days (or ever): the Settings screen then shows a warning. */
    fun isOverdue(lastSuccessAt: Long, nowMillis: Long): Boolean =
        lastSuccessAt <= 0L || nowMillis - lastSuccessAt >= OVERDUE_DAYS * DAY_MS

    private const val DAY_MS = 24L * 60 * 60 * 1000
}

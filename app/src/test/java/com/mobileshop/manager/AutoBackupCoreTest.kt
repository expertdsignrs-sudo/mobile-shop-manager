package com.mobileshop.manager

import com.mobileshop.manager.data.AutoBackupCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBackupCoreTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun fileNamesAreRecognisedAndSortByTime() {
        val a = AutoBackupCore.fileName(1_700_000_000_000L, false)
        val b = AutoBackupCore.fileName(1_700_000_000_000L + 2 * day, true)
        assertTrue(AutoBackupCore.isAutoBackupName(a))
        assertTrue(AutoBackupCore.isAutoBackupName(b))
        assertTrue(b.endsWith("-protected.json"))
        assertTrue(a < b)
    }

    @Test fun onlyOurOldestFilesAreDeleted() {
        val names = (1..10).map { "mobile-shop-auto-202612%02d-1000.json".format(it) } +
            listOf("holiday.jpg", "mobile-shop-backup-20261201-1000.json", "notes.json")
        val gone = AutoBackupCore.namesToDelete(names, 7)
        assertEquals(listOf("mobile-shop-auto-20261203-1000.json", "mobile-shop-auto-20261202-1000.json", "mobile-shop-auto-20261201-1000.json"), gone)
        assertFalse(gone.any { !AutoBackupCore.isAutoBackupName(it) })
    }

    @Test fun nothingIsDeletedWhenFewerThanKeep() {
        assertEquals(emptyList<String>(), AutoBackupCore.namesToDelete(listOf("mobile-shop-auto-20261201-1000.json"), 7))
        assertEquals(emptyList<String>(), AutoBackupCore.namesToDelete(emptyList(), 7))
    }

    @Test fun keepIsNeverBelowOne() {
        val names = listOf("mobile-shop-auto-20261201-1000.json", "mobile-shop-auto-20261202-1000.json")
        assertEquals(listOf("mobile-shop-auto-20261201-1000.json"), AutoBackupCore.namesToDelete(names, 0))
    }

    @Test fun keepChoicesAreNormalised() {
        assertEquals(7, AutoBackupCore.normalizeKeep(5))
        assertEquals(30, AutoBackupCore.normalizeKeep(30))
    }

    @Test fun dueAndOverdueRules() {
        val now = 1_700_000_000_000L
        assertTrue(AutoBackupCore.isDue(0L, now))
        assertFalse(AutoBackupCore.isDue(now - day / 2, now))
        assertTrue(AutoBackupCore.isDue(now - day, now))
        assertTrue(AutoBackupCore.isDue(now + day, now))
        assertTrue(AutoBackupCore.isOverdue(0L, now))
        assertFalse(AutoBackupCore.isOverdue(now - 2 * day, now))
        assertTrue(AutoBackupCore.isOverdue(now - 3 * day, now))
    }
}

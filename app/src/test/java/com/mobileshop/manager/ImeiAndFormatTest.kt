package com.mobileshop.manager

import com.mobileshop.manager.domain.Costing
import com.mobileshop.manager.domain.Imei
import com.mobileshop.manager.util.Dates
import com.mobileshop.manager.util.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ImeiAndFormatTest {
    @Test fun knownValidImeiPassesChecksum() {
        assertTrue(Imei.passesChecksum("490154203237518"))
        assertNull(Imei.checksumWarning("490154203237518"))
    }

    @Test fun mistypedImeiFailsChecksumButIsOnlyAWarning() {
        assertFalse(Imei.passesChecksum("490154203237519"))
        assertNotNull(Imei.checksumWarning("490154203237519"))
        assertNull(Imei.checksumWarning("4901542032")) // incomplete numbers give no warning yet
    }

    @Test fun normalizeStripsSpacesAndDashes() {
        assertEquals("490154203237518", Imei.normalize("49-015420 3237518"))
    }

    @Test fun moneyFormatting() {
        assertEquals("Rs 1,250,000", Fmt.money(1_250_000))
        assertEquals("Rs 0", Fmt.money(0))
        assertEquals("-Rs 5,000", Fmt.money(-5000))
        assertEquals("-", Fmt.percent(5, 0))
        assertEquals("25.0%", Fmt.percent(25, 100))
    }

    @Test fun weightedAverageCost() {
        assertEquals(21_000L, Costing.weightedAverage(100, 20_000, 20, 26_000))
        assertEquals(22_000L, Costing.weightedAverage(5, 20_000, 5, 24_000))
        assertEquals(24_000L, Costing.weightedAverage(0, 20_000, 5, 24_000))
        assertEquals(20_167L, Costing.weightedAverage(5, 20_000, 1, 21_000)) // 121000/6 = 20166.67
    }

    @Test fun datePickerRoundTrip() {
        val tz = TimeZone.getTimeZone("Asia/Karachi")
        val now = Calendar.getInstance(tz).apply { clear(); set(2026, Calendar.DECEMBER, 4, 15, 30, 0) }.timeInMillis
        val pickedUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(2026, Calendar.DECEMBER, 1) }.timeInMillis
        val local = Dates.fromPickerUtcMillis(pickedUtc, now, tz)
        val c = Calendar.getInstance(tz).apply { timeInMillis = local }
        assertEquals(1, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, c.get(Calendar.HOUR_OF_DAY))
        assertEquals(now, Dates.fromPickerUtcMillis(Dates.toPickerUtcMillis(now, tz), now, tz)) // today keeps current time
        assertEquals(pickedUtc, Dates.toPickerUtcMillis(local, tz))
    }
}

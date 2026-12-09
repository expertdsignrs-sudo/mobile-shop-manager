package com.mobileshop.manager

import com.mobileshop.manager.domain.ImeiScan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImeiScanTest {
    private val good = "490154203237518" // passes the Luhn check digit

    @Test fun plainImei() = assertEquals(good, ImeiScan.extract(good))
    @Test fun prefixedAndSpaced() {
        assertEquals(good, ImeiScan.extract("IMEI: 490154 203237 518"))
        assertEquals(good, ImeiScan.extract("IMEI1:49-0154-2032-37518"))
    }
    @Test fun newlineAndTrailingText() = assertEquals(good, ImeiScan.extract("$good\nS/N R58M1234"))
    @Test fun picksTheValidOneOfTwo() = assertEquals(good, ImeiScan.extract("356938035643800 $good"))
    @Test fun longerNumberIsNotGuessed() { assertNull(ImeiScan.extract("0$good")); assertNull(ImeiScan.extract("${good}1")) }
    @Test fun wrongCheckDigitIsStillReturnedSoTheFormCanWarn() = assertEquals("490154203237519", ImeiScan.extract("490154203237519"))
    @Test fun notAnImei() {
        assertNull(ImeiScan.extract(null)); assertNull(ImeiScan.extract("")); assertNull(ImeiScan.extract("   "))
        assertNull(ImeiScan.extract("1234567")); assertNull(ImeiScan.extract("https://example.com/abc")); assertNull(ImeiScan.extract("12345678901234"))
    }
}

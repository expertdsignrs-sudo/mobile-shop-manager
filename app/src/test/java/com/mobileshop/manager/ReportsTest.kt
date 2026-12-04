package com.mobileshop.manager

import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.KindFilter
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.PeriodMath
import com.mobileshop.manager.domain.ReportPeriod
import com.mobileshop.manager.domain.paymentStatus
import com.mobileshop.manager.domain.profit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReportsTest {
    private val tz = TimeZone.getTimeZone("Asia/Karachi")
    private fun at(y: Int, m: Int, d: Int, h: Int = 10): Long =
        Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis

    private fun sale(id: Long, price: Long, cost: Long, paid: Long, whenMs: Long, qty: Int = 1, voided: Boolean = false, name: String = "Ali") =
        Sale(
            id = id, productId = 1, itemLabel = "Samsung A15", imei1 = "490154203237518", imei2 = null,
            customerName = name, customerPhone = "03001234567", quantity = qty, unitCost = cost, unitPrice = price,
            amountPaid = paid, soldAt = whenMs, note = "", voided = voided, createdAt = whenMs
        )

    private fun purchase(id: Long, cost: Long, qty: Int, whenMs: Long) =
        Purchase(
            id = id, productId = 1, itemLabel = "Samsung A15", imei1 = null, imei2 = null, supplierName = "Hafiz Traders",
            supplierPhone = "", quantity = qty, unitCost = cost, purchasedAt = whenMs, note = "", createdAt = whenMs
        )

    private val sales = listOf(
        sale(1, 40_000, 30_000, 40_000, at(2026, 12, 3)),
        sale(2, 25_000, 20_000, 10_000, at(2026, 12, 3, 12), name = "Bilal"),
        sale(3, 50_000, 45_000, 50_000, at(2026, 12, 3, 14), voided = true),   // cancelled: ignored everywhere
        sale(4, 10_000, 8_000, 0, at(2026, 11, 20), qty = 2)
    )
    private val purchases = listOf(purchase(1, 30_000, 2, at(2026, 12, 1)), purchase(2, 5_000, 10, at(2026, 11, 2)))

    @Test fun saleDerivedValues() {
        assertEquals(10_000L, sales[0].profit)
        assertEquals(PaymentStatus.PAID, sales[0].paymentStatus)
        assertEquals(PaymentStatus.PARTIAL, sales[1].paymentStatus)
        assertEquals(PaymentStatus.PENDING, sales[3].paymentStatus)
    }

    @Test fun summaryIgnoresCancelledSalesAndSplitsProfitAndCash() {
        val s = Calc.summarize(sales, purchases)
        assertEquals(3, s.salesCount)
        assertEquals(85_000L, s.salesTotal)          // 40k + 25k + 20k
        assertEquals(66_000L, s.costOfGoods)         // 30k + 20k + 16k
        assertEquals(19_000L, s.grossProfit)
        assertEquals(110_000L, s.purchasesTotal)     // 60k + 50k
        assertEquals(50_000L, s.collected)           // 40k + 10k + 0
        assertEquals(35_000L, s.outstanding)         // 0 + 15k + 20k
        assertEquals(s.salesTotal, s.collected + s.outstanding)
    }

    @Test fun dashboardNumbersAndRecentList() {
        val products = listOf(
            Product(1, "Samsung", "A15", 8, 128, "Black", "490154203237518", null, 30_000, 36_000, 1, 0, 0),
            Product(2, "Itel", "A60", 4, 64, "Blue", null, null, 12_000, 14_000, 5, 0, 0)
        )
        val d = Calc.dashboard(products, sales, purchases, recentCount = 3)
        assertEquals(30_000L + 60_000L, d.inventoryValue)
        assertEquals(6, d.unitsInStock)
        assertEquals(19_000L, d.totalProfit)
        assertEquals(3, d.recent.size)
        assertTrue(d.recent.zipWithNext().all { (a, b) -> a.timestamp >= b.timestamp })
    }

    @Test fun searchAndFilters() {
        val rows = Calc.rows(sales, purchases)
        assertEquals(1, Calc.filterRows(rows, "bilal", KindFilter.ALL, null).size)
        assertEquals(4, Calc.filterRows(rows, "490154203237518", KindFilter.ALL, null).size) // all four sales carry this IMEI
        assertEquals(2, Calc.filterRows(rows, "hafiz", KindFilter.ALL, null).size)
        assertEquals(4, Calc.filterRows(rows, "", KindFilter.SALES, null).size)
        assertEquals(2, Calc.filterRows(rows, "", KindFilter.PURCHASES, null).size)
        assertEquals(1, Calc.filterRows(rows, "", KindFilter.ALL, PaymentStatus.PARTIAL).size)
        assertFalse(Calc.filterRows(rows, "", KindFilter.ALL, PaymentStatus.PAID).any { it.voided })
        assertEquals(0, Calc.filterRows(rows, "zzz", KindFilter.ALL, null).size)
    }

    @Test fun dayWeekMonthRanges() {
        val thu = at(2026, 12, 3, 15) // Thursday 3 Dec 2026
        val day = PeriodMath.rangeFor(ReportPeriod.DAY, thu, tz)
        assertEquals(at(2026, 12, 3, 0), day.startInclusive)
        assertEquals(at(2026, 12, 4, 0), day.endExclusive)
        val week = PeriodMath.rangeFor(ReportPeriod.WEEK, thu, tz)
        assertEquals(at(2026, 11, 30, 0), week.startInclusive) // Monday
        assertEquals(at(2026, 12, 7, 0), week.endExclusive)
        val sunday = PeriodMath.rangeFor(ReportPeriod.WEEK, at(2026, 12, 6, 23), tz)
        assertEquals(at(2026, 11, 30, 0), sunday.startInclusive)
        val month = PeriodMath.rangeFor(ReportPeriod.MONTH, thu, tz)
        assertEquals(at(2026, 12, 1, 0), month.startInclusive)
        assertEquals(at(2027, 1, 1, 0), month.endExclusive)
        assertTrue(at(2026, 12, 3, 0) in day && at(2026, 12, 4, 0) !in day)
        assertTrue(0L in PeriodMath.rangeFor(ReportPeriod.ALL, thu, tz))
    }

    @Test fun shiftingAndLabels() {
        val dec = at(2026, 12, 31, 9)
        assertEquals(at(2026, 11, 30, 9), PeriodMath.shift(ReportPeriod.MONTH, dec, -1, tz)) // clamps to month end
        assertEquals(at(2027, 1, 7, 9), PeriodMath.shift(ReportPeriod.WEEK, dec, 1, tz))
        assertEquals(at(2026, 12, 30, 9), PeriodMath.shift(ReportPeriod.DAY, dec, -1, tz))
        assertEquals("December 2026", PeriodMath.label(ReportPeriod.MONTH, dec, tz))
        assertEquals("30 Nov - 06 Dec 2026", PeriodMath.label(ReportPeriod.WEEK, at(2026, 12, 3), tz))
        assertEquals("Thu, 03 Dec 2026", PeriodMath.label(ReportPeriod.DAY, at(2026, 12, 3), tz))
        assertEquals("All time", PeriodMath.label(ReportPeriod.ALL, dec, tz))
    }
}

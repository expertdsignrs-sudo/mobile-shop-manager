package com.mobileshop.manager

import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.domain.DayClose
import com.mobileshop.manager.domain.PayKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayCloseTest {
    private val tz = TimeZone.getTimeZone("Asia/Karachi")
    private fun at(d: Int, h: Int, min: Int = 0): Long =
        Calendar.getInstance(tz).apply { clear(); set(2026, 11, d, h, min, 0) }.timeInMillis

    private val cash = Account(id = 1, name = "Cash", type = "CASH", openingBalance = 0, createdAt = 0)
    private val bank = Account(id = 2, name = "Bank", type = "BANK", openingBalance = 0, createdAt = 0)

    private fun sale(id: Long, price: Long, cost: Long, qty: Int, whenMs: Long, voided: Boolean = false, returned: Int = 0) = Sale(
        id = id, productId = 1, itemLabel = "A15", imei1 = null, imei2 = null, customerName = "Ali", customerPhone = "",
        quantity = qty, unitCost = cost, unitPrice = price, amountPaid = 0, soldAt = whenMs, note = "", voided = voided,
        createdAt = whenMs, returnedQty = returned
    )

    private fun pay(id: Long, kind: String, amount: Long, acc: Long, whenMs: Long) =
        Payment(id = id, kind = kind, amount = amount, accountId = acc, paidAt = whenMs, createdAt = whenMs)

    private fun expense(id: Long, amount: Long, acc: Long, whenMs: Long, voided: Boolean = false) =
        Expense(id = id, category = "Rent", amount = amount, accountId = acc, note = "", spentAt = whenMs, createdAt = whenMs, voided = voided)

    private fun purchase(id: Long, cost: Long, qty: Int, whenMs: Long) = Purchase(
        id = id, productId = 1, itemLabel = "A15", imei1 = null, imei2 = null, supplierName = "S", supplierPhone = "",
        quantity = qty, unitCost = cost, purchasedAt = whenMs, note = "", createdAt = whenMs
    )

    private val start = at(10, 0)
    private val end = at(11, 0)

    @Test fun onlyTheChosenDayCounts() {
        val s = DayClose.summarize(
            start, end, listOf(cash),
            sales = listOf(sale(1, 40_000, 30_000, 1, at(10, 9)), sale(2, 10_000, 8_000, 1, at(9, 23, 59)), sale(3, 10_000, 8_000, 1, at(11, 0))),
            purchases = emptyList(), payments = emptyList(), expenses = emptyList()
        )
        assertEquals(1, s.salesCount)             // midnight start is in, next midnight is out
        assertEquals(40_000L, s.salesValue)
        assertEquals(10_000L, s.salesProfit)
    }

    @Test fun cancelledAndReturnedAreHandled() {
        val s = DayClose.summarize(
            start, end, listOf(cash),
            sales = listOf(sale(1, 40_000, 30_000, 2, at(10, 9), returned = 1), sale(2, 99_000, 1, 1, at(10, 10), voided = true)),
            purchases = emptyList(), payments = emptyList(), expenses = emptyList()
        )
        assertEquals(1, s.salesCount)
        assertEquals(1, s.unitsSold)
        assertEquals(40_000L, s.salesValue)       // one of two units came back
        assertEquals(10_000L, s.salesProfit)
    }

    @Test fun moneyMovesPerAccountAndReversalsTakeThemselvesOut() {
        val s = DayClose.summarize(
            start, end, listOf(cash, bank), emptyList(),
            purchases = listOf(purchase(1, 30_000, 2, at(10, 12))),
            payments = listOf(
                pay(1, PayKind.RECEIPT, 40_000, 1, at(10, 9)),
                pay(2, PayKind.RECEIPT, 15_000, 2, at(10, 10)),
                pay(3, PayKind.PAYOUT, 20_000, 1, at(10, 11)),
                pay(4, PayKind.REFUND, 5_000, 1, at(10, 12)),
                pay(5, PayKind.RECEIPT, -15_000, 2, at(10, 13)),   // the bank receipt was reversed
                pay(6, PayKind.RECEIPT, 7_000, 1, at(9, 12))       // another day
            ),
            expenses = listOf(expense(1, 3_000, 1, at(10, 14)), expense(2, 9_999, 1, at(10, 15), voided = true))
        )
        val c = s.moves.first { it.account.id == 1L }
        val b = s.moves.first { it.account.id == 2L }
        assertEquals(40_000L, c.moneyIn)
        assertEquals(28_000L, c.moneyOut)         // 20k payout + 5k refund + 3k expense
        assertEquals(12_000L, c.net)
        assertEquals(0L, b.net)                   // received then reversed
        assertEquals(3_000L, s.expensesTotal)
        assertEquals(60_000L, s.purchasesValue)
        assertEquals(1, s.purchasesCount)
        assertEquals(12_000L, s.netCash)
    }

    @Test fun dayBoundsAreMidnightToMidnight() {
        val (s, e) = DayClose.dayBounds(at(10, 15, 30), tz)
        assertEquals(at(10, 0), s)
        assertEquals(at(11, 0), e)
    }

    @Test fun differenceShowsShortAndExtra() {
        assertEquals(-500L, DayClose.difference(49_500, 50_000))
        assertEquals(200L, DayClose.difference(50_200, 50_000))
        assertEquals(0L, DayClose.difference(50_000, 50_000))
    }
}

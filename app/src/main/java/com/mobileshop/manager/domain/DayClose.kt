package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import java.util.Calendar

/**
 * The end-of-day summary: what was sold, bought, received, paid out and spent between two moments, and how
 * the money in each account moved. It only reads existing records, so it can never disagree with the ledgers.
 */
object DayClose {
    data class AccountMove(val account: Account, val moneyIn: Long, val moneyOut: Long) {
        val net: Long get() = moneyIn - moneyOut
    }

    data class Summary(
        val salesCount: Int,
        val unitsSold: Int,
        val salesValue: Long,
        val salesProfit: Long,
        val purchasesCount: Int,
        val purchasesValue: Long,
        val expensesTotal: Long,
        val moves: List<AccountMove>
    ) {
        val moneyIn: Long get() = moves.sumOf { it.moneyIn }
        val moneyOut: Long get() = moves.sumOf { it.moneyOut }
        val netCash: Long get() = moneyIn - moneyOut
    }

    /** [start] is included, [end] is not (so a day is midnight to the next midnight). Cancelled records are ignored. */
    fun summarize(
        start: Long, end: Long, accounts: List<Account>,
        sales: List<Sale>, purchases: List<Purchase>, payments: List<Payment>, expenses: List<Expense>
    ): Summary {
        val daySales = sales.filter { !it.voided && it.soldAt in start until end }
        val dayPurchases = purchases.filter { !it.voided && it.purchasedAt in start until end }
        val dayExpenses = expenses.filter { !it.voided && it.spentAt in start until end }
        val dayPayments = payments.filter { it.paidAt in start until end }
        val moves = accounts.map { a ->
            val mine = dayPayments.filter { it.accountId == a.id }
            // Signed amounts: a reversal is negative, so it takes itself back out of the side it was on.
            val inn = mine.filter { it.kind == PayKind.RECEIPT }.sumOf { it.amount }
            val out = mine.filter { it.kind != PayKind.RECEIPT }.sumOf { it.amount } +
                dayExpenses.filter { it.accountId == a.id }.sumOf { it.amount }
            AccountMove(a, inn, out)
        }
        return Summary(
            salesCount = daySales.size,
            unitsSold = daySales.sumOf { it.quantity - it.returnedQty },
            salesValue = daySales.sumOf { Ledger.saleTotal(it) },
            salesProfit = daySales.sumOf { (it.unitPrice - it.unitCost) * (it.quantity - it.returnedQty) },
            purchasesCount = dayPurchases.size,
            purchasesValue = dayPurchases.sumOf { Ledger.purchaseTotal(it) },
            expensesTotal = dayExpenses.sumOf { it.amount },
            moves = moves
        )
    }

    /** Start of the local day containing [at], and the start of the next one. */
    fun dayBounds(at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Pair<Long, Long> {
        val c = Calendar.getInstance(zone)
        c.timeInMillis = at
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        val s = c.timeInMillis
        c.add(Calendar.DAY_OF_MONTH, 1)
        return s to c.timeInMillis
    }

    /** What counted cash is worth against what the books say; positive = more money than expected. */
    fun difference(counted: Long, expected: Long): Long = counted - expected
}

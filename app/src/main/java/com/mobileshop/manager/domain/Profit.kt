package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Sale
import java.util.TimeZone

object ExpenseCategories {
    val defaults = listOf("Rent", "Salary", "Electricity", "Transport", "Food & tea", "Repair", "Other")
}

data class PartnerLine(
    val name: String,
    /** The partner's cut of the sales profit, from the percentage agreed on each deal. */
    val grossShare: Long,
    /** The partner's part of the month's expenses, in proportion to their share of the profit. */
    val expenseShare: Long,
    val netShare: Long,
    val paid: Long
) {
    val remaining: Long get() = netShare - paid
}

data class MonthReport(
    val range: DateRange,
    val salesTotal: Long,
    val grossProfit: Long,
    val expenseTotal: Long,
    val expensesByCategory: List<Pair<String, Long>>,
    /** Gross profit minus expenses: the number everything is shared out of. */
    val netProfit: Long,
    val partners: List<PartnerLine>,
    /** What stays with the shop owner after the partners' net shares. */
    val shopShare: Long
)

/**
 * Net profit and partner distribution for one month.
 *
 * - Sales count in the month they were made; returned units are already taken out of those sales.
 * - Net profit = gross profit of the month's sales - the month's expenses.
 * - A partner's gross share comes from the percentage on each deal. Expenses are spread over the
 *   partners in proportion to their gross share (only when the month made a profit), so
 *   partners' net shares + the shop's share always add up to exactly the net profit.
 */
object ProfitMath {
    fun monthRange(anchor: Long, tz: TimeZone = TimeZone.getDefault()): DateRange = PeriodMath.rangeFor(ReportPeriod.MONTH, anchor, tz)

    fun month(
        range: DateRange,
        sales: List<Sale>,
        expenses: List<Expense>,
        distributions: List<Distribution>
    ): MonthReport {
        val s = sales.filter { !it.voided && it.soldAt in range }
        val e = expenses.filter { !it.voided && it.spentAt in range }
        val gross = s.sumOf { it.profit }
        val expenseTotal = e.sumOf { it.amount }
        val net = gross - expenseTotal
        val grossByPartner = s.filter { it.partnerName != null && it.partnerSharePct > 0 }
            .groupBy { it.partnerName!! }
            .mapValues { (_, list) -> list.sumOf { it.partnerShare } }
        val lines = grossByPartner.map { (name, g) ->
            val exp = if (gross > 0 && g > 0) expenseTotal * g / gross else 0L
            val paid = distributions.filter { !it.voided && it.monthStart == range.startInclusive && it.partnerName == name }.sumOf { it.amount }
            PartnerLine(name, g, exp, g - exp, paid)
        }.sortedByDescending { it.netShare }
        return MonthReport(
            range = range,
            salesTotal = s.sumOf { it.total },
            grossProfit = gross,
            expenseTotal = expenseTotal,
            expensesByCategory = e.groupBy { it.category }.map { (c, l) -> c to l.sumOf { it.amount } }.sortedByDescending { it.second },
            netProfit = net,
            partners = lines,
            shopShare = net - lines.sumOf { it.netShare }
        )
    }
}

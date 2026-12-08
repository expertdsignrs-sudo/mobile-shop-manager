package com.mobileshop.manager.domain

import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.Investor
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleReturn

object CapitalKind {
    const val INVEST = "INVEST"
    const val WITHDRAW = "WITHDRAW"
}

/** One partner's position in one month. */
data class InvestorMonthLine(
    val investor: Investor,
    /** Capital that counts for this month (frozen, see [InvestmentMath]). */
    val capital: Long,
    /** Share of total capital in percent, one decimal place worth (e.g. 40.0). */
    val percent: Double,
    val profit: Long,
    val paid: Long
) {
    val remaining: Long get() = profit - paid
}

data class InvestorMonth(
    val range: DateRange,
    /** The amount shared out: the month's net profit after expenses (and after any per-deal partner shares). */
    val pool: Long,
    val totalCapital: Long,
    val lines: List<InvestorMonthLine>
)

/** A partner's running totals over all finished months. */
data class InvestorTotals(
    val investor: Investor,
    val currentCapital: Long,
    val initialInvestment: Long,
    val totalInvested: Long,
    val totalWithdrawn: Long,
    val accumulatedProfit: Long,
    val profitPaid: Long
) {
    val profitPayable: Long get() = accumulatedProfit - profitPaid
}

/**
 * Capital and profit sharing between partners.
 *
 * Policy (also shown in the app):
 *  - A month's profit is shared by each partner's capital at the START of that month. Money put in or
 *    taken out during the month only counts from the next month, so a finished month never changes.
 *  - If nothing was invested at the start of the first month, the capital at the end of that month is used.
 *  - Unsold stock is never profit: the pool is the month's net profit (sold units only, returns and expenses included).
 *  - Profit paid out is tracked separately from capital withdrawals.
 *  - Shares are rounded down to whole rupees and the few leftover rupees go to the partner with the most capital,
 *    so the shares always add up to exactly the pool.
 */
object InvestmentMath {
    fun active(entries: List<CapitalEntry>) = entries.filter { !it.voided }

    fun signed(e: CapitalEntry): Long = if (e.kind == CapitalKind.INVEST) e.amount else -e.amount

    /** Capital of one partner counting only entries made before [t]. */
    fun capitalBefore(investorId: Long, t: Long, entries: List<CapitalEntry>): Long =
        active(entries).filter { it.investorId == investorId && it.effectiveAt < t }.sumOf { signed(it) }

    fun currentCapital(investorId: Long, entries: List<CapitalEntry>): Long =
        active(entries).filter { it.investorId == investorId }.sumOf { signed(it) }

    fun totalCapital(entries: List<CapitalEntry>): Long = active(entries).sumOf { signed(it) }

    fun month(
        range: DateRange,
        pool: Long,
        investors: List<Investor>,
        entries: List<CapitalEntry>,
        payouts: List<InvestorPayout>
    ): InvestorMonth {
        var capitals = investors.associateWith { capitalBefore(it.id, range.startInclusive, entries).coerceAtLeast(0L) }
        if (capitals.values.sum() <= 0L) {
            capitals = investors.associateWith { capitalBefore(it.id, range.endExclusive, entries).coerceAtLeast(0L) }
        }
        val total = capitals.values.sum()
        val shares = split(pool, investors.map { it.id to (capitals[it] ?: 0L) })
        val lines = investors.map { inv ->
            val cap = capitals[inv] ?: 0L
            InvestorMonthLine(
                investor = inv,
                capital = cap,
                percent = if (total > 0) cap * 1000 / total / 10.0 else 0.0,
                profit = shares[inv.id] ?: 0L,
                paid = payouts.filter { !it.voided && it.investorId == inv.id && it.monthStart == range.startInclusive }.sumOf { it.amount }
            )
        }.sortedByDescending { it.capital }
        return InvestorMonth(range, pool, total, lines)
    }

    /** Shares [pool] in proportion to the weights; the result always adds up to exactly [pool]. */
    fun split(pool: Long, weights: List<Pair<Long, Long>>): Map<Long, Long> {
        val total = weights.sumOf { it.second }
        if (total <= 0L || weights.isEmpty()) return weights.associate { it.first to 0L }
        val base = weights.associate { (id, w) -> id to Math.floorDiv(pool * w, total) }
        val leftover = pool - base.values.sum()
        val top = weights.maxByOrNull { it.second }!!.first
        return base.mapValues { (id, v) -> if (id == top) v + leftover else v }
    }

    /** Running totals for one partner over every finished month before [now]. */
    fun totals(
        investor: Investor,
        months: List<InvestorMonth>,
        entries: List<CapitalEntry>,
        payouts: List<InvestorPayout>
    ): InvestorTotals {
        val mine = active(entries).filter { it.investorId == investor.id }.sortedBy { it.effectiveAt }
        return InvestorTotals(
            investor = investor,
            currentCapital = mine.sumOf { signed(it) },
            initialInvestment = mine.firstOrNull { it.kind == CapitalKind.INVEST }?.amount ?: 0L,
            totalInvested = mine.filter { it.kind == CapitalKind.INVEST }.sumOf { it.amount },
            totalWithdrawn = mine.filter { it.kind == CapitalKind.WITHDRAW }.sumOf { it.amount },
            accumulatedProfit = months.sumOf { m -> m.lines.firstOrNull { it.investor.id == investor.id }?.profit ?: 0L },
            profitPaid = payouts.filter { !it.voided && it.investorId == investor.id }.sumOf { it.amount }
        )
    }

    /**
     * Every finished month (from the month of the first capital entry up to the month before [now]),
     * each with its profit pool and the partners' shares. The current month is not included: it is not finished.
     */
    fun finishedMonths(
        now: Long,
        sales: List<Sale>,
        expenses: List<Expense>,
        distributions: List<Distribution>,
        returns: List<SaleReturn>,
        investors: List<Investor>,
        entries: List<CapitalEntry>,
        payouts: List<InvestorPayout>
    ): List<InvestorMonth> {
        val first = active(entries).minOfOrNull { it.effectiveAt } ?: return emptyList()
        val currentStart = ProfitMath.monthRange(now).startInclusive
        val out = mutableListOf<InvestorMonth>()
        var anchor = first
        var guard = 0
        while (ProfitMath.monthRange(anchor).startInclusive < currentStart && guard++ < 600) {
            val range = ProfitMath.monthRange(anchor)
            val pool = ProfitMath.month(range, sales, expenses, distributions, returns).shopShare
            out += month(range, pool, investors, entries, payouts)
            anchor = PeriodMath.shift(ReportPeriod.MONTH, anchor, 1)
        }
        return out
    }
}

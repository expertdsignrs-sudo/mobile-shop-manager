package com.mobileshop.manager.domain

import java.util.Calendar
import java.util.TimeZone

/** What the shopkeeper types when a phone is sold on instalments (the phone, customer and price come from the sale form). */
data class PlanData(
    val months: Int,
    /** When the first instalment is due. */
    val firstDueAt: Long,
    val guarantorName: String = "",
    val guarantorPhone: String = "",
    val cnic: String = "",
    val note: String = ""
)

/** One instalment of a plan: number 1..months, the day it is due and how much. */
data class InstallmentDue(val number: Int, val dueAt: Long, val amount: Long)

enum class PlanState { COMPLETE, OVERDUE, DUE_TODAY, UPCOMING, CANCELLED }

/** Where a plan stands on a given day. All money is whole rupees. */
data class PlanStatus(
    val state: PlanState,
    val schedule: List<InstallmentDue>,
    /** Collected so far, not counting the down payment. */
    val paid: Long,
    val remaining: Long,
    /** Unpaid money from instalments whose day has already passed. */
    val overdue: Long,
    /** Unpaid money from an instalment that is due today. */
    val dueToday: Long,
    /** Number of instalments that are fully paid. */
    val paidCount: Int,
    /** The first instalment that is not fully paid, or null when everything is paid. */
    val next: InstallmentDue?,
    /** How much of [next] is still unpaid. */
    val nextLeft: Long,
    /** Days since the oldest unpaid instalment fell due (0 when nothing is overdue). */
    val daysLate: Int
)

/**
 * Pure instalment rules. The plan stores only the amount financed, the number of months and the first
 * due day; the schedule and everything else is worked out from that plus the money actually received,
 * so it can never disagree with the ledger.
 */
object Installments {
    const val MAX_MONTHS = 60
    const val CNIC_DIGITS = 13

    /** A message when the plan cannot be saved, otherwise null. [total] is the full sale price. */
    fun planError(total: Long, downPayment: Long, months: Int): String? {
        val financed = total - downPayment
        return when {
            months < 1 || months > MAX_MONTHS -> "Months must be between 1 and $MAX_MONTHS"
            downPayment < 0L -> "Down payment cannot be below 0"
            financed <= 0L -> "The down payment must be less than the price, so something is left to pay in instalments"
            financed < months -> "Too many months for such a small balance"
            else -> null
        }
    }

    /** CNIC is optional; when typed it must have 13 digits (dashes and spaces are ignored). */
    fun cnicError(raw: String): String? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        if (t.any { !(it.isDigit() || it == '-' || it == ' ') }) return "CNIC can only have digits and dashes"
        return if (t.count { it.isDigit() } == CNIC_DIGITS) null else "CNIC must have $CNIC_DIGITS digits"
    }

    /** Midnight at the start of the local day that contains [millis]. */
    fun startOfDay(millis: Long, tz: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(tz).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    /**
     * The instalments: equal amounts, with the last one taking the rounding remainder. The due day moves by whole
     * months from the first one (31 Jan -> 28 Feb -> 31 Mar), never drifting.
     */
    fun schedule(financed: Long, months: Int, firstDueAt: Long, tz: TimeZone = TimeZone.getDefault()): List<InstallmentDue> {
        if (months < 1 || financed < 1L) return emptyList()
        val each = financed / months
        return (1..months).map { n ->
            val due = Calendar.getInstance(tz).apply { timeInMillis = firstDueAt; add(Calendar.MONTH, n - 1) }.timeInMillis
            val amount = if (n < months) each else financed - each * (months - 1)
            InstallmentDue(n, due, amount)
        }
    }

    /**
     * The state of a plan on the day of [now]. [collected] is the money received on the sale (down payment included),
     * [cancelled] is true when the sale was cancelled.
     */
    fun status(
        financed: Long, months: Int, firstDueAt: Long, downPayment: Long, collected: Long, now: Long,
        cancelled: Boolean = false, tz: TimeZone = TimeZone.getDefault()
    ): PlanStatus {
        val schedule = schedule(financed, months, firstDueAt, tz)
        val paid = (collected - downPayment).coerceIn(0L, financed)
        val today = startOfDay(now, tz)
        var cumulative = 0L
        var paidCount = 0
        var next: InstallmentDue? = null
        var nextLeft = 0L
        var dueBefore = 0L
        var dueThrough = 0L
        var oldestUnpaidDay = 0L
        for (d in schedule) {
            cumulative += d.amount
            val day = startOfDay(d.dueAt, tz)
            if (day < today) dueBefore += d.amount
            if (day <= today) dueThrough += d.amount
            if (paid >= cumulative) {
                paidCount++
            } else if (next == null) {
                next = d
                nextLeft = cumulative - paid
                oldestUnpaidDay = day
            }
        }
        val remaining = financed - paid
        val overdue = (dueBefore - paid).coerceAtLeast(0L)
        val dueToday = ((dueThrough - paid).coerceAtLeast(0L) - overdue).coerceAtLeast(0L)
        val state = when {
            cancelled -> PlanState.CANCELLED
            remaining <= 0L -> PlanState.COMPLETE
            overdue > 0L -> PlanState.OVERDUE
            dueToday > 0L -> PlanState.DUE_TODAY
            else -> PlanState.UPCOMING
        }
        val daysLate = if (state == PlanState.OVERDUE && next != null) Math.round((today - oldestUnpaidDay) / 86_400_000.0).toInt().coerceAtLeast(1) else 0
        return PlanStatus(state, schedule, paid, remaining, overdue, dueToday, paidCount, next, nextLeft, daysLate)
    }
}

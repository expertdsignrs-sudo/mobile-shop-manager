package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.util.Fmt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* ---------- calculated views over sales / purchases ---------- */

/** Units still sold: the quantity minus anything the customer returned. */
val Sale.netQuantity: Int get() = quantity - returnedQty
val Sale.total: Long get() = unitPrice * netQuantity
val Sale.cost: Long get() = unitCost * netQuantity
val Sale.profit: Long get() = total - cost
val Sale.outstanding: Long get() = total - amountPaid
/** The partner's cut of this sale's profit (a loss is shared the same way). Zero for solo sales. */
val Sale.partnerShare: Long get() = if (partnerName != null && partnerSharePct > 0) profit * partnerSharePct / 100 else 0L
/** What stays with the shop after the partner's cut. */
val Sale.shopProfit: Long get() = profit - partnerShare
val Sale.paymentStatus: PaymentStatus get() = PaymentStatus.of(total, amountPaid)
val Purchase.total: Long get() = unitCost * quantity

enum class TxnKind { SALE, PURCHASE }
enum class KindFilter(val label: String) { ALL("All"), SALES("Sales"), PURCHASES("Purchases") }

/** One line in a transaction list (a sale or a purchase), already reduced to display values. */
data class TxnRow(
    val key: String,
    val kind: TxnKind,
    val id: Long,
    val timestamp: Long,
    val title: String,
    val subtitle: String,
    val detail: String,
    val amount: Long,
    val status: PaymentStatus?,
    val voided: Boolean,
    val searchText: String
)

data class DashboardStats(
    val totalSales: Long,
    val totalPurchases: Long,
    val inventoryValue: Long,
    val totalProfit: Long,
    val outstanding: Long,
    val unitsInStock: Int,
    val recent: List<TxnRow>,
    val partnerShare: Long = 0,
    val shopProfit: Long = totalProfit
)

data class ReportSummary(
    val salesCount: Int,
    val unitsSold: Int,
    val salesTotal: Long,
    val costOfGoods: Long,
    val grossProfit: Long,
    val purchasesCount: Int,
    val unitsPurchased: Int,
    val purchasesTotal: Long,
    val collected: Long,
    val outstanding: Long,
    val partnerShare: Long = 0,
    val shopProfit: Long = grossProfit
)

/** One partner's totals over a set of sales. */
data class PartnerSummary(
    val name: String,
    val deals: Int,
    val capital: Long,
    val profit: Long,
    val share: Long
)

object Calc {
    fun saleRow(s: Sale): TxnRow {
        val imeis = listOfNotNull(s.imei1, s.imei2)
        return TxnRow(
            key = "S${s.id}", kind = TxnKind.SALE, id = s.id, timestamp = s.soldAt,
            title = s.itemLabel,
            subtitle = "${s.customerName} · ${s.customerPhone}",
            detail = listOfNotNull(
                if (s.quantity > 1) "${s.quantity} x ${s.unitPrice}" else null,
                if (s.returnedQty > 0) "Returned ${s.returnedQty}" else null,
                if (s.invoiceId != null) "Invoice #${s.invoiceId}" else null,
                if (imeis.isNotEmpty()) "IMEI " + imeis.joinToString(" / ") else null,
                if (!s.voided) "Profit " + Fmt.money(s.profit) else null,
                if (s.partnerName != null) "Partner ${s.partnerName} ${s.partnerSharePct}%" else null
            ).joinToString(" · "),
            amount = s.total, status = s.paymentStatus, voided = s.voided,
            searchText = listOf(s.itemLabel, s.customerName, s.customerPhone, s.imei1, s.imei2, s.note, s.partnerName, s.invoiceId?.let { "invoice $it" }, "sale")
                .filterNotNull().joinToString(" ").lowercase()
        )
    }

    fun purchaseRow(p: Purchase): TxnRow {
        val imeis = listOfNotNull(p.imei1, p.imei2)
        return TxnRow(
            key = "P${p.id}", kind = TxnKind.PURCHASE, id = p.id, timestamp = p.purchasedAt,
            title = p.itemLabel,
            subtitle = listOf(p.supplierName, p.supplierPhone).filter { it.isNotBlank() }.joinToString(" · "),
            detail = listOfNotNull(
                "${p.quantity} x ${p.unitCost}",
                if (imeis.isNotEmpty()) "IMEI " + imeis.joinToString(" / ") else null,
                if (p.partnerName != null) "Partner ${p.partnerName} ${p.partnerSharePct}%" else null
            ).joinToString(" · "),
            amount = p.total, status = PaymentStatus.of(p.total, p.amountPaid), voided = p.voided,
            searchText = listOf(p.itemLabel, p.supplierName, p.supplierPhone, p.imei1, p.imei2, p.note, p.partnerName, "purchase")
                .filterNotNull().joinToString(" ").lowercase()
        )
    }

    fun summarize(sales: List<Sale>, purchases: List<Purchase>): ReportSummary {
        val active = sales.filter { !it.voided }
        val salesTotal = active.sumOf { it.total }
        val cogs = active.sumOf { it.cost }
        return ReportSummary(
            salesCount = active.size,
            unitsSold = active.sumOf { it.netQuantity },
            salesTotal = salesTotal,
            costOfGoods = cogs,
            grossProfit = salesTotal - cogs,
            purchasesCount = purchases.count { !it.voided },
            unitsPurchased = purchases.filter { !it.voided }.sumOf { it.quantity },
            purchasesTotal = purchases.filter { !it.voided }.sumOf { it.total },
            collected = active.sumOf { it.amountPaid },
            outstanding = active.sumOf { it.outstanding },
            partnerShare = active.sumOf { it.partnerShare },
            shopProfit = active.sumOf { it.shopProfit }
        )
    }

    /** Per-partner totals for the active (not cancelled) sales; empty when every deal was solo. */
    fun partnerSummaries(sales: List<Sale>): List<PartnerSummary> =
        sales.filter { !it.voided && it.partnerName != null && it.partnerSharePct > 0 }
            .groupBy { it.partnerName!! }
            .map { (name, list) ->
                PartnerSummary(
                    name = name, deals = list.size,
                    capital = list.sumOf { it.partnerCapital },
                    profit = list.sumOf { it.profit },
                    share = list.sumOf { it.partnerShare }
                )
            }
            .sortedByDescending { it.share }

    fun dashboard(products: List<Product>, sales: List<Sale>, purchases: List<Purchase>, recentCount: Int = 8): DashboardStats {
        val s = summarize(sales, purchases)
        val rows = (sales.map { saleRow(it) } + purchases.map { purchaseRow(it) })
            .sortedWith(compareByDescending<TxnRow> { it.timestamp }.thenByDescending { it.id })
            .take(recentCount)
        return DashboardStats(
            totalSales = s.salesTotal,
            totalPurchases = s.purchasesTotal,
            inventoryValue = products.sumOf { it.purchasePrice * it.quantity },
            totalProfit = s.grossProfit,
            outstanding = s.outstanding,
            unitsInStock = products.sumOf { it.quantity },
            recent = rows,
            partnerShare = s.partnerShare,
            shopProfit = s.shopProfit
        )
    }

    /** Case-insensitive search over customer/supplier, item, phone and IMEI, plus kind/status filters. */
    fun filterRows(rows: List<TxnRow>, query: String, kind: KindFilter, status: PaymentStatus?): List<TxnRow> {
        val q = query.trim().lowercase()
        return rows.filter { r ->
            val kindOk = when (kind) {
                KindFilter.ALL -> true
                KindFilter.SALES -> r.kind == TxnKind.SALE
                KindFilter.PURCHASES -> r.kind == TxnKind.PURCHASE
            }
            val statusOk = status == null || (r.kind == TxnKind.SALE && r.status == status && !r.voided)
            val queryOk = q.isEmpty() || r.searchText.contains(q)
            kindOk && statusOk && queryOk
        }
    }

    fun rows(sales: List<Sale>, purchases: List<Purchase>): List<TxnRow> =
        (sales.map { saleRow(it) } + purchases.map { purchaseRow(it) })
            .sortedWith(compareByDescending<TxnRow> { it.timestamp }.thenByDescending { it.id })
}

/* ---------- report periods ---------- */

enum class ReportPeriod(val label: String) {
    DAY("Daily"), WEEK("Weekly"), MONTH("Monthly"), ALL("All time")
}

data class DateRange(val startInclusive: Long, val endExclusive: Long) {
    operator fun contains(t: Long): Boolean = t >= startInclusive && t < endExclusive
}

object PeriodMath {
    /** Start of the day / Monday-based week / month containing [anchor], and the exclusive end. */
    fun rangeFor(period: ReportPeriod, anchor: Long, tz: TimeZone = TimeZone.getDefault()): DateRange {
        if (period == ReportPeriod.ALL) return DateRange(Long.MIN_VALUE, Long.MAX_VALUE)
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = anchor
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        when (period) {
            ReportPeriod.WEEK -> {
                val sinceMonday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0 ... Sun=6
                cal.add(Calendar.DAY_OF_MONTH, -sinceMonday)
            }
            ReportPeriod.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
            else -> Unit
        }
        val start = cal.timeInMillis
        when (period) {
            ReportPeriod.DAY -> cal.add(Calendar.DAY_OF_MONTH, 1)
            ReportPeriod.WEEK -> cal.add(Calendar.DAY_OF_MONTH, 7)
            ReportPeriod.MONTH -> cal.add(Calendar.MONTH, 1)
            ReportPeriod.ALL -> Unit
        }
        return DateRange(start, cal.timeInMillis)
    }

    /** Moves the anchor by [steps] days / weeks / months (negative = earlier). */
    fun shift(period: ReportPeriod, anchor: Long, steps: Int, tz: TimeZone = TimeZone.getDefault()): Long {
        if (period == ReportPeriod.ALL) return anchor
        val cal = Calendar.getInstance(tz)
        cal.timeInMillis = anchor
        when (period) {
            ReportPeriod.DAY -> cal.add(Calendar.DAY_OF_MONTH, steps)
            ReportPeriod.WEEK -> cal.add(Calendar.DAY_OF_MONTH, 7 * steps)
            ReportPeriod.MONTH -> cal.add(Calendar.MONTH, steps)
            ReportPeriod.ALL -> Unit
        }
        return cal.timeInMillis
    }

    fun label(period: ReportPeriod, anchor: Long, tz: TimeZone = TimeZone.getDefault()): String {
        fun fmt(pattern: String, t: Long): String =
            SimpleDateFormat(pattern, Locale.ENGLISH).apply { timeZone = tz }.format(Date(t))
        val r = rangeFor(period, anchor, tz)
        return when (period) {
            ReportPeriod.ALL -> "All time"
            ReportPeriod.DAY -> fmt("EEE, dd MMM yyyy", anchor)
            ReportPeriod.WEEK -> fmt("dd MMM", r.startInclusive) + " - " + fmt("dd MMM yyyy", r.endExclusive - 1)
            ReportPeriod.MONTH -> fmt("MMMM yyyy", anchor)
        }
    }
}

package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Investor
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleReturn
import com.mobileshop.manager.util.Fmt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A printable / exportable table. [total] is an optional last row shown in bold. */
data class ReportTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val total: List<String>? = null,
    /** Numeric columns are right aligned and written as numbers in Excel. */
    val numericColumns: Set<Int> = emptySet()
)

enum class ReportKind(val label: String, val usesRange: Boolean = true) {
    DAILY_SALES("Daily sales"),
    MONTHLY_SALES("Monthly sales"),
    PURCHASES("Purchases"),
    STOCK("Stock / inventory", false),
    CUSTOMER_LEDGER("Customer ledger", false),
    SUPPLIER_LEDGER("Supplier ledger", false),
    EXPENSES("Expenses"),
    CASH_FLOW("Cash flow"),
    PROFIT_LOSS("Profit & loss"),
    PARTNER_INVESTMENT("Partner investment", false),
    PARTNER_PROFIT("Monthly partner profit distribution"),
    BUSINESS("Complete business financial report")
}

/** Everything a report may need, read in one go so all reports agree with each other. */
data class ReportData(
    val products: List<Product>,
    val sales: List<Sale>,
    val purchases: List<Purchase>,
    val parties: List<Party>,
    val payments: List<Payment>,
    val accounts: List<Account>,
    val returns: List<SaleReturn>,
    val expenses: List<Expense>,
    val distributions: List<Distribution>,
    val investors: List<Investor>,
    val capital: List<CapitalEntry>,
    val investorPayouts: List<InvestorPayout>
)

object ReportBuilder {
    private fun d(t: Long) = Fmt.date(t)
    private fun m(v: Long) = v.toString()
    private fun month(t: Long) = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date(t))

    fun periodLabel(range: DateRange): String =
        if (range.startInclusive == Long.MIN_VALUE) "All dates" else d(range.startInclusive) + " to " + d(range.endExclusive - 1)

    fun build(kind: ReportKind, range: DateRange, x: ReportData): List<ReportTable> = when (kind) {
        ReportKind.DAILY_SALES -> listOf(dailySales(range, x))
        ReportKind.MONTHLY_SALES -> listOf(monthlySales(range, x))
        ReportKind.PURCHASES -> listOf(purchases(range, x))
        ReportKind.STOCK -> listOf(stock(x))
        ReportKind.CUSTOMER_LEDGER -> listOf(ledger(PartyKind.CUSTOMER, x))
        ReportKind.SUPPLIER_LEDGER -> listOf(ledger(PartyKind.SUPPLIER, x))
        ReportKind.EXPENSES -> listOf(expenses(range, x))
        ReportKind.CASH_FLOW -> listOf(cashFlow(range, x))
        ReportKind.PROFIT_LOSS -> listOf(profitLoss(range, x))
        ReportKind.PARTNER_INVESTMENT -> listOf(partnerInvestment(x))
        ReportKind.PARTNER_PROFIT -> partnerProfit(range, x)
        ReportKind.BUSINESS -> business(range, x)
    }

    fun dailySales(range: DateRange, x: ReportData): ReportTable {
        val rows = x.sales.filter { !it.voided && it.soldAt in range }.sortedBy { it.soldAt }
        return ReportTable(
            "Daily sales",
            listOf("Date", "Item", "Customer", "Qty", "Unit price", "Total", "Received", "Due", "Profit"),
            rows.map { listOf(d(it.soldAt), it.itemLabel, it.customerName, it.netQuantity.toString(), m(it.unitPrice), m(it.total), m(it.amountPaid), m(it.outstanding), m(it.profit)) },
            listOf("Total", "", "", rows.sumOf { it.netQuantity }.toString(), "", m(rows.sumOf { it.total }), m(rows.sumOf { it.amountPaid }), m(rows.sumOf { it.outstanding }), m(rows.sumOf { it.profit })),
            setOf(3, 4, 5, 6, 7, 8)
        )
    }

    fun monthlySales(range: DateRange, x: ReportData): ReportTable {
        val rows = x.sales.filter { !it.voided && it.soldAt in range }.groupBy { ProfitMath.monthRange(it.soldAt).startInclusive }.toSortedMap()
        return ReportTable(
            "Monthly sales",
            listOf("Month", "Sales", "Units", "Total", "Cost", "Gross profit"),
            rows.map { (start, l) -> listOf(month(start), l.size.toString(), l.sumOf { it.netQuantity }.toString(), m(l.sumOf { it.total }), m(l.sumOf { it.cost }), m(l.sumOf { it.profit })) },
            rows.values.flatten().let { l -> listOf("Total", l.size.toString(), l.sumOf { it.netQuantity }.toString(), m(l.sumOf { it.total }), m(l.sumOf { it.cost }), m(l.sumOf { it.profit })) },
            setOf(1, 2, 3, 4, 5)
        )
    }

    fun purchases(range: DateRange, x: ReportData): ReportTable {
        val rows = x.purchases.filter { !it.voided && it.purchasedAt in range }.sortedBy { it.purchasedAt }
        return ReportTable(
            "Purchases",
            listOf("Date", "Item", "Supplier", "Qty", "Unit cost", "Total", "Paid", "Due"),
            rows.map { listOf(d(it.purchasedAt), it.itemLabel, it.supplierName, it.quantity.toString(), m(it.unitCost), m(it.total), m(it.amountPaid), m(it.total - it.amountPaid)) },
            listOf("Total", "", "", rows.sumOf { it.quantity }.toString(), "", m(rows.sumOf { it.total }), m(rows.sumOf { it.amountPaid }), m(rows.sumOf { it.total - it.amountPaid })),
            setOf(3, 4, 5, 6, 7)
        )
    }

    fun stockValue(x: ReportData): Long = x.products.filter { it.quantity > 0 }.sumOf { it.purchasePrice * it.quantity }

    fun stock(x: ReportData): ReportTable {
        val rows = x.products.filter { it.quantity > 0 }.sortedBy { "${it.brand} ${it.model}" }
        return ReportTable(
            "Stock / inventory (current)",
            listOf("Item", "IMEI", "Qty", "Cost each", "Stock value (cost)", "Selling price"),
            rows.map { listOf(listOf(it.brand, it.model, it.colour).filter { s -> s.isNotBlank() }.joinToString(" "), it.imei1.orEmpty(), it.quantity.toString(), m(it.purchasePrice), m(it.purchasePrice * it.quantity), m(it.sellingPrice)) },
            listOf("Total", "", rows.sumOf { it.quantity }.toString(), "", m(rows.sumOf { it.purchasePrice * it.quantity }), ""),
            setOf(2, 3, 4, 5)
        )
    }

    fun ledger(kind: String, x: ReportData): ReportTable {
        val parties = x.parties.filter { it.kind == kind }
        val rows = parties.map { p ->
            val bal = if (kind == PartyKind.CUSTOMER) Ledger.customerBalance(p, x.sales, x.payments) else Ledger.supplierBalance(p, x.purchases, x.payments)
            listOf(p.name, p.phone, m(p.openingBalance), m(bal))
        }
        val total = parties.sumOf { p -> if (kind == PartyKind.CUSTOMER) Ledger.customerBalance(p, x.sales, x.payments) else Ledger.supplierBalance(p, x.purchases, x.payments) }
        return ReportTable(
            if (kind == PartyKind.CUSTOMER) "Customer ledger (they owe you)" else "Supplier ledger (you owe them)",
            listOf("Name", "Phone", "Opening", "Balance now"),
            rows, listOf("Total", "", "", m(total)), setOf(2, 3)
        )
    }

    fun expenses(range: DateRange, x: ReportData): ReportTable {
        val rows = x.expenses.filter { !it.voided && it.spentAt in range }.sortedBy { it.spentAt }
        return ReportTable(
            "Expenses",
            listOf("Date", "Category", "Note", "Amount"),
            rows.map { listOf(d(it.spentAt), it.category, it.note, m(it.amount)) },
            listOf("Total", "", "", m(rows.sumOf { it.amount })), setOf(3)
        )
    }

    fun cashFlow(range: DateRange, x: ReportData): ReportTable {
        fun cash(kind: String) = x.payments.filter { it.kind == kind && it.paidAt in range }.sumOf { PayKind.cashEffect(it.kind, it.amount) }
        val receipts = cash(PayKind.RECEIPT)
        val supplier = -cash(PayKind.PAYOUT)
        val refunds = -cash(PayKind.REFUND)
        val expenses = x.expenses.filter { !it.voided && it.spentAt in range }.sumOf { it.amount }
        val dealPartners = x.distributions.filter { !it.voided && it.paidAt in range }.sumOf { it.amount }
        val capIn = x.capital.filter { !it.voided && it.kind == CapitalKind.INVEST && it.effectiveAt in range }.sumOf { it.amount }
        val capOut = x.capital.filter { !it.voided && it.kind == CapitalKind.WITHDRAW && it.effectiveAt in range }.sumOf { it.amount }
        val profitOut = x.investorPayouts.filter { !it.voided && it.paidAt in range }.sumOf { it.amount }
        val inTotal = receipts + capIn
        val outTotal = supplier + refunds + expenses + dealPartners + capOut + profitOut
        val rows = listOf(
            listOf("IN", "Received from customers", m(receipts)),
            listOf("IN", "Capital invested by partners", m(capIn)),
            listOf("OUT", "Paid to suppliers", m(supplier)),
            listOf("OUT", "Refunds to customers", m(refunds)),
            listOf("OUT", "Expenses", m(expenses)),
            listOf("OUT", "Deal partners' profit paid", m(dealPartners)),
            listOf("OUT", "Capital withdrawn by partners", m(capOut)),
            listOf("OUT", "Partners' profit paid", m(profitOut))
        )
        return ReportTable("Cash flow (money actually moved)", listOf("Direction", "Item", "Amount"), rows, listOf("Net change", "In " + m(inTotal) + " - Out " + m(outTotal), m(inTotal - outTotal)), setOf(2))
    }

    fun profitLoss(range: DateRange, x: ReportData): ReportTable {
        val r = ProfitMath.month(range, x.sales, x.expenses, x.distributions, x.returns)
        val rows = mutableListOf(
            listOf("Sales (after returns)", m(r.salesTotal)),
            listOf("Cost of the units sold", m(r.salesTotal - r.grossProfit)),
            listOf("Gross profit", m(r.grossProfit))
        )
        r.expensesByCategory.forEach { (c, v) -> rows += listOf("Expense: $c", m(-v)) }
        rows += listOf("Net profit", m(r.netProfit))
        r.partners.forEach { rows += listOf("Deal partner ${it.name} (net share)", m(it.netShare)) }
        rows += listOf("Left for the shop's partners", m(r.shopShare))
        return ReportTable("Profit & loss", listOf("Item", "Amount"), rows, null, setOf(1))
    }

    fun partnerInvestment(x: ReportData): ReportTable {
        val total = InvestmentMath.totalCapital(x.capital)
        val rows = x.investors.map { i ->
            val cur = InvestmentMath.currentCapital(i.id, x.capital)
            val mine = x.capital.filter { it.investorId == i.id && !it.voided }
            listOf(
                i.name, m(mine.filter { it.kind == CapitalKind.INVEST }.sumOf { it.amount }),
                m(mine.filter { it.kind == CapitalKind.WITHDRAW }.sumOf { it.amount }), m(cur),
                if (total > 0) "%.1f%%".format(Locale.ENGLISH, cur * 100.0 / total) else "0%"
            )
        }
        return ReportTable("Partner investment", listOf("Partner", "Total invested", "Total withdrawn", "Current capital", "Share"), rows, listOf("Total", "", "", m(total), ""), setOf(1, 2, 3))
    }

    private fun monthsIn(range: DateRange, x: ReportData): List<DateRange> {
        val first = if (range.startInclusive == Long.MIN_VALUE)
            (x.capital.filter { !it.voided }.minOfOrNull { it.effectiveAt } ?: return emptyList()) else range.startInclusive
        val last = if (range.endExclusive == Long.MAX_VALUE) System.currentTimeMillis() else range.endExclusive - 1
        val out = mutableListOf<DateRange>()
        var a = first
        var guard = 0
        while (a <= last && guard++ < 600) {
            val r = ProfitMath.monthRange(a)
            out += r
            a = r.endExclusive
        }
        return out
    }

    fun partnerProfit(range: DateRange, x: ReportData): List<ReportTable> {
        val rows = mutableListOf<List<String>>()
        var pool = 0L
        for (mr in monthsIn(range, x)) {
            val rep = ProfitMath.month(mr, x.sales, x.expenses, x.distributions, x.returns)
            val im = InvestmentMath.month(mr, rep.shopShare, x.investors, x.capital, x.investorPayouts)
            pool += im.pool
            for (l in im.lines) rows += listOf(month(mr.startInclusive), m(rep.grossProfit), m(rep.expenseTotal), m(rep.netProfit), l.investor.name, m(l.capital), "%.1f%%".format(Locale.ENGLISH, l.percent), m(l.profit), m(l.paid), m(l.remaining))
        }
        return listOf(
            ReportTable(
                "Monthly partner profit distribution",
                listOf("Month", "Gross profit", "Expenses", "Net profit", "Partner", "Capital", "Share", "Profit", "Paid", "Still due"),
                rows,
                listOf("Total", "", "", "", "", "", "", m(rows.sumOf { it[7].toLong() }), m(rows.sumOf { it[8].toLong() }), m(rows.sumOf { it[9].toLong() })),
                setOf(1, 2, 3, 5, 7, 8, 9)
            )
        )
    }

    data class Reconciliation(val openings: Long, val netProfitToDate: Long, val paidOut: Long, val expected: Long)

    /**
     * What the shop's net assets should be if every record agrees: partners' capital + money/dues that were
     * already there + all profit earned - profit already paid out. Any gap means two places disagree.
     */
    fun reconciliation(x: ReportData): Reconciliation {
        val capital = InvestmentMath.totalCapital(x.capital)
        val openings = x.accounts.sumOf { it.openingBalance } +
            x.parties.filter { it.kind == PartyKind.CUSTOMER }.sumOf { it.openingBalance } -
            x.parties.filter { it.kind == PartyKind.SUPPLIER }.sumOf { it.openingBalance }
        val everything = DateRange(Long.MIN_VALUE, Long.MAX_VALUE)
        val profit = ProfitMath.month(everything, x.sales, x.expenses, x.distributions, x.returns).netProfit
        val paidOut = x.distributions.filter { !it.voided }.sumOf { it.amount } + x.investorPayouts.filter { !it.voided }.sumOf { it.amount }
        return Reconciliation(openings, profit, paidOut, capital + openings + profit - paidOut)
    }

    /** Cash and bank balances now + stock at cost + money owed to/by the shop, next to capital and profit kept. */
    fun business(range: DateRange, x: ReportData): List<ReportTable> {
        val cash = Ledger.accountBalances(x.accounts, x.payments, x.expenses, x.distributions, x.capital, x.investorPayouts).sumOf { it.balance }
        val stock = stockValue(x)
        val receivable = Ledger.totalReceivable(x.parties, x.sales, x.payments)
        val payable = Ledger.totalPayable(x.parties, x.purchases, x.payments)
        val assets = cash + stock + receivable
        val netAssets = assets - payable
        val capital = InvestmentMath.totalCapital(x.capital)
        val rec = reconciliation(x)
        val position = ReportTable(
            "Financial position (today)",
            listOf("Item", "Amount"),
            listOf(
                listOf("Cash and bank balances", m(cash)),
                listOf("Stock at cost (unsold phones, not profit)", m(stock)),
                listOf("Customers owe you", m(receivable)),
                listOf("Total assets", m(assets)),
                listOf("You owe suppliers", m(payable)),
                listOf("Net assets (assets - supplier dues)", m(netAssets)),
                listOf("Partners' capital", m(capital)),
                listOf("Net assets minus partners' capital", m(netAssets - capital)),
                listOf("Opening balances (accounts + customers - suppliers)", m(rec.openings)),
                listOf("Net profit to date (after returns and expenses)", m(rec.netProfitToDate)),
                listOf("Profit already paid out to partners", m(-rec.paidOut)),
                listOf("Expected net assets (capital + openings + profit - paid out)", m(rec.expected)),
                listOf("Unexplained difference (must be 0)", m(netAssets - rec.expected))
            ), null, setOf(1)
        )
        return listOf(
            position, profitLoss(range, x), cashFlow(range, x), partnerInvestment(x),
            stock(x), ledger(PartyKind.CUSTOMER, x), ledger(PartyKind.SUPPLIER, x)
        ) + partnerProfit(range, x)
    }
}

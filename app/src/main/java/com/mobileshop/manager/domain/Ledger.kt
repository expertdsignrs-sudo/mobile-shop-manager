package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Investor
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleReturn

object PayKind {
    const val RECEIPT = "RECEIPT"
    const val PAYOUT = "PAYOUT"
    /** Money handed back to a customer for returned goods. */
    const val REFUND = "REFUND"

    /** Effect of a payment on the money in the account: receipts add, payouts and refunds take away. */
    fun cashEffect(kind: String, amount: Long): Long = if (kind == RECEIPT) amount else -amount

    /** Effect of a payment on how much of a sale counts as paid: receipts add, refunds take away. */
    fun paidEffect(kind: String, amount: Long): Long = if (kind == REFUND) -amount else amount
}

object PartyKind {
    const val CUSTOMER = "CUSTOMER"
    const val SUPPLIER = "SUPPLIER"
}

object AccountType {
    const val CASH = "CASH"
    const val BANK = "BANK"
}

enum class PayMethod(val label: String) {
    CASH("Cash"), BANK("Bank transfer"), EASYPAISA("Easypaisa"), JAZZCASH("JazzCash"), CHEQUE("Cheque"), OTHER("Other");

    companion object {
        fun of(code: String): PayMethod = values().firstOrNull { it.name == code } ?: OTHER
    }
}

data class PartyBalance(val party: Party, val balance: Long)
data class AccountBalance(val account: Account, val balance: Long)

/** One line of the integrity report: something in the data that disagrees with something else. */
data class Issue(val where: String, val message: String)

/**
 * All money maths for balances. The payments table is the single source of truth; the
 * `amountPaid` columns on sales and purchases are caches that [Integrity] checks against it.
 * Payment amounts are signed (a reversal is negative) so plain sums are always correct.
 */
object Ledger {
    /** What the customer is charged: units kept (returned units are not charged). */
    fun saleTotal(s: Sale): Long = s.unitPrice * (s.quantity - s.returnedQty)
    fun purchaseTotal(p: Purchase): Long = p.unitCost * p.quantity

    /** Money in the account: opening + receipts - payouts. */
    fun accountBalance(
        a: Account, payments: List<Payment>, expenses: List<Expense> = emptyList(), distributions: List<Distribution> = emptyList(),
        capital: List<CapitalEntry> = emptyList(), investorPayouts: List<InvestorPayout> = emptyList()
    ): Long =
        a.openingBalance +
            capital.filter { it.accountId == a.id && !it.voided }.sumOf { InvestmentMath.signed(it) } -
            investorPayouts.filter { it.accountId == a.id && !it.voided }.sumOf { it.amount } +
            payments.filter { it.accountId == a.id }.sumOf { PayKind.cashEffect(it.kind, it.amount) } -
            expenses.filter { it.accountId == a.id && !it.voided }.sumOf { it.amount } -
            distributions.filter { it.accountId == a.id && !it.voided }.sumOf { it.amount }

    fun accountBalances(
        accounts: List<Account>, payments: List<Payment>, expenses: List<Expense> = emptyList(), distributions: List<Distribution> = emptyList(),
        capital: List<CapitalEntry> = emptyList(), investorPayouts: List<InvestorPayout> = emptyList()
    ): List<AccountBalance> =
        accounts.map { AccountBalance(it, accountBalance(it, payments, expenses, distributions, capital, investorPayouts)) }

    /** What the customer owes us: opening + their (not cancelled) sales - what they paid. */
    fun customerBalance(p: Party, sales: List<Sale>, payments: List<Payment>): Long =
        p.openingBalance +
            sales.filter { it.partyId == p.id && !it.voided }.sumOf { saleTotal(it) } -
            payments.filter { it.partyId == p.id && (it.kind == PayKind.RECEIPT || it.kind == PayKind.REFUND) }.sumOf { PayKind.paidEffect(it.kind, it.amount) }

    /** What we owe the supplier: opening + their purchases - what we paid. */
    fun supplierBalance(p: Party, purchases: List<Purchase>, payments: List<Payment>): Long =
        p.openingBalance +
            purchases.filter { it.partyId == p.id && !it.voided }.sumOf { purchaseTotal(it) } -
            payments.filter { it.partyId == p.id && it.kind == PayKind.PAYOUT }.sumOf { it.amount }

    fun partyBalances(parties: List<Party>, sales: List<Sale>, purchases: List<Purchase>, payments: List<Payment>): List<PartyBalance> =
        parties.map {
            PartyBalance(
                it,
                if (it.kind == PartyKind.CUSTOMER) customerBalance(it, sales, payments) else supplierBalance(it, purchases, payments)
            )
        }

    fun totalReceivable(parties: List<Party>, sales: List<Sale>, payments: List<Payment>): Long =
        parties.filter { it.kind == PartyKind.CUSTOMER }.sumOf { customerBalance(it, sales, payments) }

    fun totalPayable(parties: List<Party>, purchases: List<Purchase>, payments: List<Payment>): Long =
        parties.filter { it.kind == PartyKind.SUPPLIER }.sumOf { supplierBalance(it, purchases, payments) }

    fun paidFor(saleId: Long, payments: List<Payment>): Long =
        payments.filter { it.saleId == saleId }.sumOf { PayKind.paidEffect(it.kind, it.amount) }

    fun paidForPurchase(purchaseId: Long, payments: List<Payment>): Long =
        payments.filter { it.purchaseId == purchaseId }.sumOf { it.amount }

    /** A statement for one party: every sale/purchase and payment in date order with a running balance. */
    data class StatementLine(val at: Long, val text: String, val debit: Long, val credit: Long, val balance: Long)

    fun statement(p: Party, sales: List<Sale>, purchases: List<Purchase>, payments: List<Payment>, returns: List<SaleReturn> = emptyList()): List<StatementLine> {
        val raw = mutableListOf<Triple<Long, String, Long>>() // time, text, signed effect on balance
        if (p.kind == PartyKind.CUSTOMER) {
            val mine = sales.filter { it.partyId == p.id && !it.voided }
            mine.forEach { raw += Triple(it.soldAt, "Sale: ${it.itemLabel}", it.unitPrice * it.quantity) }
            val byId = mine.associateBy { it.id }
            returns.forEach { r -> byId[r.saleId]?.let { raw += Triple(r.returnedAt, "Returned: ${it.itemLabel} x${r.quantity}", -(it.unitPrice * r.quantity)) } }
            val voidedSaleIds = sales.filter { it.voided }.map { it.id }.toSet()
            payments.filter { it.partyId == p.id && (it.kind == PayKind.RECEIPT || it.kind == PayKind.REFUND) && it.saleId !in voidedSaleIds }.forEach {
                val eff = -PayKind.paidEffect(it.kind, it.amount)
                raw += Triple(it.paidAt, if (it.kind == PayKind.REFUND) (if (it.amount < 0) "Refund reversed" else "Refund paid") else if (it.amount < 0) "Payment reversed" else "Payment received", eff)
            }
        } else {
            purchases.filter { it.partyId == p.id && !it.voided }.forEach { raw += Triple(it.purchasedAt, "Purchase: ${it.itemLabel}", purchaseTotal(it)) }
            val voidedPurchaseIds = purchases.filter { it.voided }.map { it.id }.toSet()
            payments.filter { it.partyId == p.id && it.kind == PayKind.PAYOUT && it.purchaseId !in voidedPurchaseIds }.forEach {
                raw += Triple(it.paidAt, if (it.amount < 0) "Payment reversed" else "Payment made", -it.amount)
            }
        }
        var running = p.openingBalance
        return raw.sortedBy { it.first }.map { (t, text, eff) ->
            running += eff
            StatementLine(t, text, if (eff > 0) eff else 0, if (eff < 0) -eff else 0, running)
        }
    }
}

/** Cross-checks every place a balance is kept. An empty list means everything agrees. */
object Integrity {
    fun check(
        products: List<Product>, sales: List<Sale>, purchases: List<Purchase>,
        accounts: List<Account>, parties: List<Party>, payments: List<Payment>,
        returns: List<SaleReturn> = emptyList(),
        expenses: List<Expense> = emptyList(),
        distributions: List<Distribution> = emptyList(),
        investors: List<Investor> = emptyList(),
        capital: List<CapitalEntry> = emptyList()
    ): List<Issue> {
        val issues = mutableListOf<Issue>()
        val accountIds = accounts.map { it.id }.toSet()
        val partyIds = parties.associateBy { it.id }
        val byId = payments.associateBy { it.id }

        for (s in sales) {
            val paid = Ledger.paidFor(s.id, payments)
            val total = Ledger.saleTotal(s)
            val returned = returns.filter { it.saleId == s.id }.sumOf { it.quantity }
            if (returned != s.returnedQty) issues += Issue("Sale #${s.id}", "records ${s.returnedQty} returned but return entries add up to $returned")
            if (s.returnedQty < 0 || s.returnedQty > s.quantity) issues += Issue("Sale #${s.id}", "returned quantity out of range")
            if (paid != s.amountPaid) issues += Issue("Sale #${s.id}", "recorded paid ${s.amountPaid} but payments add up to $paid")
            if (paid < 0 || paid > total) issues += Issue("Sale #${s.id}", "payments $paid outside 0..$total")
            if (s.voided && paid != 0L) issues += Issue("Sale #${s.id}", "cancelled but still holds $paid in payments")
            if (s.partyId != null && s.partyId !in partyIds) issues += Issue("Sale #${s.id}", "points to a missing customer")
            if (!s.voided && s.partyId == null && paid < total) issues += Issue("Sale #${s.id}", "${total - paid} is unpaid but no customer is attached, so nobody owes it")
        }
        for (p in purchases) {
            val paid = Ledger.paidForPurchase(p.id, payments)
            val total = Ledger.purchaseTotal(p)
            if (paid != p.amountPaid) issues += Issue("Purchase #${p.id}", "recorded paid ${p.amountPaid} but payments add up to $paid")
            if (p.voided && paid != 0L) issues += Issue("Purchase #${p.id}", "cancelled but still holds $paid in payments")
            if (paid < 0 || paid > total) issues += Issue("Purchase #${p.id}", "payments $paid outside 0..$total")
        }
        for (pay in payments) {
            if (pay.accountId !in accountIds) issues += Issue("Payment #${pay.id}", "points to a missing account")
            if (pay.kind == PayKind.REFUND && pay.saleId == null) issues += Issue("Payment #${pay.id}", "refund without a sale")
            if ((pay.saleId == null) == (pay.purchaseId == null)) issues += Issue("Payment #${pay.id}", "must belong to exactly one sale or purchase")
            if (pay.kind == PayKind.RECEIPT && pay.saleId == null) issues += Issue("Payment #${pay.id}", "receipt without a sale")
            if (pay.kind == PayKind.PAYOUT && pay.purchaseId == null) issues += Issue("Payment #${pay.id}", "payout without a purchase")
            val orig = pay.reversalOf?.let { byId[it] }
            if (pay.reversalOf != null) {
                if (orig == null) issues += Issue("Payment #${pay.id}", "reverses a payment that does not exist")
                else if (orig.amount + pay.amount != 0L) issues += Issue("Payment #${pay.id}", "does not exactly cancel payment #${orig.id}")
            } else if (pay.amount <= 0) issues += Issue("Payment #${pay.id}", "amount must be positive")
        }
        for (x in expenses) {
            if (x.amount <= 0) issues += Issue("Expense #${x.id}", "amount must be positive")
            if (x.accountId !in accountIds) issues += Issue("Expense #${x.id}", "points to a missing account")
        }
        for (d in distributions) {
            if (d.amount <= 0) issues += Issue("Partner payout #${d.id}", "amount must be positive")
            if (d.accountId !in accountIds) issues += Issue("Partner payout #${d.id}", "points to a missing account")
        }
        val investorIds = investors.map { it.id }.toSet()
        for (c in capital) {
            if (c.amount <= 0) issues += Issue("Capital entry #${c.id}", "amount must be positive")
            if (c.accountId !in accountIds) issues += Issue("Capital entry #${c.id}", "points to a missing account")
            if (c.investorId !in investorIds) issues += Issue("Capital entry #${c.id}", "points to a missing partner")
        }
        for (i in investors) {
            if (InvestmentMath.currentCapital(i.id, capital) < 0) issues += Issue("Partner ${i.name}", "has withdrawn more than invested")
        }
        for (p in products) {
            if (p.quantity < 0) issues += Issue("Item #${p.id}", "negative stock")
            // Items that came in through purchases: stock must equal bought - sold (+ returned).
            val bought = purchases.filter { it.productId == p.id && !it.voided }
            if (bought.isNotEmpty()) {
                val expected = bought.sumOf { it.quantity } - sales.filter { it.productId == p.id && !it.voided }.sumOf { it.quantity - it.returnedQty }
                if (expected != p.quantity) issues += Issue("Item #${p.id}", "stock is ${p.quantity} but purchases and sales say $expected")
            }
        }

        // The two ways of adding up what customers owe must agree when there are no opening balances.
        val ledgerRecv = Ledger.totalReceivable(parties, sales, payments)
        val namedSalesOutstanding = sales.filter { !it.voided && it.partyId != null }.sumOf { Ledger.saleTotal(it) - Ledger.paidFor(it.id, payments) }
        val opening = parties.filter { it.kind == PartyKind.CUSTOMER }.sumOf { it.openingBalance }
        if (ledgerRecv != namedSalesOutstanding + opening) issues += Issue("Customers", "ledger total $ledgerRecv differs from sales outstanding ${namedSalesOutstanding + opening}")
        val ledgerPay = Ledger.totalPayable(parties, purchases, payments)
        val namedPurchOutstanding = purchases.filter { it.partyId != null && !it.voided }.sumOf { Ledger.purchaseTotal(it) - Ledger.paidForPurchase(it.id, payments) }
        val openingS = parties.filter { it.kind == PartyKind.SUPPLIER }.sumOf { it.openingBalance }
        if (ledgerPay != namedPurchOutstanding + openingS) issues += Issue("Suppliers", "ledger total $ledgerPay differs from purchases outstanding ${namedPurchOutstanding + openingS}")
        return issues
    }
}

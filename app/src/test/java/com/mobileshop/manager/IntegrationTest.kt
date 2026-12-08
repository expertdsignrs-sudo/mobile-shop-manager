package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.data.BackupData
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Integrity
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.PartnerDeal
import com.mobileshop.manager.domain.PartyKind
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.total
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Business-flow tests: one operation must move stock, balances and cash together, and every place
 * that shows a number (ledgers, accounts, reports, dashboard) must agree.
 */
class IntegrationTest {
    private val s = Shop()

    private fun phone(imei: String, cost: Long = 30_000) = ProductData(
        brand = "Samsung", model = "A15", ramGb = 8, storageGb = 128, colour = "Black",
        imei1 = imei, imei2 = null, purchasePrice = cost, sellingPrice = 36_000, quantity = 1
    )

    private fun buy(imei: String, cost: Long = 30_000, paid: Long? = null, supplier: String = "Haji Traders") = runBlocking {
        s.repo.recordPurchase(
            PurchaseData(null, phone(imei, cost), 1, cost, supplier, "0300", 100L, "", amountPaid = paid)
        )
    }

    private fun sell(productId: Long, price: Long = 36_000, paid: Long = price, customer: String = "Ali Raza") = runBlocking {
        s.repo.recordSale(SaleData(productId, 1, price, paid, customer, "0301", null, 200L, ""))
    }

    private fun id(r: SaveResult) = (r as SaveResult.Success).id
    private fun productOf(purchaseId: Long) = s.purchases.rows.value.first { it.id == purchaseId }.productId!!

    private fun issues() = runBlocking { s.repo.integrityIssues() }
    private fun cash() = Ledger.accountBalances(s.accounts.rows.value, s.payments.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.capital.rows.value, s.investorPayouts.rows.value).sumOf { it.balance }

    @Test fun purchaseUpdatesStockSupplierAndCash() = runBlocking {
        val pu = id(buy("490154203237518", paid = 10_000))
        assertEquals(1, s.products.rows.value.single().quantity)
        val sup = s.parties.rows.value.single { it.kind == PartyKind.SUPPLIER }
        assertEquals(20_000L, Ledger.supplierBalance(sup, s.purchases.rows.value, s.payments.rows.value))
        assertEquals(-10_000L, cash())
        assertEquals(10_000L, s.purchases.rows.value.single { it.id == pu }.amountPaid)
        assertTrue(issues().isEmpty())
    }

    @Test fun saleUpdatesStockCustomerCashAndProfit() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 16_000))
        assertEquals(0, s.products.rows.value.single().quantity)
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(20_000L, Ledger.customerBalance(cust, s.sales.rows.value, s.payments.rows.value))
        assertEquals(-30_000L + 16_000L, cash())
        val sum = Calc.summarize(s.sales.rows.value, s.purchases.rows.value)
        assertEquals(6_000L, sum.grossProfit)
        assertTrue(s.sales.rows.value.single { it.id == sid }.amountPaid == 16_000L)
        assertTrue(issues().isEmpty())
    }

    @Test fun laterPaymentsSettleTheLedgerAndCash() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 10_000))
        assertTrue(s.repo.receivePayment(sid, 26_000, null, "CASH", "", "", 300L) is SaveResult.Success)
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(0L, Ledger.customerBalance(cust, s.sales.rows.value, s.payments.rows.value))
        assertEquals(6_000L, cash())
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.receivePayment(sid, 1, null, "CASH", "", "", 300L))) // nothing left to pay
        assertTrue(issues().isEmpty())
    }

    @Test fun reversingAPaymentRestoresBalances() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 36_000))
        val pay = s.payments.rows.value.single { it.saleId == sid }
        assertTrue(s.repo.reversePayment(pay.id, "wrong entry") is SaveResult.Success)
        assertTrue(s.repo.reversePayment(pay.id, "again") is SaveResult.Rejected)
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(36_000L, Ledger.customerBalance(cust, s.sales.rows.value, s.payments.rows.value))
        assertEquals(-30_000L, cash())
        assertEquals(0L, s.sales.rows.value.single().amountPaid)
        assertEquals(3, s.payments.rows.value.size) // purchase payout + receipt + reversal: nothing deleted
        assertTrue(issues().isEmpty())
    }

    @Test fun cancellingASaleReturnsStockAndMoney() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 20_000))
        assertTrue(s.repo.voidSale(sid) is SaveResult.Success)
        assertEquals(1, s.products.rows.value.single().quantity)
        assertEquals(-30_000L, cash())
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(0L, Ledger.customerBalance(cust, s.sales.rows.value, s.payments.rows.value))
        assertEquals(0L, s.sales.rows.value.single().amountPaid)
        assertTrue(issues().isEmpty())
    }

    @Test fun walkInSalesMustBePaidInFull() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val r = sell(prod, paid = 10_000, customer = "Walk-in customer")
        assertTrue(Field.CUSTOMER_NAME in errors(r))
        assertEquals(1, s.products.rows.value.single().quantity) // nothing changed
        assertTrue(sell(prod, paid = 36_000, customer = "Walk-in customer") is SaveResult.Success)
        assertTrue(s.parties.rows.value.none { it.kind == PartyKind.CUSTOMER })
        assertTrue(issues().isEmpty())
    }

    @Test fun anUnnamedSupplierMustBePaidInFull() = runBlocking {
        assertTrue(Field.SUPPLIER_NAME in errors(buy("490154203237518", paid = 5_000, supplier = "")))
        assertTrue(s.products.rows.value.isEmpty())
        assertTrue(s.accounts.rows.value.isEmpty())
    }

    @Test fun payingASupplierLaterReducesWhatIsOwed() = runBlocking {
        val pu = id(buy("490154203237518", paid = 0))
        assertTrue(s.repo.payPurchase(pu, 30_000, null, "CASH", "", "", 400L) is SaveResult.Success)
        val sup = s.parties.rows.value.single()
        assertEquals(0L, Ledger.supplierBalance(sup, s.purchases.rows.value, s.payments.rows.value))
        assertEquals(-30_000L, cash())
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.payPurchase(pu, 1, null, "CASH", "", "", 400L)))
        assertTrue(issues().isEmpty())
    }

    @Test fun dashboardReportsAndLedgersAgree() = runBlocking {
        val a = productOf(id(buy("490154203237518", 30_000, paid = 20_000)))
        val b = productOf(id(buy("356938035643809", 10_000)))
        sell(a, 36_000, paid = 6_000)
        val sid2 = id(sell(b, 12_000, paid = 12_000, customer = "Walk-in customer"))
        val sales = s.sales.rows.value
        val purchases = s.purchases.rows.value
        val pay = s.payments.rows.value
        val receivableLedger = Ledger.totalReceivable(s.parties.rows.value, sales, pay)
        val receivableSales = sales.filter { !it.voided }.sumOf { Ledger.saleTotal(it) - it.amountPaid }
        assertEquals(receivableSales, receivableLedger)
        assertEquals(30_000L, receivableLedger)
        val payable = Ledger.totalPayable(s.parties.rows.value, purchases, pay)
        assertEquals(10_000L, payable)
        assertEquals(purchases.sumOf { Ledger.purchaseTotal(it) } - purchases.sumOf { it.amountPaid }, payable)
        // cash = received - paid out
        assertEquals(6_000L + 12_000L - 20_000L - 10_000L, cash())
        // reports see the same sales the ledger does
        val sum = Calc.summarize(sales, purchases)
        assertEquals(sales.sumOf { it.amountPaid }, sum.collected)
        assertTrue(issues().isEmpty())
        assertTrue(sid2 > 0)
    }

    @Test fun integrityCheckerCatchesTampering() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        sell(prod, paid = 36_000)
        s.sales.rows.value = s.sales.rows.value.map { it.copy(amountPaid = 1L) } // cache no longer matches payments
        assertTrue(issues().any { it.message.contains("payments add up") })
    }

    @Test fun backupRoundTripKeepsEveryLedgerRecord() = runBlocking {
        val prod = productOf(id(buy("490154203237518", paid = 10_000)))
        sell(prod, paid = 16_000)
        val before = s.repo.exportAll()
        val decoded = BackupCodec.decode(BackupCodec.encode(before, 5L))
        assertEquals(before, decoded)
        val t = Shop()
        assertTrue(t.repo.restoreAll(decoded) is SaveResult.Success)
        assertEquals(before, t.repo.exportAll())
        assertTrue(runBlocking { t.repo.integrityIssues() }.isEmpty())
    }

    @Test fun oldBackupWithoutPaymentsIsUpgradedConsistently() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        sell(prod, paid = 20_000, customer = "Ali Raza")
        val cur = s.repo.exportAll()
        // what a v1 file contained: no ledger tables, no paid-on-purchase, no parties
        val v1 = BackupData(cur.products, cur.sales.map { it.copy(partyId = null) }, cur.purchases.map { it.copy(partyId = null, amountPaid = 0) }, cur.partners)
        val old = BackupCodec.encode(v1, 1L).replace(Regex("\"formatVersion\"\\s*:\\s*6"), "\"formatVersion\":1")
        val up = BackupCodec.decode(old)
        assertEquals(1, up.accounts.size)
        assertEquals(2, up.payments.size)
        assertEquals(2, up.parties.size) // Ali Raza (customer) + Haji Traders (supplier)
        assertEquals(16_000L, Ledger.totalReceivable(up.parties, up.sales, up.payments))
        assertEquals(0L, Ledger.totalPayable(up.parties, up.purchases, up.payments))
        val t = Shop()
        assertTrue(t.repo.restoreAll(up) is SaveResult.Success)
        assertTrue(runBlocking { t.repo.integrityIssues() }.isEmpty())
    }

    @Test fun returnOfAPaidSaleRefundsCashRestocksAndShrinksProfit() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 36_000))
        assertEquals(6_000L, Calc.summarize(s.sales.rows.value, s.purchases.rows.value).grossProfit)
        assertTrue(s.repo.returnSale(sid, 1, "screen issue", null, 500L) is SaveResult.Success)
        assertEquals(1, s.products.rows.value.single().quantity)           // back on the shelf
        assertEquals(-30_000L, cash())                                      // refund paid out of cash
        val sum = Calc.summarize(s.sales.rows.value, s.purchases.rows.value)
        assertEquals(0L, sum.grossProfit); assertEquals(0L, sum.salesTotal); assertEquals(0, sum.unitsSold)
        assertEquals(0L, s.sales.rows.value.single().amountPaid)
        assertTrue(Field.QUANTITY in errors(s.repo.returnSale(sid, 1, "", null, 500L)))   // nothing left to return
        assertTrue(issues().isEmpty())
    }

    @Test fun returnOfAnUnpaidSaleOnlyReducesWhatTheCustomerOwes() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 10_000))
        s.repo.returnSale(sid, 1, "", null, 500L)
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(-0L, Ledger.customerBalance(cust, s.sales.rows.value, s.payments.rows.value))
        assertEquals(-30_000L, cash())          // 10,000 received, 10,000 refunded, 30,000 spent
        assertEquals(1, s.returns.rows.value.size)
        assertEquals(10_000L, s.returns.rows.value.single().refundAmount)
        assertTrue(issues().isEmpty())
    }

    @Test fun partialReturnOfBulkItemsKeepsEverythingConsistent() = runBlocking {
        val bulk = ProductData(brand = "", model = "Charger", ramGb = 0, storageGb = 0, colour = "", imei1 = null, imei2 = null, purchasePrice = 200, sellingPrice = 300, quantity = 10)
        val prod = productOf(id(s.repo.recordPurchase(PurchaseData(null, bulk, 10, 200, "Haji", "", 1L, "", amountPaid = null))))
        val sid = id(s.repo.recordSale(SaleData(prod, 4, 300, 1_200, "Walk-in customer", "", null, 2L, "")))
        assertTrue(s.repo.returnSale(sid, 1, "", null, 3L) is SaveResult.Success)
        assertEquals(7, s.products.rows.value.single().quantity)
        assertEquals(900L, s.sales.rows.value.single().total)
        assertEquals(900L, s.sales.rows.value.single().amountPaid)
        assertEquals(-2_000L + 900L, cash())
        assertTrue(s.repo.voidSale(sid) is SaveResult.Rejected)   // cannot cancel after a return
        assertTrue(issues().isEmpty())
    }

    @Test fun backupKeepsReturns() = runBlocking {
        val prod = productOf(id(buy("490154203237518")))
        val sid = id(sell(prod, paid = 36_000))
        s.repo.returnSale(sid, 1, "x", null, 500L)
        val before = s.repo.exportAll()
        assertEquals(before, BackupCodec.decode(BackupCodec.encode(before, 9L)))
        val t = Shop()
        assertTrue(t.repo.restoreAll(before) is SaveResult.Success)
        assertEquals(before, t.repo.exportAll())
        assertTrue(runBlocking { t.repo.integrityIssues() }.isEmpty())
    }

    @Test fun multiItemInvoiceSplitsPaymentAndUpdatesEverythingOnce() = runBlocking {
        val a = productOf(id(buy("490154203237518", 30_000)))
        val b = productOf(id(buy("356938035643809", 10_000)))
        val lines = listOf(
            SaleData(a, 1, 36_000, 0, "Ali Raza", "0301", null, 200L, ""),
            SaleData(b, 1, 12_000, 0, "Ali Raza", "0301", null, 200L, "")
        )
        val r = s.repo.recordInvoice(lines, 40_000)
        assertTrue(r is SaveResult.Success)
        val sales = s.sales.rows.value
        assertEquals(2, sales.size)
        assertEquals(1, sales.map { it.invoiceId }.toSet().size)
        assertEquals(40_000L, sales.sumOf { it.amountPaid })
        assertEquals(36_000L, sales[0].amountPaid)                       // paid in line order
        assertEquals(0, s.products.rows.value.sumOf { it.quantity })
        val cust = s.parties.rows.value.single { it.kind == PartyKind.CUSTOMER }
        assertEquals(8_000L, Ledger.customerBalance(cust, sales, s.payments.rows.value))
        assertEquals(-40_000L + 40_000L, cash())
        assertEquals(8_000L, Calc.summarize(sales, s.purchases.rows.value).outstanding)
        assertTrue(issues().isEmpty())
    }

    @Test fun invoiceWithAShortageChangesNothing() = runBlocking {
        val a = productOf(id(buy("490154203237518")))
        val lines = listOf(
            SaleData(a, 1, 36_000, 0, "Ali Raza", "", null, 1L, ""),
            SaleData(a, 1, 36_000, 0, "Ali Raza", "", null, 1L, "")   // same single phone twice
        )
        assertTrue(Field.QUANTITY in errors(s.repo.recordInvoice(lines, 72_000)))
        assertTrue(s.sales.rows.value.isEmpty())
        assertEquals(1, s.products.rows.value.single().quantity)
        assertTrue(s.payments.rows.value.none { it.kind == "RECEIPT" })
    }

    @Test fun invoiceForWalkInMustBePaidInFull() = runBlocking {
        val a = productOf(id(buy("490154203237518")))
        val l = listOf(SaleData(a, 1, 36_000, 0, "Walk-in customer", "", null, 1L, ""))
        assertTrue(Field.CUSTOMER_NAME in errors(s.repo.recordInvoice(l, 10_000)))
        assertTrue(s.repo.recordInvoice(l, 36_000) is SaveResult.Success)
        assertTrue(issues().isEmpty())
    }

    @Test fun invoiceKeepsInvoiceNumberThroughBackup() = runBlocking {
        val a = productOf(id(buy("490154203237518")))
        val b = productOf(id(buy("356938035643809", 10_000)))
        s.repo.recordInvoice(listOf(SaleData(a, 1, 36_000, 0, "Ali", "", null, 1L, ""), SaleData(b, 1, 12_000, 0, "Ali", "", null, 1L, "")), 48_000)
        val before = s.repo.exportAll()
        assertEquals(before, BackupCodec.decode(BackupCodec.encode(before, 1L)))
    }

    /** Two partner deals in one month: 30% each of 10,000 profit; 2,000 of expenses. */
    private fun twoPartnerMonth(): Long = runBlocking {
        val a = productOf(id(buy("490154203237518", 30_000)))
        val b = productOf(id(buy("356938035643809", 30_000)))
        s.repo.recordSale(SaleData(a, 1, 40_000, 40_000, "Walk-in customer", "", null, 200L, "", PartnerDeal("Bilal", 0, 30)))
        s.repo.recordSale(SaleData(b, 1, 40_000, 40_000, "Walk-in customer", "", null, 200L, "", PartnerDeal("Chacha", 0, 30)))
        ProfitMath.monthRange(200L).startInclusive
    }

    @Test fun expensesReduceNetProfitAndCash() = runBlocking {
        val month = twoPartnerMonth()
        val cashBefore = cash()
        assertTrue(s.repo.addExpense("Rent", 2_000, null, "", 300L) is SaveResult.Success)
        assertEquals(cashBefore - 2_000, cash())
        val rep = ProfitMath.month(ProfitMath.monthRange(month), s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(20_000L, rep.grossProfit)
        assertEquals(18_000L, rep.netProfit)
        assertEquals(listOf("Rent" to 2_000L), rep.expensesByCategory)
        assertTrue(Field.CATEGORY in errors(s.repo.addExpense(" ", 5, null, "", 1L)))
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.addExpense("Rent", 0, null, "", 1L)))
        // cancelling it gives the money back and the profit returns
        assertTrue(s.repo.voidExpense(1L) is SaveResult.Success)
        assertEquals(cashBefore, cash())
        assertTrue(s.repo.voidExpense(1L) is SaveResult.Rejected)
        assertTrue(issues().isEmpty())
    }

    @Test fun partnerSharesPlusShopShareAlwaysEqualNetProfit() = runBlocking {
        val month = twoPartnerMonth()
        s.repo.addExpense("Rent", 2_000, null, "", 300L)
        val rep = ProfitMath.month(ProfitMath.monthRange(month), s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(2, rep.partners.size)
        rep.partners.forEach { assertEquals(3_000L, it.grossShare); assertEquals(300L, it.expenseShare); assertEquals(2_700L, it.netShare) }
        assertEquals(12_600L, rep.shopShare)
        assertEquals(rep.netProfit, rep.partners.sumOf { it.netShare } + rep.shopShare)
    }

    @Test fun partnerPayoutsAreLimitedToWhatIsDueAndComeOutOfCash() = runBlocking {
        val month = twoPartnerMonth()
        s.repo.addExpense("Rent", 2_000, null, "", 300L)
        val before = cash()
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.payPartner("Bilal", month, 2_701, null, 400L)))   // more than due
        assertTrue(s.repo.payPartner("Bilal", month, 1_000, null, 400L) is SaveResult.Success)
        assertEquals(before - 1_000, cash())
        assertTrue(s.repo.payPartner("Bilal", month, 1_700, null, 400L) is SaveResult.Success)
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.payPartner("Bilal", month, 1, null, 400L)))      // fully paid now
        assertTrue(Field.PARTNER_NAME in errors(s.repo.payPartner("Nobody", month, 1, null, 400L)))
        val rep = ProfitMath.month(ProfitMath.monthRange(month), s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(0L, rep.partners.first { it.name == "Bilal" }.remaining)
        assertEquals(2_700L, rep.partners.first { it.name == "Chacha" }.remaining)
        // cancelling a payout puts the money back and makes it due again
        assertTrue(s.repo.voidPartnerPayout(1L) is SaveResult.Success)
        assertEquals(before - 1_700, cash())
        assertTrue(issues().isEmpty())
    }

    @Test fun backupKeepsExpensesAndPayouts() = runBlocking {
        val month = twoPartnerMonth()
        s.repo.addExpense("Salary", 500, null, "x", 300L)
        s.repo.payPartner("Bilal", month, 100, null, 400L)
        val before = s.repo.exportAll()
        assertEquals(1, before.expenses.size); assertEquals(1, before.distributions.size)
        assertEquals(before, BackupCodec.decode(BackupCodec.encode(before, 1L)))
        val t = Shop()
        assertTrue(t.repo.restoreAll(before) is SaveResult.Success)
        assertEquals(before, t.repo.exportAll())
    }

    private fun errors(r: SaveResult) = (r as? SaveResult.Rejected)?.errors ?: emptyMap()
}

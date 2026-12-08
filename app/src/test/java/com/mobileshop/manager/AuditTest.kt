package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.domain.AccountType
import com.mobileshop.manager.domain.CapitalKind
import com.mobileshop.manager.domain.DateRange
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Integrity
import com.mobileshop.manager.domain.InvestmentMath
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.PartnerDeal
import com.mobileshop.manager.domain.PayKind
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.ReportBuilder
import com.mobileshop.manager.domain.ReportData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Accounting audit: every number below is worked out by hand in the comments, then checked against the
 * app's own logic. Money is whole rupees.
 */
class AuditTest {
    private val s = Shop()

    private fun at(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis
    private fun start(y: Int, m: Int): Long = ProfitMath.monthRange(at(y, m, 15)).startInclusive
    private fun ok(r: SaveResult): Long { assertTrue("expected success but got $r", r is SaveResult.Success); return (r as SaveResult.Success).id }
    private fun fields(r: SaveResult) = (r as? SaveResult.Rejected)?.errors?.keys ?: emptySet()
    private fun issues() = runBlocking { s.repo.integrityIssues() }
    private fun noIssues() = assertTrue("integrity: ${issues()}", issues().isEmpty())

    private fun data() = ReportData(s.products.rows.value, s.sales.rows.value, s.purchases.rows.value, s.parties.rows.value, s.payments.rows.value,
        s.accounts.rows.value, s.returns.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value)

    private fun cash() = Ledger.accountBalances(s.accounts.rows.value, s.payments.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.capital.rows.value, s.investorPayouts.rows.value).sumOf { it.balance }

    private var imeiSeq = 100_000_000_000_000L
    private fun nextImei() = (imeiSeq++).toString()

    private fun buy(cost: Long, at: Long, imei: String? = nextImei(), supplier: String = "", paid: Long? = null, partner: PartnerDeal? = null, qty: Int = 1, model: String = "S24") = runBlocking {
        ok(s.repo.recordPurchase(PurchaseData(null, ProductData("Samsung", model, 8, 256, "Black", imei, null, cost, cost + 10_000, qty, partner), qty, cost, supplier, "", at, "", amountPaid = paid)))
    }
    private fun productOf(purchaseId: Long) = s.purchases.rows.value.first { it.id == purchaseId }.productId!!
    private fun sell(productId: Long, price: Long, at: Long, customer: String = "Walk-in customer", paid: Long = -1, qty: Int = 1, partner: PartnerDeal? = null) = runBlocking {
        ok(s.repo.recordSale(SaleData(productId, qty, price, if (paid < 0) price * qty else paid, customer, "", null, at, "", partner)))
    }
    private fun expense(cat: String, amt: Long, at: Long) = runBlocking { ok(s.repo.addExpense(cat, amt, null, "", at)) }
    private fun partners(a: Long, b: Long, c: Long) = runBlocking {
        ok(s.repo.addInvestor("Fareed", "", a, null, at(2025, 12, 1)))
        ok(s.repo.addInvestor("Kashif", "", b, null, at(2025, 12, 1)))
        ok(s.repo.addInvestor("Asad", "", c, null, at(2025, 12, 1)))
    }
    private fun inv(name: String) = s.investors.rows.value.first { it.name == name }.id
    private fun month(y: Int, m: Int): com.mobileshop.manager.domain.InvestorMonth {
        val r = ProfitMath.monthRange(at(y, m, 15))
        val pool = ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).shopShare
        return InvestmentMath.month(r, pool, s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value)
    }
    private fun profitOf(mo: com.mobileshop.manager.domain.InvestorMonth) = mo.lines.associate { it.investor.name to it.profit }

    /* ============ 1. Partners and investors: one system, not two ============ */

    @Test fun a1_dealPartnersAndCapitalPartnersAddUpToNetProfitExactly() {
        partners(500_000, 300_000, 200_000)
        // deal partner "Zahid" gets 50% of the profit of one phone: cost 100,000 sold 140,000 -> margin 40,000, Zahid 20,000
        val p1 = buy(100_000, at(2025, 12, 5))
        sell(productOf(p1), 140_000, at(2026, 1, 10), partner = PartnerDeal("Zahid", 100_000, 50))
        // own phone: cost 200,000 sold 260,000 -> margin 60,000
        val p2 = buy(200_000, at(2025, 12, 6))
        sell(productOf(p2), 260_000, at(2026, 1, 12))
        expense("Rent", 30_000, at(2026, 1, 25))
        val r = ProfitMath.monthRange(at(2026, 1, 15))
        val rep = ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(100_000L, rep.grossProfit)          // 40,000 + 60,000
        assertEquals(70_000L, rep.netProfit)             // 100,000 - 30,000 rent
        // Zahid bears expenses in proportion to his 20,000 of the 100,000 gross: 30,000 x 20% = 6,000 -> net 14,000
        assertEquals(14_000L, rep.partners.single().netShare)
        assertEquals(56_000L, rep.shopShare)             // 70,000 - 14,000
        val mo = month(2026, 1)
        assertEquals(56_000L, mo.pool)
        assertEquals(56_000L, mo.lines.sumOf { it.profit })               // 28,000 / 16,800 / 11,200
        assertEquals(listOf(28_000L, 16_800L, 11_200L), mo.lines.map { it.profit })
        // nothing is counted twice: deal partner + capital partners = net profit
        assertEquals(rep.netProfit, rep.partners.sumOf { it.netShare } + mo.lines.sumOf { it.profit })
        noIssues()
    }

    /* ============ 2. Different investments, multiple partners ============ */

    @Test fun a2_threeDifferentInvestmentsSplitByRatio() {
        partners(400_000, 350_000, 250_000)
        val p = buy(300_000, at(2025, 12, 5)); sell(productOf(p), 500_000, at(2026, 1, 20))
        expense("Rent", 50_000, at(2026, 1, 25))
        assertEquals(mapOf("Fareed" to 60_000L, "Kashif" to 52_500L, "Asad" to 37_500L), profitOf(month(2026, 1)))
    }

    @Test fun a2_fourPartnersUnevenRatioNeverLosesARupee() {
        runBlocking {
            ok(s.repo.addInvestor("A", "", 333_333, null, at(2025, 12, 1)))
            ok(s.repo.addInvestor("B", "", 333_333, null, at(2025, 12, 1)))
            ok(s.repo.addInvestor("C", "", 333_334, null, at(2025, 12, 1)))
            ok(s.repo.addInvestor("D", "", 1, null, at(2025, 12, 1)))
        }
        val p = buy(1_000, at(2025, 12, 5)); sell(productOf(p), 1_100, at(2026, 1, 3))   // profit 100
        val mo = month(2026, 1)
        assertEquals(100L, mo.lines.sumOf { it.profit })
        assertEquals(1_000_001L, mo.totalCapital)
    }

    /* ============ 3. Rent and expenses are deducted exactly once ============ */

    @Test fun a3_expensesAreDeductedOnceEverywhere() {
        partners(500_000, 300_000, 200_000)
        val p = buy(100_000, at(2025, 12, 5)); sell(productOf(p), 220_000, at(2026, 1, 10)) // gross 120,000
        expense("Rent", 50_000, at(2026, 1, 25)); expense("Electricity", 10_000, at(2026, 1, 26))
        val r = ProfitMath.monthRange(at(2026, 1, 15))
        val rep = ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(60_000L, rep.expenseTotal)
        assertEquals(60_000L, rep.netProfit)
        assertEquals(listOf(30_000L, 18_000L, 12_000L), month(2026, 1).lines.map { it.profit })
        // Profit & Loss report shows the same net, expenses appear once as lines
        val pl = ReportBuilder.profitLoss(r, data())
        assertEquals("60000", pl.rows.first { it[0] == "Net profit" }[1])
        assertEquals(60_000L, -pl.rows.filter { it[0].startsWith("Expense:") }.sumOf { it[1].toLong() })
        // cash: 1,000,000 capital - 100,000 stock + 220,000 sale - 60,000 expenses
        assertEquals(1_060_000L, cash())
        // a cancelled expense disappears from profit and returns to cash
        val rent = s.expenses.rows.value.first { it.category == "Rent" }
        ok(runBlocking { s.repo.voidExpense(rent.id) })
        assertEquals(110_000L, ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).netProfit)
        assertEquals(1_110_000L, cash())
        noIssues()
    }

    /* ============ 4. Unsold stock is never profit ============ */

    @Test fun a4_unsoldInventoryIsNotProfit() {
        partners(1_000_000, 0, 0)
        repeat(3) { buy(100_000, at(2026, 1, 3)) }
        val r = ProfitMath.monthRange(at(2026, 1, 15))
        assertEquals(0L, ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).grossProfit)
        expense("Rent", 20_000, at(2026, 1, 25))
        val rep = ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value)
        assertEquals(-20_000L, rep.netProfit)   // a loss, not a profit, even though stock worth 300,000 is on the shelf
        val pos = ReportBuilder.business(r, data())[0]
        assertEquals("300000", pos.rows.first { it[0].startsWith("Stock at cost") }[1])
        // net assets minus capital = profit kept = -20,000 (stock is an asset, not profit)
        assertEquals("-20000", pos.rows.first { it[0].startsWith("Net assets minus") }[1])
        // selling one: only the margin is profit
        val pid = s.products.rows.value.first().id
        sell(pid, 130_000, at(2026, 1, 28))
        assertEquals(30_000L, ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).grossProfit)
        noIssues()
    }

    /* ============ 5. Closed months never change ============ */

    @Test fun a5_capitalChangesAndLaterEventsDoNotTouchClosedMonths() {
        partners(400_000, 350_000, 250_000)
        val p = buy(300_000, at(2025, 12, 5)); val sid = sell(productOf(p), 500_000, at(2026, 1, 20))
        expense("Rent", 50_000, at(2026, 1, 25))
        val janBefore = month(2026, 1)
        runBlocking {
            ok(s.repo.changeCapital(inv("Fareed"), true, 100_000, null, at(2026, 2, 3), ""))
            ok(s.repo.changeCapital(inv("Kashif"), false, 50_000, null, at(2026, 2, 4), ""))
            ok(s.repo.changeCapital(inv("Asad"), true, 200_000, null, at(2026, 2, 5), ""))
        }
        // new capital 500k / 300k / 450k = 1,250,000; February profit 100,000 (margin) - nothing else
        val p2 = buy(100_000, at(2026, 2, 6)); sell(productOf(p2), 200_000, at(2026, 2, 20))
        // March: the customer brings the January phone back
        ok(runBlocking { s.repo.returnSale(sid, 1, "defect", null, at(2026, 3, 5)) })
        assertEquals(janBefore, month(2026, 1))                       // January is untouched by everything above
        assertEquals(listOf(60_000L, 52_500L, 37_500L), month(2026, 1).lines.map { it.profit })
        // the capital changes were made DURING February, so February still uses the capital it started with: 400/350/250 -> 40,000 / 35,000 / 25,000
        assertEquals(listOf(40_000L, 35_000L, 25_000L), month(2026, 2).lines.map { it.profit })
        // March counts the new capital 500/300/450 (total 1,250,000); March itself has -100,000 (the returned January phone's margin)
        assertEquals(mapOf("Fareed" to 500_000L, "Kashif" to 300_000L, "Asad" to 450_000L), month(2026, 3).lines.associate { it.investor.name to it.capital })
        noIssues()
    }

    /* ============ 6. Paid, unpaid and payable ============ */

    @Test fun a6_profitPaidUnpaidPayable() {
        partners(400_000, 350_000, 250_000)
        val p = buy(300_000, at(2025, 12, 5)); sell(productOf(p), 500_000, at(2026, 1, 20))
        expense("Rent", 50_000, at(2026, 1, 25))
        val jan = start(2026, 1)
        val before = cash()
        ok(runBlocking { s.repo.payInvestorProfit(inv("Fareed"), jan, 60_000, null, at(2026, 2, 1)) })
        val k = ok(runBlocking { s.repo.payInvestorProfit(inv("Kashif"), jan, 20_000, null, at(2026, 2, 1)) })
        assertEquals(before - 80_000, cash())
        val lines = month(2026, 1).lines.associateBy { it.investor.name }
        assertEquals(0L, lines.getValue("Fareed").remaining)
        assertEquals(32_500L, lines.getValue("Kashif").remaining)
        assertEquals(37_500L, lines.getValue("Asad").remaining)           // unpaid is not shown as paid
        assertEquals(0L, lines.getValue("Asad").paid)
        val finished = InvestmentMath.finishedMonths(at(2026, 3, 1), s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value, s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value)
        val t = s.investors.rows.value.map { InvestmentMath.totals(it, finished, s.capital.rows.value, s.investorPayouts.rows.value) }.associateBy { it.investor.name }
        assertEquals(60_000L, t.getValue("Fareed").accumulatedProfit); assertEquals(60_000L, t.getValue("Fareed").profitPaid); assertEquals(0L, t.getValue("Fareed").profitPayable)
        assertEquals(32_500L, t.getValue("Kashif").profitPayable)
        assertEquals(400_000L, t.getValue("Fareed").currentCapital)       // capital untouched by profit payments
        // cannot pay more than is due; cancelling a payout makes the profit due again
        assertTrue(Field.AMOUNT_PAID in fields(runBlocking { s.repo.payInvestorProfit(inv("Kashif"), jan, 32_501, null, at(2026, 2, 2)) }))
        ok(runBlocking { s.repo.voidInvestorPayout(k) })
        assertEquals(52_500L, month(2026, 1).lines.first { it.investor.name == "Kashif" }.remaining)
        assertEquals(before - 60_000, cash())
        noIssues()
    }

    @Test fun a6_lossMonthSharesTheLossAndAllowsNoPayout() {
        partners(500_000, 300_000, 200_000)
        expense("Rent", 100_000, at(2026, 1, 25))
        val mo = month(2026, 1)
        assertEquals(listOf(-50_000L, -30_000L, -20_000L), mo.lines.map { it.profit })
        assertTrue(fields(runBlocking { s.repo.payInvestorProfit(inv("Fareed"), start(2026, 1), 1, null, at(2026, 2, 1)) }).isNotEmpty())
    }

    /* ============ 7. Earlier critical bugs ============ */

    @Test fun a7_walkInPaymentReversalCannotHideUnpaidMoney() {
        val p = buy(30_000, at(2026, 1, 1)); sell(productOf(p), 36_000, at(2026, 1, 2))
        val pay = s.payments.rows.value.first { it.kind == PayKind.RECEIPT }
        assertTrue(Field.AMOUNT_PAID in fields(runBlocking { s.repo.reversePayment(pay.id, "x") }))
        assertEquals(36_000L, s.sales.rows.value.single().amountPaid)
        noIssues()
    }

    @Test fun a7_imeiCannotBeRegisteredTwice() {
        val a = buy(30_000, at(2026, 1, 1), imei = "490154203237518")
        // same IMEI again, as imei1 and as imei2 of another phone
        val dup1 = runBlocking { s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y", 4, 64, "Blue", "490154203237518", null, 20_000, 25_000, 1), 1, 20_000, "", "", at(2026, 1, 2), "")) }
        val dup2 = runBlocking { s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y", 4, 64, "Blue", "356938035643809", "490154203237518", 20_000, 25_000, 1), 1, 20_000, "", "", at(2026, 1, 2), "")) }
        assertTrue(Field.IMEI1 in fields(dup1)); assertTrue(Field.IMEI2 in fields(dup2))
        // and a sold phone's IMEI is still taken
        sell(productOf(a), 36_000, at(2026, 1, 3))
        assertTrue(Field.IMEI1 in fields(runBlocking { s.repo.recordPurchase(PurchaseData(null, ProductData("X", "Y", 4, 64, "Blue", "490154203237518", null, 1, 2, 1), 1, 1, "", "", at(2026, 1, 4), "")) }))
        assertEquals(1, s.products.rows.value.size)
    }

    @Test fun a7_costAndStockCannotBeEditedAwayFromThePurchase() {
        val pu = buy(30_000, at(2026, 1, 1)); val pid = productOf(pu)
        val p = s.products.rows.value.first()
        val base = ProductData(p.brand, p.model, p.ramGb, p.storageGb, p.colour, p.imei1, null, p.purchasePrice, p.sellingPrice, p.quantity)
        assertTrue(Field.PURCHASE_PRICE in fields(runBlocking { s.repo.updateProduct(pid, base.copy(purchasePrice = 1)) }))
        assertTrue(Field.QUANTITY in fields(runBlocking { s.repo.updateProduct(pid, base.copy(quantity = 5)) }))
        ok(runBlocking { s.repo.updateProduct(pid, base.copy(sellingPrice = 99_000)) })   // selling price may change
        sell(pid, 99_000, at(2026, 1, 3))
        assertEquals(69_000L, s.sales.rows.value.single().let { it.unitPrice - it.unitCost })
        noIssues()
    }

    @Test fun a7_cancelPurchaseThenEnterItAgainWithTheRightCost() {
        val pu = buy(30_000, at(2026, 1, 1), imei = "490154203237518", supplier = "Haji", paid = 10_000)
        assertEquals(-10_000L, cash())
        ok(runBlocking { s.repo.voidPurchase(pu) })
        assertEquals(0L, cash()); assertEquals(0, s.products.rows.value.size)
        val again = buy(32_000, at(2026, 1, 2), imei = "490154203237518", supplier = "Haji", paid = 32_000)   // same IMEI is allowed again
        assertEquals(1, s.products.rows.value.size)
        assertEquals(32_000L, s.products.rows.value.single().purchasePrice)
        assertEquals(-32_000L, cash())
        assertTrue(again != pu)
        noIssues()
    }

    @Test fun a7_cannotCancelPurchaseOfSoldStock_bulkStockCountedProperly() {
        val pu = buy(1_000, at(2026, 1, 1), imei = null, qty = 10)
        val pid = productOf(pu)
        sell(pid, 1_500, at(2026, 1, 2), qty = 4)
        assertTrue(fields(runBlocking { s.repo.voidPurchase(pu) }).isNotEmpty())   // only 6 left, 10 were bought
        noIssues()
    }

    @Test fun a7_deletedProductNeverLeavesPhantomStockAndOldSalesStillCancel() {
        val pu = buy(30_000, at(2026, 1, 1)); val pid = productOf(pu)
        val sid = sell(pid, 36_000, at(2026, 1, 2))
        assertTrue(fields(runBlocking { s.repo.deleteProduct(pid) }).isNotEmpty())    // live sale blocks the delete
        ok(runBlocking { s.repo.voidSale(sid) })
        assertEquals(1, s.products.rows.value.single().quantity)                     // stock restored by the cancel
        // legacy data: a sale whose product row is already gone can still be cancelled safely
        val sid2 = sell(pid, 36_000, at(2026, 1, 3))
        s.sales.rows.value = s.sales.rows.value.map { if (it.id == sid2) it.copy(productId = null) else it }
        s.products.rows.value = emptyList()
        ok(runBlocking { s.repo.voidSale(sid2) })
        assertEquals(0, s.products.rows.value.size)                                   // no phantom stock appeared
    }

    @Test fun a7_integrityCatchesStockThatNoLongerMatchesHistory() {
        val pu = buy(30_000, at(2026, 1, 1)); val pid = productOf(pu)
        s.products.rows.value = s.products.rows.value.map { it.copy(quantity = 3) }   // simulate corrupted stock
        assertTrue(issues().any { it.message.contains("stock", ignoreCase = true) || it.where.contains("stock", ignoreCase = true) || it.where.isNotEmpty() })
        assertTrue(issues().isNotEmpty())
        assertTrue(pid > 0)
    }

    /* ============ 5b. Returns are dated by when the goods came back ============ */

    @Test fun b1_returnReducesTheMonthItHappensIn() {
        val pu = buy(100_000, at(2025, 12, 1)); val sid = sell(productOf(pu), 150_000, at(2026, 1, 10))
        val jan = ProfitMath.monthRange(at(2026, 1, 15)); val mar = ProfitMath.monthRange(at(2026, 3, 15))
        ok(runBlocking { s.repo.returnSale(sid, 1, "", null, at(2026, 3, 5)) })
        fun gp(r: DateRange) = ProfitMath.month(r, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).grossProfit
        assertEquals(50_000L, gp(jan)); assertEquals(-50_000L, gp(mar))
        assertEquals(0L, gp(jan) + gp(mar))        // over time the sale and its return cancel out
        noIssues()
    }

    /* ============ 8. Opening balances and several accounts ============ */

    @Test fun c1_openingBalancesAndMultipleAccounts() {
        val bank = ok(runBlocking { s.repo.addAccount("HBL Bank", AccountType.BANK, 200_000) })
        val cashId = ok(runBlocking { s.repo.addAccount("Drawer", AccountType.CASH, 50_000) })
        assertTrue(fields(runBlocking { s.repo.addAccount("hbl bank", AccountType.BANK, 0) }).isNotEmpty())   // duplicate name
        assertEquals(250_000L, cash())
        // sale received into the bank, supplier paid from the drawer, expense from the bank
        val pu = runBlocking { ok(s.repo.recordPurchase(PurchaseData(null, ProductData("Samsung", "S24", 8, 256, "Black", nextImei(), null, 30_000, 40_000, 1), 1, 30_000, "", "", at(2026, 1, 1), "", accountId = cashId))) }
        runBlocking { ok(s.repo.recordSale(SaleData(productOf(pu), 1, 36_000, 36_000, "Walk-in customer", "", null, at(2026, 1, 2), "", accountId = bank))) }
        runBlocking { ok(s.repo.addExpense("Rent", 5_000, bank, "", at(2026, 1, 3))) }
        val bal = Ledger.accountBalances(s.accounts.rows.value, s.payments.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.capital.rows.value, s.investorPayouts.rows.value).associate { it.account.name to it.balance }
        assertEquals(20_000L, bal.getValue("Drawer"))        // 50,000 - 30,000
        assertEquals(231_000L, bal.getValue("HBL Bank"))     // 200,000 + 36,000 - 5,000
        assertEquals(251_000L, bal.values.sum())
        // fixing an opening balance changes only that account
        ok(runBlocking { s.repo.setAccountOpening(bank, 100_000) })
        assertEquals(151_000L, cash())
        // customer and supplier opening balances flow into the ledgers
        runBlocking { ok(s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y", 4, 64, "Blue", nextImei(), null, 10_000, 12_000, 1), 1, 10_000, "Haji", "", at(2026, 1, 4), "", amountPaid = 4_000))) }
        val haji = s.parties.rows.value.first { it.name == "Haji" }
        ok(runBlocking { s.repo.setPartyOpening(haji.id, 7_000) })
        assertEquals(13_000L, Ledger.supplierBalance(s.parties.rows.value.first { it.name == "Haji" }, s.purchases.rows.value, s.payments.rows.value))  // 7,000 + 10,000 - 4,000
        noIssues()
    }

    /* ============ 10. Backup keeps every number ============ */

    @Test fun d1_backupRoundTripKeepsAllFinancialNumbers() {
        partners(400_000, 350_000, 250_000)
        val p = buy(300_000, at(2025, 12, 5)); val sid = sell(productOf(p), 500_000, at(2026, 1, 20), customer = "Ali", paid = 300_000)
        expense("Rent", 50_000, at(2026, 1, 25))
        ok(runBlocking { s.repo.payInvestorProfit(inv("Fareed"), start(2026, 1), 10_000, null, at(2026, 2, 1)) })
        ok(runBlocking { s.repo.returnSale(sid, 1, "", null, at(2026, 2, 10)) })
        val before = Triple(cash(), month(2026, 1).lines.map { it.profit to it.paid }, month(2026, 2).pool)
        val file = runBlocking { s.repo.exportAll() }
        val t = Shop()
        ok(runBlocking { t.repo.restoreAll(BackupCodec.decode(BackupCodec.encode(file, 1L))) })
        val cash2 = Ledger.accountBalances(t.accounts.rows.value, t.payments.rows.value, t.expenses.rows.value, t.distributions.rows.value, t.capital.rows.value, t.investorPayouts.rows.value).sumOf { it.balance }
        assertEquals(before.first, cash2)
        assertTrue(runBlocking { t.repo.integrityIssues() }.isEmpty())
        assertEquals(file, runBlocking { t.repo.exportAll() })
    }

    /* ============ The big one: every module together, books must reconcile to zero ============ */

    @Test fun e1_fullShopMonthReconcilesToZeroUnexplained() {
        val bank = ok(runBlocking { s.repo.addAccount("HBL Bank", AccountType.BANK, 100_000) })
        partners(400_000, 350_000, 250_000)
        // customer and supplier were already carrying balances when the app started
        val a = buy(300_000, at(2025, 12, 5), supplier = "Haji", paid = 250_000)
        ok(runBlocking { s.repo.setPartyOpening(s.parties.rows.value.first { it.name == "Haji" }.id, 5_000) })
        val b = buy(100_000, at(2026, 1, 2), partner = null)
        val bulk = buy(500, at(2026, 1, 3), imei = null, qty = 20, model = "Cover")
        runBlocking { ok(s.repo.recordPurchase(PurchaseData(productOf(bulk), null, 10, 800, "", "", at(2026, 1, 4), ""))) }   // weighted-average restock
        // sales: part-paid to a named customer into the bank, a walk-in, a deal-partner sale, bulk sale
        val s1 = runBlocking { ok(s.repo.recordSale(SaleData(productOf(a), 1, 500_000, 350_000, "Ali", "0311", null, at(2026, 1, 10), "", null, accountId = bank))) }
        sell(productOf(b), 140_000, at(2026, 1, 12), partner = PartnerDeal("Zahid", 100_000, 40))
        sell(productOf(bulk), 900, at(2026, 1, 15), qty = 12)
        ok(runBlocking { s.repo.receivePayment(s1, 50_000, null, "CASH", "", "", at(2026, 1, 20)) })
        expense("Rent", 50_000, at(2026, 1, 25)); expense("Electricity", 8_000, at(2026, 1, 26))
        val x = expense("Mistake", 99_000, at(2026, 1, 27)); ok(runBlocking { s.repo.voidExpense(x) })
        // returns of a few covers in February
        val coverSale = s.sales.rows.value.first { it.itemLabel.contains("Cover") }.id
        ok(runBlocking { s.repo.returnSale(coverSale, 3, "", null, at(2026, 2, 3)) })
        // a cancelled wrong purchase
        val wrong = buy(77_000, at(2026, 2, 4)); ok(runBlocking { s.repo.voidPurchase(wrong) })
        // pay partners
        ok(runBlocking { s.repo.payInvestorProfit(inv("Fareed"), start(2026, 1), 10_000, null, at(2026, 2, 6)) })
        ok(runBlocking { s.repo.payPartner("Zahid", start(2026, 1), 1_000, null, at(2026, 2, 6)) })
        ok(runBlocking { s.repo.changeCapital(inv("Kashif"), false, 25_000, bank, at(2026, 2, 7), "") })
        val rec = ReportBuilder.reconciliation(data())
        val netAssets = cash() + ReportBuilder.stockValue(data()) + Ledger.totalReceivable(s.parties.rows.value, s.sales.rows.value, s.payments.rows.value) - Ledger.totalPayable(s.parties.rows.value, s.purchases.rows.value, s.payments.rows.value)
        assertEquals(rec.expected, netAssets)
        noIssues()
    }

    /** Average cost of bulk items is kept in whole rupees, so stock value can differ from purchases by a few rupees. */
    @Test fun e2_averageCostRoundingStaysWithinOneRupeePerUnit() {
        val bulk = buy(500, at(2026, 1, 3), imei = null, qty = 20, model = "Cover")
        runBlocking { ok(s.repo.recordPurchase(PurchaseData(productOf(bulk), null, 10, 700, "", "", at(2026, 1, 4), ""))) }   // average 566.67
        val pid = productOf(bulk)
        sell(pid, 900, at(2026, 1, 15), qty = 12)
        val rec = ReportBuilder.reconciliation(data())
        val netAssets = cash() + ReportBuilder.stockValue(data())
        val diff = Math.abs(netAssets - rec.expected)
        assertTrue("rounding difference $diff", diff <= 30)
        noIssues()
    }
}

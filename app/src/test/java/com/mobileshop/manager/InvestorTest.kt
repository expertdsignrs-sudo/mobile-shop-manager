package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.InvestmentMath
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Capital partners, monthly profit sharing, audit fixes (purchase cancel, stock lock, walk-in reversal). */
class InvestorTest {
    private val s = Shop()

    private fun at(y: Int, m: Int, d: Int): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis

    private fun id(r: SaveResult) = (r as SaveResult.Success).id
    private fun errors(r: SaveResult) = (r as? SaveResult.Rejected)?.errors ?: emptyMap()
    private fun issues() = runBlocking { s.repo.integrityIssues() }
    private fun cash() = Ledger.accountBalances(
        s.accounts.rows.value, s.payments.rows.value, s.expenses.rows.value, s.distributions.rows.value,
        s.capital.rows.value, s.investorPayouts.rows.value
    ).sumOf { it.balance }

    private fun phone(imei: String, cost: Long) = ProductData("Samsung", "S24", 8, 256, "Black", imei, null, cost, cost + 1, 1)

    private fun buy(imei: String, cost: Long, at: Long, supplier: String = "", paid: Long? = null) = runBlocking {
        s.repo.recordPurchase(PurchaseData(null, phone(imei, cost), 1, cost, supplier, "", at, "", amountPaid = paid))
    }

    private fun threePartners() = runBlocking {
        s.repo.addInvestor("Fareed", "0300", 400_000, null, at(2025, 12, 1))
        s.repo.addInvestor("Kashif", "0301", 350_000, null, at(2025, 12, 1))
        s.repo.addInvestor("Asad", "0302", 250_000, null, at(2025, 12, 1))
    }

    /** January: sold a phone bought for 300,000 at 500,000 -> gross profit 200,000; rent 50,000. */
    private fun januaryMakes150k(): Long = runBlocking {
        threePartners()
        val pid = s.purchases.rows.value.let { buy("490154203237518", 300_000, at(2025, 12, 5)); s.purchases.rows.value.last().productId!! }
        assertTrue(s.repo.recordSale(SaleData(pid, 1, 500_000, 500_000, "Walk-in customer", "", null, at(2026, 1, 20), "")) is SaveResult.Success)
        assertTrue(s.repo.addExpense("Rent", 50_000, null, "", at(2026, 1, 25)) is SaveResult.Success)
        ProfitMath.monthRange(at(2026, 1, 15)).startInclusive
    }

    private fun januaryLines(): List<Pair<String, Long>> {
        val month = januaryMakes150k()
        val inv = InvestmentMath.month(
            ProfitMath.monthRange(month),
            ProfitMath.month(ProfitMath.monthRange(month), s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value).shopShare,
            s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value
        )
        return inv.lines.map { it.investor.name to it.profit }
    }

    @Test fun userExampleSplits150kBy40_35_25() {
        val lines = januaryLines().toMap()
        assertEquals(60_000L, lines["Fareed"])
        assertEquals(52_500L, lines["Kashif"])
        assertEquals(37_500L, lines["Asad"])
        assertEquals(1_000_000L, InvestmentMath.totalCapital(s.capital.rows.value))
        assertTrue(issues().isEmpty())
    }

    @Test fun capitalChangeMidMonthOnlyAffectsNextMonth() = runBlocking {
        val jan = januaryMakes150k()
        val fareed = s.investors.rows.value.first { it.name == "Fareed" }.id
        val kashif = s.investors.rows.value.first { it.name == "Kashif" }.id
        val asad = s.investors.rows.value.first { it.name == "Asad" }.id
        assertTrue(s.repo.changeCapital(fareed, true, 100_000, null, at(2026, 1, 28), "") is SaveResult.Success)
        assertTrue(s.repo.changeCapital(kashif, false, 50_000, null, at(2026, 1, 29), "") is SaveResult.Success)
        assertTrue(s.repo.changeCapital(asad, true, 200_000, null, at(2026, 1, 30), "") is SaveResult.Success)
        val pool = 150_000L
        val janAfter = InvestmentMath.month(ProfitMath.monthRange(jan), pool, s.investors.rows.value, s.capital.rows.value, emptyList())
        assertEquals(listOf(60_000L, 52_500L, 37_500L), janAfter.lines.map { it.profit })
        val feb = InvestmentMath.month(ProfitMath.monthRange(at(2026, 2, 10)), pool, s.investors.rows.value, s.capital.rows.value, emptyList())
        assertEquals(1_250_000L, feb.totalCapital)
        assertEquals(500_000L, feb.lines.first { it.investor.id == fareed }.capital)
        assertEquals(300_000L, feb.lines.first { it.investor.id == kashif }.capital)
        assertEquals(450_000L, feb.lines.first { it.investor.id == asad }.capital)
        assertEquals(pool, feb.lines.sumOf { it.profit })
        assertTrue(issues().isEmpty())
    }

    @Test fun accumulatedProfitCoversFinishedMonthsOnly() = runBlocking {
        januaryMakes150k()
        val now = at(2026, 3, 10)
        val months = InvestmentMath.finishedMonths(now, s.sales.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.returns.rows.value, s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value)
        // Dec 2025 (no sales yet), Jan, Feb 2026 are finished; March is still running
        assertEquals(3, months.size)
        val fareed = s.investors.rows.value.first { it.name == "Fareed" }
        val tot = InvestmentMath.totals(fareed, months, s.capital.rows.value, s.investorPayouts.rows.value)
        assertEquals(60_000L, tot.accumulatedProfit)
        assertEquals(60_000L, tot.profitPayable)
        assertEquals(400_000L, tot.currentCapital)
        assertEquals(400_000L, tot.initialInvestment)
    }

    @Test fun sharesAlwaysAddUpExactly() {
        val m = InvestmentMath.split(100, listOf(1L to 1L, 2L to 1L, 3L to 1L))
        assertEquals(100L, m.values.sum())
        assertEquals(100L, InvestmentMath.split(100, listOf(1L to 333L, 2L to 333L, 3L to 334L)).values.sum())
        assertEquals(0L, InvestmentMath.split(100, listOf(1L to 0L)).values.sum())
    }

    @Test fun capitalMovesCashAndWithdrawalLimited() = runBlocking {
        threePartners()
        assertEquals(1_000_000L, cash())
        val fareed = s.investors.rows.value.first { it.name == "Fareed" }.id
        assertTrue(Field.PARTNER_CAPITAL in errors(s.repo.changeCapital(fareed, false, 400_001, null, at(2026, 1, 2), "")))
        assertTrue(s.repo.changeCapital(fareed, false, 100_000, null, at(2026, 1, 2), "") is SaveResult.Success)
        assertEquals(900_000L, cash())
        assertEquals(300_000L, InvestmentMath.currentCapital(fareed, s.capital.rows.value))
        assertTrue(Field.PARTNER_NAME in errors(s.repo.addInvestor("Fareed", "", 5, null, 1L)))
        assertTrue(issues().isEmpty())
    }

    @Test fun profitPayoutIsLimitedAndSeparateFromCapital() = runBlocking {
        val jan = januaryMakes150k()
        val fareed = s.investors.rows.value.first { it.name == "Fareed" }.id
        val cashBefore = cash()
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.payInvestorProfit(fareed, jan, 60_001, null, at(2026, 2, 1))))
        val r = s.repo.payInvestorProfit(fareed, jan, 40_000, null, at(2026, 2, 1))
        assertTrue(r is SaveResult.Success)
        assertEquals(cashBefore - 40_000, cash())
        assertEquals(400_000L, InvestmentMath.currentCapital(fareed, s.capital.rows.value))
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.payInvestorProfit(fareed, jan, 20_001, null, at(2026, 2, 1))))
        assertTrue(s.repo.payInvestorProfit(fareed, jan, 20_000, null, at(2026, 2, 1)) is SaveResult.Success)
        assertTrue(s.repo.voidInvestorPayout(id(r)) is SaveResult.Success)
        assertEquals(cashBefore - 20_000, cash())
        assertTrue(s.repo.voidInvestorPayout(id(r)) is SaveResult.Rejected)
        assertTrue(issues().isEmpty())
    }

    @Test fun voidingCapitalEntryCannotLeaveNegativeCapital() = runBlocking {
        threePartners()
        val fareed = s.investors.rows.value.first { it.name == "Fareed" }.id
        s.repo.changeCapital(fareed, false, 100_000, null, at(2026, 1, 2), "")
        val first = s.capital.rows.value.first { it.investorId == fareed }
        assertTrue(s.repo.voidCapitalEntry(first.id) is SaveResult.Rejected)
    }

    @Test fun shopProfileSavesAndRequiresName() = runBlocking {
        val p = ShopProfile(1, "  Al Noor Mobiles ", "Ali", "Main Bazar", "0300", "0300", "", "Thanks", null)
        assertTrue(Field.PARTNER_NAME in errors(s.repo.saveShopProfile(p.copy(name = " "))))
        assertTrue(s.repo.saveShopProfile(p) is SaveResult.Success)
        assertEquals("Al Noor Mobiles", s.shopProfile.row.value?.name)
    }

    @Test fun cancelPurchaseRemovesStockAndReversesPayment() = runBlocking {
        val pur = id(buy("490154203237518", 30_000, 100L, supplier = "Haji", paid = 10_000))
        assertEquals(-10_000L, cash())
        assertTrue(s.repo.voidPurchase(pur) is SaveResult.Success)
        assertEquals(0L, cash())
        assertEquals(0, s.products.rows.value.size) // the stock record is removed, so the IMEI can be entered again correctly
        val party = s.parties.rows.value.first { it.name == "Haji" }
        assertEquals(0L, Ledger.supplierBalance(party, s.purchases.rows.value, s.payments.rows.value))
        assertTrue(s.repo.voidPurchase(pur) is SaveResult.Rejected)
        assertTrue(issues().isEmpty())
    }

    @Test fun cannotCancelPurchaseOnceSold() = runBlocking {
        val pur = id(buy("490154203237518", 30_000, 100L))
        val pid = s.purchases.rows.value.first().productId!!
        s.repo.recordSale(SaleData(pid, 1, 36_000, 36_000, "Walk-in customer", "", null, 200L, ""))
        assertTrue(s.repo.voidPurchase(pur) is SaveResult.Rejected)
    }

    @Test fun walkInPaymentCannotBeReversedIntoUnpaid() = runBlocking {
        buy("490154203237518", 30_000, 100L)
        val pid = s.purchases.rows.value.first().productId!!
        s.repo.recordSale(SaleData(pid, 1, 36_000, 36_000, "Walk-in customer", "", null, 200L, ""))
        val pay = s.payments.rows.value.first { it.saleId != null }
        assertTrue(Field.AMOUNT_PAID in errors(s.repo.reversePayment(pay.id, "oops")))
        assertTrue(issues().isEmpty())
    }

    @Test fun stockOfBoughtItemCannotBeEditedOrItemDeleted() = runBlocking {
        buy("490154203237518", 30_000, 100L)
        val p = s.products.rows.value.first()
        val edit = ProductData(p.brand, p.model, p.ramGb, p.storageGb, p.colour, p.imei1, null, p.purchasePrice, p.sellingPrice + 500, 5)
        assertTrue(Field.QUANTITY in errors(s.repo.updateProduct(p.id, edit)))
        assertTrue(s.repo.updateProduct(p.id, edit.copy(quantity = p.quantity)) is SaveResult.Success)
        assertTrue(s.repo.deleteProduct(p.id) is SaveResult.Rejected)
        assertTrue(s.products.rows.value.isNotEmpty())
    }

    @Test fun backupRoundTripKeepsPartnersAndShopDetails() = runBlocking {
        januaryMakes150k()
        s.repo.saveShopProfile(ShopProfile(1, "Al Noor", "Ali", "Bazar", "0300", "0300", "123", "Thanks", null))
        val fareed = s.investors.rows.value.first().id
        s.repo.payInvestorProfit(fareed, ProfitMath.monthRange(at(2026, 1, 15)).startInclusive, 1_000, null, at(2026, 2, 1))
        val before = s.repo.exportAll()
        assertEquals(before, BackupCodec.decode(BackupCodec.encode(before, 1L)))
        val cashBefore = cash()
        assertTrue(s.repo.restoreAll(before) is SaveResult.Success)
        assertEquals(cashBefore, cash())
        assertEquals(3, s.investors.rows.value.size)
        assertEquals("Al Noor", s.shopProfile.row.value?.name)
        assertNull(s.shopProfile.row.value?.logoFile)
        assertTrue(issues().isEmpty())
    }
}

package com.mobileshop.manager

import com.mobileshop.manager.domain.DateRange
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.ReportBuilder
import com.mobileshop.manager.domain.ReportData
import com.mobileshop.manager.domain.ReportKind
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.util.XlsxWriter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.zip.ZipInputStream

class ExportTest {
    private val s = Shop()
    private fun at(y: Int, m: Int, d: Int): Long = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis

    private fun data() = runBlocking {
        ReportData(s.products.rows.value, s.sales.rows.value, s.purchases.rows.value, s.parties.rows.value, s.payments.rows.value, s.accounts.rows.value,
            s.returns.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.investors.rows.value, s.capital.rows.value, s.investorPayouts.rows.value)
    }

    private fun seed() = runBlocking {
        s.repo.addInvestor("Fareed", "", 400_000, null, at(2025, 12, 1))
        s.repo.addInvestor("Kashif", "", 350_000, null, at(2025, 12, 1))
        s.repo.addInvestor("Asad", "", 250_000, null, at(2025, 12, 1))
        s.repo.recordPurchase(PurchaseData(null, ProductData("Samsung", "S24", 8, 256, "Black", "490154203237518", null, 300_000, 500_000, 1), 1, 300_000, "", "", at(2025, 12, 5), ""))
        val pid = s.purchases.rows.value.last().productId!!
        s.repo.recordSale(SaleData(pid, 1, 500_000, 500_000, "Walk-in customer", "", null, at(2026, 1, 20), ""))
        s.repo.addExpense("Rent", 50_000, null, "", at(2026, 1, 25))
    }

    private val jan = DateRange(at(2026, 1, 1) - 12 * 3600_000L, at(2026, 2, 1) - 12 * 3600_000L)

    @Test fun everyReportBuildsAndRowsMatchHeaders() {
        seed()
        for (k in ReportKind.values()) {
            for (t in ReportBuilder.build(k, jan, data())) {
                assertTrue("${k.name} header", t.headers.isNotEmpty())
                t.rows.forEach { assertTrue("${k.name} ${t.title}", t.headers.size == it.size) }
                t.total?.let { assertTrue("${k.name} total", t.headers.size == it.size) }
            }
        }
    }

    @Test fun profitAndLossAndPartnerReportsAgreeWithTheExample() {
        seed()
        val pl = ReportBuilder.profitLoss(jan, data())
        assertEquals("200000", pl.rows.first { it[0] == "Gross profit" }[1])
        assertEquals("150000", pl.rows.first { it[0] == "Net profit" }[1])
        val pp = ReportBuilder.partnerProfit(jan, data())[0].rows.filter { it[0].startsWith("January") }
        assertEquals(listOf("60000", "52500", "37500"), pp.map { it[7] })
    }

    @Test fun cashFlowKeepsCapitalAndProfitSeparate() {
        seed()
        val dec = DateRange(at(2025, 12, 1) - 12 * 3600_000L, at(2026, 1, 1) - 12 * 3600_000L)
        val cf = ReportBuilder.cashFlow(dec, data())
        assertEquals("1000000", cf.rows.first { it[1] == "Capital invested by partners" }[2])
        assertEquals("300000", cf.rows.first { it[1] == "Paid to suppliers" }[2])
        assertEquals("700000", cf.total!![2])
    }

    @Test fun financialPositionShowsStockAsAssetNotProfit() {
        seed()
        val t = ReportBuilder.business(jan, data())[0]
        // cash 1,000,000 - 300,000 + 500,000 - 50,000 = 1,150,000; no stock left; net assets - capital = profit kept 150,000
        assertEquals("1150000", t.rows.first { it[0] == "Cash and bank balances" }[1])
        assertEquals("150000", t.rows.first { it[0].startsWith("Net assets minus") }[1])
    }

    @Test fun xlsxIsAValidZipWithOneSheetPerTable() {
        seed()
        val tables = ReportBuilder.build(ReportKind.BUSINESS, jan, data())
        val bytes = XlsxWriter.write(tables, "Al <Noor> & Sons")
        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { z -> generateSequence { z.nextEntry }.forEach { names += it.name } }
        assertTrue("xl/workbook.xml" in names)
        assertEquals(tables.size, names.count { it.startsWith("xl/worksheets/sheet") })
        java.io.File("/tmp/verify/sample.xlsx").takeIf { it.parentFile.exists() }?.writeBytes(bytes)
    }

    @Test fun invoiceMatchesLedgerForAPartPaidMultiItemSale() = runBlocking {
        s.repo.recordPurchase(PurchaseData(null, ProductData("Samsung", "A15", 8, 128, "Black", "490154203237518", null, 30_000, 36_000, 1), 1, 30_000, "", "", 100L, ""))
        s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y20", 4, 64, "Blue", "356938035643809", null, 20_000, 25_000, 1), 1, 20_000, "", "", 100L, ""))
        val ids = s.purchases.rows.value.map { it.productId!! }
        val lines = ids.map { com.mobileshop.manager.domain.SaleData(it, 1, if (it == ids[0]) 36_000 else 25_000, 0, "Ali Raza", "0300", null, 200L, "") }
        assertTrue(s.repo.recordInvoice(lines, 41_000L) is com.mobileshop.manager.domain.SaveResult.Success)
        val sale = s.sales.rows.value.first()
        val inv = com.mobileshop.manager.domain.InvoiceBuilder.forSale(sale, s.sales.rows.value, s.payments.rows.value, s.parties.rows.value)
        assertEquals(2, inv.lines.size)
        assertEquals(61_000L, inv.total)
        assertEquals(41_000L, inv.paid)
        assertEquals(20_000L, inv.due)
        assertEquals(20_000L, inv.ledgerBalance)
        assertTrue(inv.number.startsWith("INV-"))
    }
}

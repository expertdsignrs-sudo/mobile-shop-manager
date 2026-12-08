import com.mobileshop.manager.data.*
import com.mobileshop.manager.domain.*
import com.mobileshop.manager.pdf.PdfWriter
import com.mobileshop.manager.util.XlsxWriter
import java.io.File
import java.util.Calendar

/** Builds an invoice and the 12 reports from a realistic scenario and writes JSON "drawings" + the xlsx files. */
fun main(args: Array<String>) {
    val out = File(args[0]).also { it.mkdirs() }
    fun at(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis
    val shop = ShopProfile(1, "Mobile Zone Arifwala", "Ghulam Fareed", "Main Bazar, Arifwala", "0300-1234567", "0300-1234567", "1234567-8",
        "Goods once sold can be returned within 3 days with the box and receipt. Warranty is given by the manufacturer only.", "shop_logo.png")
    val inv = Invoice("INV-00012", at(2026, 1, 20), "Ali Raza", "0311-5550000",
        listOf(InvoiceLine("Samsung Galaxy A15 · 8/128 GB · Black", "490154203237518", 1, 36_000, 36_000),
            InvoiceLine("Vivo Y20 · 4/64 GB · Blue with a very long description to test cutting", "356938035643809", 1, 25_000, 25_000),
            InvoiceLine("Itel back cover", "", 3, 800, 2_400)),
        63_400, 40_000, 23_400, 23_400, false)
    File(out, "invoice.json").writeBytes(PdfWriter.invoicePdf(shop, inv, android.graphics.Bitmap(300, 200)))
    File(out, "invoice_nologo_nofooter.json").writeBytes(PdfWriter.invoicePdf(null, inv.copy(ledgerBalance = null), null))

    // the same scenario the unit tests use: 3 partners 400/350/250 lakh-style, a 500k sale, rent
    val s = ReportScenario.build()
    val tables = ReportKind.values().flatMap { ReportBuilder.build(it, DateRange(at(2026, 1, 1) - 43_200_000L, at(2026, 2, 1) - 43_200_000L), s) }
    File(out, "report.json").writeBytes(PdfWriter.reportPdf(shop, "Complete business financial report", "01 Jan 2026 to 31 Jan 2026", tables))
    File(out, "report.xlsx").writeBytes(XlsxWriter.write(tables, "Mobile Zone Arifwala - all reports - Jan 2026"))
    for (k in ReportKind.values()) File(out, "r_${k.name}.xlsx").writeBytes(XlsxWriter.write(ReportBuilder.build(k, DateRange(at(2026, 1, 1) - 43_200_000L, at(2026, 2, 1) - 43_200_000L), s), k.label))
    println("expected_cash=" + Ledger.accountBalances(s.accounts, s.payments, s.expenses, s.distributions, s.capital, s.investorPayouts).sumOf { it.balance })
}

object ReportScenario {
    fun build(): ReportData {
        fun at(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis
        val acc = listOf(Account(1, "Cash", "CASH", 0, 0), Account(2, "HBL Bank", "BANK", 100_000, 0))
        val inv = listOf(Investor(1, "Fareed", "", 0), Investor(2, "Kashif", "", 0), Investor(3, "Asad", "", 0))
        val cap = listOf(
            CapitalEntry(1, 1, "INVEST", 400_000, 1, at(2025, 12, 1), "Initial investment", 0, false, null),
            CapitalEntry(2, 2, "INVEST", 350_000, 1, at(2025, 12, 1), "Initial investment", 0, false, null),
            CapitalEntry(3, 3, "INVEST", 250_000, 1, at(2025, 12, 1), "Initial investment", 0, false, null))
        val prod = listOf(Product(1, "Samsung", "S24", 8, 256, "Black", "490154203237518", null, 300_000, 500_000, 0, 0, 0),
            Product(2, "Vivo", "Y20", 4, 64, "Blue", "356938035643809", null, 20_000, 25_000, 1, 0, 0))
        val pur = listOf(
            Purchase(1, 1, "Samsung S24", "490154203237518", null, "Haji Traders", "0300", 1, 300_000, at(2025, 12, 5), "", 0, partyId = 1, amountPaid = 300_000),
            Purchase(2, 2, "Vivo Y20", "356938035643809", null, "Haji Traders", "0300", 1, 20_000, at(2026, 1, 8), "", 0, partyId = 1, amountPaid = 5_000))
        val sale = listOf(Sale(1, 1, "Samsung S24", "490154203237518", null, "Ali Raza", "0311", 1, 300_000, 500_000, 400_000, at(2026, 1, 20), "", false, null, 0, partyId = 2))
        val parties = listOf(Party(1, "SUPPLIER", "Haji Traders", "0300", 0, 0), Party(2, "CUSTOMER", "Ali Raza", "0311", 0, 0))
        val pay = listOf(
            Payment(1, "PAYOUT", 300_000, null, 1, 1, 1, "CASH", "", "", at(2025, 12, 5), 0),
            Payment(2, "PAYOUT", 5_000, null, 2, 1, 2, "BANK", "", "", at(2026, 1, 8), 0),
            Payment(3, "RECEIPT", 400_000, 1, null, 2, 2, "BANK", "", "", at(2026, 1, 20), 0))
        val exp = listOf(Expense(1, "Rent", 50_000, 1, "", at(2026, 1, 25), 0))
        val payout = listOf(InvestorPayout(1, 1, ProfitMath.monthRange(at(2026, 1, 15)).startInclusive, 20_000, 1, at(2026, 2, 1), 0, false, null))
        return ReportData(prod, sale, pur, parties, pay, acc, emptyList(), exp, emptyList(), inv, cap, payout)
    }
}

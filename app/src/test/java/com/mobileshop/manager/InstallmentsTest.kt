package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Installments
import com.mobileshop.manager.domain.PlanData
import com.mobileshop.manager.domain.PlanState
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.Reminder
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class InstallmentsTest {
    private val utc = TimeZone.getTimeZone("UTC")

    /** Noon UTC on the given day, so the day is the same in every time zone used by the rules. */
    private fun day(y: Int, m: Int, d: Int): Long =
        Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, 12, 0, 0) }.timeInMillis

    private fun status(collected: Long, now: Long, cancelled: Boolean = false) =
        Installments.status(40_000, 4, day(2027, 1, 10), 10_000, collected, now, cancelled, utc)

    @Test fun scheduleSplitsEvenlyAndLastTakesTheRemainder() {
        val s = Installments.schedule(10_000, 3, day(2027, 1, 10), utc)
        assertEquals(listOf(3_333L, 3_333L, 3_334L), s.map { it.amount })
        assertEquals(10_000L, s.sumOf { it.amount })
        assertEquals(listOf(1, 2, 3), s.map { it.number })
    }

    @Test fun scheduleMovesByWholeMonthsWithoutDrifting() {
        val s = Installments.schedule(12_000, 3, day(2027, 1, 31), utc)
        assertEquals(day(2027, 1, 31), s[0].dueAt)
        assertEquals(day(2027, 2, 28), s[1].dueAt)
        assertEquals(day(2027, 3, 31), s[2].dueAt)
    }

    @Test fun scheduleIsEmptyForNonsense() {
        assertTrue(Installments.schedule(0, 3, 0, utc).isEmpty())
        assertTrue(Installments.schedule(5_000, 0, 0, utc).isEmpty())
    }

    @Test fun planRulesRejectBadNumbers() {
        assertNull(Installments.planError(50_000, 10_000, 8))
        assertNotNull(Installments.planError(50_000, 10_000, 0))
        assertNotNull(Installments.planError(50_000, 10_000, Installments.MAX_MONTHS + 1))
        assertNotNull(Installments.planError(50_000, 50_000, 5))
        assertNotNull(Installments.planError(50_000, 60_000, 5))
        assertNotNull(Installments.planError(50_000, -1, 5))
        assertNotNull(Installments.planError(10, 0, 11))
    }

    @Test fun cnicIsOptionalButMustBeThirteenDigits() {
        assertNull(Installments.cnicError(""))
        assertNull(Installments.cnicError("35101-1234567-1"))
        assertNull(Installments.cnicError("3510112345671"))
        assertNotNull(Installments.cnicError("35101-1234567"))
        assertNotNull(Installments.cnicError("abcde"))
    }

    @Test fun beforeTheFirstDayThePlanIsUpcoming() {
        val s = status(collected = 10_000, now = day(2027, 1, 9))
        assertEquals(PlanState.UPCOMING, s.state)
        assertEquals(0L, s.overdue)
        assertEquals(0L, s.dueToday)
        assertEquals(40_000L, s.remaining)
        assertEquals(1, s.next?.number)
        assertEquals(0, s.daysLate)
    }

    @Test fun onTheDueDayItIsDueToday() {
        val s = status(collected = 10_000, now = day(2027, 1, 10))
        assertEquals(PlanState.DUE_TODAY, s.state)
        assertEquals(10_000L, s.dueToday)
        assertEquals(0L, s.overdue)
    }

    @Test fun afterTheDueDayItIsOverdueAndCountsDays() {
        val s = status(collected = 10_000, now = day(2027, 1, 15))
        assertEquals(PlanState.OVERDUE, s.state)
        assertEquals(10_000L, s.overdue)
        assertEquals(5, s.daysLate)
    }

    @Test fun payingTheLateInstalmentPutsItBackOnTime() {
        val s = status(collected = 20_000, now = day(2027, 1, 15))
        assertEquals(PlanState.UPCOMING, s.state)
        assertEquals(1, s.paidCount)
        assertEquals(2, s.next?.number)
        assertEquals(10_000L, s.nextLeft)
    }

    @Test fun aPartPaymentLeavesTheRestOverdue() {
        val s = status(collected = 14_000, now = day(2027, 1, 15))
        assertEquals(PlanState.OVERDUE, s.state)
        assertEquals(6_000L, s.overdue)
        assertEquals(0, s.paidCount)
        assertEquals(6_000L, s.nextLeft)
    }

    @Test fun payingAheadCoversLaterInstalments() {
        val s = status(collected = 35_000, now = day(2027, 1, 15))
        assertEquals(PlanState.UPCOMING, s.state)
        assertEquals(2, s.paidCount)
        assertEquals(3, s.next?.number)
        assertEquals(5_000L, s.nextLeft)
        assertEquals(15_000L, s.remaining)
    }

    @Test fun payingEverythingCompletesThePlan() {
        val s = status(collected = 50_000, now = day(2027, 6, 1))
        assertEquals(PlanState.COMPLETE, s.state)
        assertEquals(0L, s.remaining)
        assertEquals(4, s.paidCount)
        assertNull(s.next)
    }

    @Test fun aCancelledSaleShowsAsCancelled() {
        assertEquals(PlanState.CANCELLED, status(collected = 10_000, now = day(2027, 3, 1), cancelled = true).state)
    }

    @Test fun theDownPaymentIsNotCountedAsAnInstalment() {
        val s = status(collected = 10_000, now = day(2027, 1, 10))
        assertEquals(0L, s.paid)
        assertEquals(40_000L, s.remaining)
    }

    @Test fun messagesCarryTheAmountsInBothLanguages() {
        val urdu = Reminder.installmentMessage("Mobile Zone", "Ali", "Samsung A15", 5_000, "10 Jan 2027", true, 25_000, Reminder.Language.ROMAN_URDU)
        val english = Reminder.installmentMessage("Mobile Zone", "Ali", "Samsung A15", 5_000, "10 Jan 2027", false, 25_000, Reminder.Language.ENGLISH)
        assertTrue(urdu.contains("Ali") && urdu.contains("Samsung A15") && urdu.contains("10 Jan 2027"))
        assertTrue(english.contains("is due on 10 Jan 2027"))
        val late = Reminder.installmentMessage("Mobile Zone", "Ali", "", 5_000, "10 Jan 2027", true, 25_000, Reminder.Language.ENGLISH)
        assertTrue(late.contains("was due on 10 Jan 2027"))
        val done = Reminder.installmentReceipt("Mobile Zone", "Ali", "Samsung A15", 5_000, "11 Jan 2027", 0, Reminder.Language.ENGLISH)
        assertTrue(done.contains("All your instalments are now paid"))
    }

    /* ---------------------------------------------------------------- with the repository */

    private val shop = Shop()

    private fun stockPhone(imei: String): Long = runBlocking {
        val r = shop.repo.recordPurchase(
            PurchaseData(
                null,
                ProductData(
                    brand = "Samsung", model = "A15", ramGb = 8, storageGb = 128, colour = "Black",
                    imei1 = imei, imei2 = null, purchasePrice = 30_000, sellingPrice = 36_000, quantity = 1
                ),
                1, 30_000, "Haji Traders", "0300", 100L, "", amountPaid = null
            )
        )
        val purchaseId = (r as SaveResult.Success).id
        shop.purchases.rows.value.first { it.id == purchaseId }.productId!!
    }

    private fun sale(productId: Long, price: Long, down: Long, name: String = "Ali Raza", phone: String = "03001234567") =
        SaleData(productId, 1, price, down, name, phone, null, 200L, "")

    private val plan = PlanData(months = 8, firstDueAt = day(2027, 1, 10), guarantorName = "Bilal", guarantorPhone = "03111234567", cnic = "35101-1234567-1")

    @Test fun anInstalmentSaleCreatesTheSalePlanAndLedgerTogether() = runBlocking {
        val pid = stockPhone("490154203237518")
        val r = shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000), plan)
        assertTrue(r is SaveResult.Success)
        val saleRow = shop.sales.rows.value.single()
        assertEquals(12_000L, saleRow.amountPaid)
        assertEquals(0, shop.products.rows.value.single { it.id == pid }.quantity)
        val p = shop.plans.rows.value.single()
        assertEquals(saleRow.id, p.saleId)
        assertEquals(saleRow.partyId, p.partyId)
        assertEquals(12_000L, p.downPayment)
        assertEquals(40_000L, p.financed)
        assertEquals(8, p.months)
        assertEquals("Bilal", p.guarantorName)
    }

    @Test fun anInstalmentSaleNeedsACustomerAPhoneAndSomethingToFinance() = runBlocking {
        val pid = stockPhone("490154203237518")
        val noName = shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000, name = ""), plan)
        assertTrue(noName is SaveResult.Rejected && Field.CUSTOMER_NAME in noName.errors)
        val noPhone = shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000, phone = ""), plan)
        assertTrue(noPhone is SaveResult.Rejected && Field.CUSTOMER_PHONE in noPhone.errors)
        val allPaid = shop.repo.recordInstallmentSale(sale(pid, 52_000, 52_000), plan)
        assertTrue(allPaid is SaveResult.Rejected && Field.AMOUNT_PAID in allPaid.errors)
        // Nothing was saved by any of the three attempts.
        assertTrue(shop.sales.rows.value.isEmpty())
        assertTrue(shop.plans.rows.value.isEmpty())
        assertEquals(1, shop.products.rows.value.single { it.id == pid }.quantity)
    }

    @Test fun receivedInstalmentsMovePlanStatusAndTheLedger() = runBlocking {
        val pid = stockPhone("490154203237518")
        shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000), plan)
        val saleId = shop.sales.rows.value.single().id
        val p = shop.plans.rows.value.single()
        assertTrue(shop.repo.receivePayment(saleId, 5_000, null, "CASH", "", "Instalment", day(2027, 1, 10)) is SaveResult.Success)
        val collected = shop.sales.rows.value.single().amountPaid
        assertEquals(17_000L, collected)
        val s = Installments.status(p.financed, p.months, p.firstDueAt, p.downPayment, collected, day(2027, 1, 12), tz = utc)
        assertEquals(1, s.paidCount)
        assertEquals(35_000L, s.remaining)
        assertEquals(PlanState.UPCOMING, s.state)
    }

    @Test fun plansSurviveBackupAndRestore() = runBlocking {
        val pid = stockPhone("490154203237518")
        shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000), plan)
        val before = shop.repo.exportAll()
        assertEquals(1, before.installmentPlans.size)
        val decoded = BackupCodec.decode(BackupCodec.encode(before, 5L))
        assertEquals(before.installmentPlans, decoded.installmentPlans)
        assertTrue(BackupCodec.summary(decoded).contains("1 instalment plans"))
        shop.plans.rows.value = emptyList()
        assertTrue(shop.repo.restoreAll(decoded) is SaveResult.Success)
        assertEquals(before.installmentPlans, shop.plans.rows.value)
    }

    @Test fun aBackupWithAPlanForAMissingSaleIsRefused() {
        val pid = stockPhone("490154203237518")
        runBlocking { shop.repo.recordInstallmentSale(sale(pid, 52_000, 12_000), plan) }
        val data = runBlocking { shop.repo.exportAll() }
        val broken = data.copy(installmentPlans = data.installmentPlans.map { it.copy(saleId = 999L) })
        val text = BackupCodec.encode(broken, 5L)
        val failure = runCatching { BackupCodec.decode(text) }.exceptionOrNull()
        assertNotNull(failure)
        assertTrue(failure!!.message.orEmpty().contains("instalment plan"))
    }
}

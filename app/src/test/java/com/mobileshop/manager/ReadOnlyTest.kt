package com.mobileshop.manager

import com.mobileshop.manager.data.BackupData
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.data.Transactor
import com.mobileshop.manager.data.WriteGate
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Read-only mode is enforced in the repository, not only by hiding buttons. */
class ReadOnlyTest {
    private var open = true
    private val shop = Shop()
    private val repo = ShopRepository(
        shop.products, shop.sales, shop.purchases, shop.partners, shop.accounts, shop.parties, shop.payments,
        shop.returns, shop.expenses, shop.distributions, shop.shopProfile, shop.investors, shop.capital,
        shop.investorPayouts,
        object : Transactor { override suspend fun <T> run(block: suspend () -> T): T = block() },
        clock = { 1_000L }, writeGate = { open }
    )

    private fun phone() = ProductData(
        brand = "Samsung", model = "Galaxy A15", ramGb = 8, storageGb = 128, colour = "Black",
        imei1 = "490154203237518", imei2 = null, purchasePrice = 30_000, sellingPrice = 36_000, quantity = 1
    )

    private fun assertBlocked(r: SaveResult) {
        assertTrue("expected Rejected, got $r", r is SaveResult.Rejected)
        val msg = (r as SaveResult.Rejected).errors[Field.ACCOUNT]
        assertEquals(WriteGate.MESSAGE, msg)
    }

    @Test fun everyWriteIsRefusedWhileClosedAndNothingChanges() = runBlocking<Unit> {
        open = true
        assertTrue(repo.addProduct(phone()) is SaveResult.Success)
        val before = repo.exportAll()
        open = false
        assertBlocked(repo.addProduct(phone().copy(imei1 = "356938035643809")))
        assertBlocked(repo.updateProduct(1, phone().copy(sellingPrice = 1)))
        assertBlocked(repo.deleteProduct(1))
        assertBlocked(repo.recordSale(SaleData(1, 1, 36_000, 36_000, "A", "", null, 2_000L, "")))
        assertBlocked(repo.voidSale(1))
        assertBlocked(repo.voidPurchase(1))
        assertBlocked(repo.addExpense("Rent", 100, null, "", 1L))
        assertBlocked(repo.voidExpense(1))
        assertBlocked(repo.addAccount("Bank", "BANK", 0))
        assertBlocked(repo.setAccountOpening(1, 5))
        assertBlocked(repo.setPartyOpening(1, 5))
        assertBlocked(repo.reversePayment(1, "x"))
        assertBlocked(repo.returnSale(1, 1, "x", null, 1L))
        assertBlocked(repo.saveShopProfile(ShopProfile(name = "Hacked")))
        assertBlocked(repo.restoreAll(BackupData(emptyList(), emptyList(), emptyList(), emptyList())))
        assertEquals(before, repo.exportAll())
    }

    @Test fun readingAndBackupStillWorkWhileClosed() = runBlocking<Unit> {
        open = true
        repo.addProduct(phone())
        open = false
        assertEquals(1, repo.exportAll().products.size)
        repo.reportData()
        repo.integrityIssues()
    }

    @Test fun writesWorkAgainOnceOpen() = runBlocking<Unit> {
        open = false
        assertBlocked(repo.addProduct(phone()))
        open = true
        assertTrue(repo.addProduct(phone()) is SaveResult.Success)
        assertEquals(1, repo.exportAll().products.size)
    }
}

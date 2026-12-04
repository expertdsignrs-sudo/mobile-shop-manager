package com.mobileshop.manager

import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.ProductDao
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.PurchaseDao
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleDao
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.data.Transactor
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory stand-ins for the Room DAOs, so the business rules can be tested without Android. */
private class FakeProducts : ProductDao {
    val rows = MutableStateFlow<List<Product>>(emptyList())
    var nextId = 1L
    var onDelete: (Long) -> Unit = {}
    override fun observeAll(): Flow<List<Product>> = rows
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun findByImei(imei: String, excludeId: Long) =
        rows.value.firstOrNull { (it.imei1 == imei || it.imei2 == imei) && it.id != excludeId }
    override suspend fun insert(product: Product): Long {
        val id = nextId++
        rows.value = rows.value + product.copy(id = id)
        return id
    }
    override suspend fun update(product: Product) { rows.value = rows.value.map { if (it.id == product.id) product else it } }
    override suspend fun deleteById(id: Long) { rows.value = rows.value.filter { it.id != id }; onDelete(id) }
    private fun change(id: Long, f: (Product) -> Product): Int {
        val p = rows.value.firstOrNull { it.id == id } ?: return 0
        rows.value = rows.value.map { if (it.id == id) f(p) else it }
        return 1
    }
    override suspend fun decrementStock(id: Long, qty: Int, now: Long): Int {
        val p = rows.value.firstOrNull { it.id == id } ?: return 0
        return if (p.quantity >= qty) change(id) { it.copy(quantity = it.quantity - qty, updatedAt = now) } else 0
    }
    override suspend fun incrementStock(id: Long, qty: Int, now: Long) = change(id) { it.copy(quantity = it.quantity + qty, updatedAt = now) }
    override suspend fun restock(id: Long, qty: Int, newCost: Long, now: Long) =
        change(id) { it.copy(quantity = it.quantity + qty, purchasePrice = newCost, updatedAt = now) }
}

private class FakeSales : SaleDao {
    val rows = MutableStateFlow<List<Sale>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Sale>> = rows
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun insert(sale: Sale): Long { val id = nextId++; rows.value = rows.value + sale.copy(id = id); return id }
    override suspend fun markVoided(id: Long, now: Long): Int {
        val s = getById(id) ?: return 0
        if (s.voided) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun updatePaid(id: Long, paid: Long): Int {
        val s = getById(id) ?: return 0
        if (s.voided) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(amountPaid = paid) else it }
        return 1
    }
    override suspend fun findActiveByImei(imei: String) = rows.value.firstOrNull { !it.voided && (it.imei1 == imei || it.imei2 == imei) }
}

private class FakePurchases : PurchaseDao {
    val rows = MutableStateFlow<List<Purchase>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Purchase>> = rows
    override suspend fun insert(purchase: Purchase): Long { val id = nextId++; rows.value = rows.value + purchase.copy(id = id); return id }
}

class RepositoryTest {
    private val products = FakeProducts()
    private val sales = FakeSales()
    private val purchases = FakePurchases()
    private val repo = ShopRepository(products, sales, purchases, object : Transactor {
        override suspend fun <T> run(block: suspend () -> T): T = block()
    }, clock = { 1_000L })

    init {
        // Mirror the database's ON DELETE SET NULL for history rows.
        products.onDelete = { id ->
            sales.rows.value = sales.rows.value.map { if (it.productId == id) it.copy(productId = null) else it }
        }
    }

    private fun phone(imei1: String? = "490154203237518", imei2: String? = null, qty: Int = 1, cost: Long = 30_000) = ProductData(
        brand = "Samsung", model = "Galaxy A15", ramGb = 8, storageGb = 128, colour = "Black",
        imei1 = imei1, imei2 = imei2, purchasePrice = cost, sellingPrice = 36_000, quantity = qty
    )

    private fun sale(productId: Long, qty: Int = 1, price: Long = 36_000, paid: Long = price * qty, imei: String? = null) = SaleData(
        productId = productId, quantity = qty, unitPrice = price, amountPaid = paid,
        customerName = "Ali Raza", customerPhone = "03001234567", imei = imei, soldAt = 2_000L, note = ""
    )

    private fun purchase(p: ProductData?, existing: Long? = null, qty: Int = 1, cost: Long = 30_000) = PurchaseData(
        existingProductId = existing, product = p, quantity = qty, unitCost = cost,
        supplierName = "Hafiz Traders", supplierPhone = "", purchasedAt = 500L, note = ""
    )

    private fun id(r: SaveResult) = (r as SaveResult.Success).id
    private fun errors(r: SaveResult) = (r as SaveResult.Rejected).errors

    @Test fun duplicateImeiIsRejectedAcrossBothImeiColumns() = runBlocking {
        id(repo.addProduct(phone(imei1 = "490154203237518", imei2 = "356938035643809")))
        assertTrue(Field.IMEI1 in errors(repo.addProduct(phone(imei1 = "490154203237518"))))        // same IMEI 1
        assertTrue(Field.IMEI1 in errors(repo.addProduct(phone(imei1 = "356938035643809"))))        // IMEI 1 equals other's IMEI 2
        assertTrue(Field.IMEI2 in errors(repo.addProduct(phone(imei1 = "111111111111111", imei2 = "490154203237518"))))
        assertEquals(1, products.rows.value.size)
    }

    @Test fun editingAPhoneDoesNotConflictWithItself() = runBlocking {
        val id = id(repo.addProduct(phone()))
        assertTrue(repo.updateProduct(id, phone(cost = 31_000)) is SaveResult.Success)
        assertEquals(31_000L, products.rows.value.single().purchasePrice)
        val other = id(repo.addProduct(phone(imei1 = "356938035643809")))
        assertTrue(Field.IMEI1 in errors(repo.updateProduct(other, phone(imei1 = "490154203237518"))))
        assertTrue(Field.PRODUCT in errors(repo.updateProduct(999, phone())))
    }

    @Test fun purchaseOfNewPhoneCreatesStockAndHistoryTogether() = runBlocking {
        val pid = id(repo.recordPurchase(purchase(phone())))
        assertEquals(1, products.rows.value.size)
        val p = purchases.rows.value.single()
        assertEquals(pid, p.id)
        assertEquals(products.rows.value.single().id, p.productId)
        assertEquals("Samsung Galaxy A15 · 8/128 GB · Black", p.itemLabel)
        // the same IMEI cannot be bought in twice, and nothing is half-saved when it is refused
        assertTrue(repo.recordPurchase(purchase(phone())) is SaveResult.Rejected)
        assertEquals(1, products.rows.value.size)
        assertEquals(1, purchases.rows.value.size)
    }

    @Test fun restockUsesWeightedAverageCostAndRefusesImeiPhones() = runBlocking {
        val bulk = id(repo.addProduct(phone(imei1 = null, qty = 5, cost = 20_000)))
        repo.recordPurchase(purchase(null, existing = bulk, qty = 5, cost = 24_000))
        val p = products.rows.value.single()
        assertEquals(10, p.quantity)
        assertEquals(22_000L, p.purchasePrice)
        val tracked = id(repo.addProduct(phone()))
        assertTrue(Field.PRODUCT in errors(repo.recordPurchase(purchase(null, existing = tracked))))
        assertTrue(Field.PRODUCT in errors(repo.recordPurchase(purchase(null, existing = 999))))
    }

    @Test fun saleReducesStockAndSnapshotsCostAndImei() = runBlocking {
        val pid = id(repo.addProduct(phone()))
        val sid = id(repo.recordSale(sale(pid)))
        assertEquals(0, products.rows.value.single().quantity)
        val s = sales.rows.value.single()
        assertEquals(sid, s.id)
        assertEquals(30_000L, s.unitCost)
        assertEquals("490154203237518", s.imei1)
        assertTrue(Field.QUANTITY in errors(repo.recordSale(sale(pid)))) // sold out: cannot sell again
        assertEquals(1, sales.rows.value.size)
    }

    @Test fun cannotSellMoreThanInStockOrManyImeiPhones() = runBlocking {
        val bulk = id(repo.addProduct(phone(imei1 = null, qty = 3)))
        assertTrue(Field.QUANTITY in errors(repo.recordSale(sale(bulk, qty = 4))))
        assertTrue(repo.recordSale(sale(bulk, qty = 3)) is SaveResult.Success)
        assertEquals(0, products.rows.value.single().quantity)
        val tracked = id(repo.addProduct(phone()))
        assertTrue(Field.QUANTITY in errors(repo.recordSale(sale(tracked, qty = 2))))
        assertTrue(Field.PRODUCT in errors(repo.recordSale(sale(999))))
    }

    @Test fun bulkSaleImeiMustBeUnique() = runBlocking {
        val bulk = id(repo.addProduct(phone(imei1 = null, qty = 5)))
        id(repo.addProduct(phone(imei1 = "356938035643809")))
        assertTrue(Field.IMEI1 in errors(repo.recordSale(sale(bulk, imei = "356938035643809")))) // belongs to inventory item
        assertTrue(repo.recordSale(sale(bulk, imei = "490154203237518")) is SaveResult.Success)
        assertTrue(Field.IMEI1 in errors(repo.recordSale(sale(bulk, imei = "490154203237518")))) // already sold
        assertEquals(4, products.rows.value.first { it.imei1 == null }.quantity)
    }

    @Test fun paymentAmountMustStayWithinTotal() = runBlocking {
        val pid = id(repo.addProduct(phone()))
        assertTrue(Field.AMOUNT_PAID in errors(repo.recordSale(sale(pid, paid = 40_000)))) // more than 36,000
        assertEquals(1, products.rows.value.single().quantity) // refused sale did not touch stock
        val sid = id(repo.recordSale(sale(pid, paid = 10_000)))
        assertTrue(repo.updatePayment(sid, 36_000) is SaveResult.Success)
        assertEquals(36_000L, sales.rows.value.single().amountPaid)
        assertTrue(Field.AMOUNT_PAID in errors(repo.updatePayment(sid, 36_001)))
        assertTrue(Field.AMOUNT_PAID in errors(repo.updatePayment(999, 1)))
    }

    @Test fun voidingASaleRestoresStockAndKeepsTheRecord() = runBlocking {
        val pid = id(repo.addProduct(phone()))
        val sid = id(repo.recordSale(sale(pid)))
        assertTrue(repo.voidSale(sid) is SaveResult.Success)
        assertEquals(1, products.rows.value.single().quantity)
        val s = sales.rows.value.single()
        assertTrue(s.voided)
        assertNotNull(s.voidedAt)
        assertTrue(repo.voidSale(sid) is SaveResult.Rejected)                          // not twice
        assertTrue(repo.updatePayment(sid, 0) is SaveResult.Rejected)                  // not editable once cancelled
        assertEquals(1, products.rows.value.single().quantity)                          // stock not restored twice
    }

    @Test fun deletingAProductKeepsSalesHistory() = runBlocking {
        val pid = id(repo.addProduct(phone()))
        val sid = id(repo.recordSale(sale(pid)))
        repo.deleteProduct(pid)
        assertEquals(0, products.rows.value.size)
        val s = sales.rows.value.single()
        assertEquals(sid, s.id)
        assertNull(s.productId)
        assertEquals("Samsung Galaxy A15 · 8/128 GB · Black", s.itemLabel)
        assertTrue(repo.voidSale(sid) is SaveResult.Success) // cancelling after deletion must not crash
    }
}


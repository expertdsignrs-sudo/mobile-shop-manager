package com.mobileshop.manager

import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.data.ShopProfileDao
import com.mobileshop.manager.data.Investor
import com.mobileshop.manager.data.InvestorDao
import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.CapitalDao
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.InstallmentPlan
import com.mobileshop.manager.data.InstallmentPlanDao
import com.mobileshop.manager.data.InvestorPayoutDao
import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.AccountDao
import com.mobileshop.manager.data.BackupData
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.PartyDao
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.DistributionDao
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.ExpenseDao
import com.mobileshop.manager.data.SaleReturn
import com.mobileshop.manager.data.SaleReturnDao
import com.mobileshop.manager.data.PaymentDao
import com.mobileshop.manager.data.Partner
import com.mobileshop.manager.data.PartnerDao
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.ProductDao
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.PurchaseDao
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleDao
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.data.Transactor
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.PartnerDeal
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
internal class FakeProducts : ProductDao {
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
    override suspend fun getAll() = rows.value
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(products: List<Product>) { rows.value = rows.value + products }
}

internal class FakeSales : SaleDao {
    val rows = MutableStateFlow<List<Sale>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Sale>> = rows
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun insert(sale: Sale): Long { val id = nextId++; rows.value = rows.value + sale.copy(id = id); return id }
    override suspend fun setInvoice(ids: List<Long>, invoiceId: Long): Int {
        rows.value = rows.value.map { if (it.id in ids) it.copy(invoiceId = invoiceId) else it }
        return ids.size
    }
    override suspend fun applyReturn(id: Long, returnedQty: Int, paid: Long): Int {
        if (getById(id)?.voided != false) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(returnedQty = returnedQty, amountPaid = paid) else it }
        return 1
    }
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
    override suspend fun getAll() = rows.value
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(sales: List<Sale>) { rows.value = rows.value + sales }
}

internal class FakePurchases : PurchaseDao {
    val rows = MutableStateFlow<List<Purchase>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Purchase>> = rows
    override suspend fun insert(purchase: Purchase): Long { val id = nextId++; rows.value = rows.value + purchase.copy(id = id); return id }
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun updatePaid(id: Long, paid: Long): Int {
        if (getById(id) == null) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(amountPaid = paid) else it }
        return 1
    }
    override suspend fun markVoided(id: Long, now: Long): Int {
        if (rows.value.none { it.id == id && !it.voided }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun getAll() = rows.value
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(purchases: List<Purchase>) { rows.value = rows.value + purchases }
}

internal class FakePartners : PartnerDao {
    val rows = MutableStateFlow<List<Partner>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Partner>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insertIgnore(partner: Partner): Long {
        if (rows.value.any { it.name == partner.name }) return -1L
        val id = nextId++; rows.value = rows.value + partner.copy(id = id); return id
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(partners: List<Partner>) { rows.value = rows.value + partners }
}

internal class FakeAccounts : AccountDao {
    val rows = MutableStateFlow<List<Account>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Account>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun firstCash() = rows.value.firstOrNull { it.type == "CASH" }
    override suspend fun insert(account: Account): Long {
        if (rows.value.any { it.name == account.name }) throw android.database.sqlite.SQLiteConstraintException("dup account")
        val id = nextId++; rows.value = rows.value + account.copy(id = id); return id
    }
    override suspend fun setOpening(id: Long, opening: Long): Int {
        if (rows.value.none { it.id == id }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(openingBalance = opening) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(accounts: List<Account>) { rows.value = rows.value + accounts }
}

internal class FakeParties : PartyDao {
    val rows = MutableStateFlow<List<Party>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Party>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun find(kind: String, name: String, phone: String) =
        rows.value.firstOrNull { it.kind == kind && it.name.equals(name, ignoreCase = true) && it.phone == phone }
    override suspend fun insert(party: Party): Long { val id = nextId++; rows.value = rows.value + party.copy(id = id); return id }
    override suspend fun setOpening(id: Long, opening: Long): Int {
        if (getById(id) == null) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(openingBalance = opening) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(parties: List<Party>) { rows.value = rows.value + parties }
}

internal class FakePayments : PaymentDao {
    val rows = MutableStateFlow<List<Payment>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Payment>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun findReversalOf(id: Long) = rows.value.firstOrNull { it.reversalOf == id }
    override suspend fun forSale(saleId: Long) = rows.value.filter { it.saleId == saleId }
    override suspend fun forPurchase(purchaseId: Long) = rows.value.filter { it.purchaseId == purchaseId }
    override suspend fun insert(payment: Payment): Long { val id = nextId++; rows.value = rows.value + payment.copy(id = id); return id }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(payments: List<Payment>) { rows.value = rows.value + payments }
}

internal class FakeReturns : SaleReturnDao {
    val rows = MutableStateFlow<List<SaleReturn>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<SaleReturn>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insert(r: SaleReturn): Long { val id = nextId++; rows.value = rows.value + r.copy(id = id); return id }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(returns: List<SaleReturn>) { rows.value = rows.value + returns }
}

internal class FakeExpenses : ExpenseDao {
    val rows = MutableStateFlow<List<Expense>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Expense>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insert(e: Expense): Long { val id = nextId++; rows.value = rows.value + e.copy(id = id); return id }
    override suspend fun markVoided(id: Long, now: Long): Int {
        if (rows.value.none { it.id == id && !it.voided }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(list: List<Expense>) { rows.value = rows.value + list }
}

internal class FakeDistributions : DistributionDao {
    val rows = MutableStateFlow<List<Distribution>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Distribution>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insert(d: Distribution): Long { val id = nextId++; rows.value = rows.value + d.copy(id = id); return id }
    override suspend fun markVoided(id: Long, now: Long): Int {
        if (rows.value.none { it.id == id && !it.voided }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(list: List<Distribution>) { rows.value = rows.value + list }
}

/** A whole repository on in-memory fakes, with handles to look at what was stored. */
internal class FakeShopProfile : ShopProfileDao {
    val row = MutableStateFlow<ShopProfile?>(null)
    override fun observe(): Flow<ShopProfile?> = row
    override suspend fun get() = row.value
    override suspend fun save(p: ShopProfile) { row.value = p }
    override suspend fun deleteAll() { row.value = null }
}

internal class FakeInvestors : InvestorDao {
    val rows = MutableStateFlow<List<Investor>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<Investor>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun findByName(name: String) = rows.value.firstOrNull { it.name.equals(name, ignoreCase = false) }
    override suspend fun insert(i: Investor): Long { val id = nextId++; rows.value = rows.value + i.copy(id = id); return id }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(list: List<Investor>) { rows.value = rows.value + list }
}

internal class FakeCapital : CapitalDao {
    val rows = MutableStateFlow<List<CapitalEntry>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<CapitalEntry>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insert(c: CapitalEntry): Long { val id = nextId++; rows.value = rows.value + c.copy(id = id); return id }
    override suspend fun markVoided(id: Long, now: Long): Int {
        if (rows.value.none { it.id == id && !it.voided }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(list: List<CapitalEntry>) { rows.value = rows.value + list }
}

internal class FakeInstallmentPlans : InstallmentPlanDao {
    val rows = MutableStateFlow<List<InstallmentPlan>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<InstallmentPlan>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
    override suspend fun insert(plan: InstallmentPlan): Long { val id = nextId++; rows.value = rows.value + plan.copy(id = id); return id }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(plans: List<InstallmentPlan>) { rows.value = rows.value + plans }
}

internal class FakeInvestorPayouts : InvestorPayoutDao {
    val rows = MutableStateFlow<List<InvestorPayout>>(emptyList())
    var nextId = 1L
    override fun observeAll(): Flow<List<InvestorPayout>> = rows
    override suspend fun getAll() = rows.value
    override suspend fun insert(p: InvestorPayout): Long { val id = nextId++; rows.value = rows.value + p.copy(id = id); return id }
    override suspend fun markVoided(id: Long, now: Long): Int {
        if (rows.value.none { it.id == id && !it.voided }) return 0
        rows.value = rows.value.map { if (it.id == id) it.copy(voided = true, voidedAt = now) else it }
        return 1
    }
    override suspend fun deleteAll() { rows.value = emptyList() }
    override suspend fun insertAll(list: List<InvestorPayout>) { rows.value = rows.value + list }
}


internal class Shop(clockValue: Long = 1_000L) {
    val products = FakeProducts()
    val sales = FakeSales()
    val purchases = FakePurchases()
    val partners = FakePartners()
    val accounts = FakeAccounts()
    val parties = FakeParties()
    val payments = FakePayments()
    val returns = FakeReturns()
    val expenses = FakeExpenses()
    val distributions = FakeDistributions()
    val shopProfile = FakeShopProfile()
    val investors = FakeInvestors()
    val capital = FakeCapital()
    val investorPayouts = FakeInvestorPayouts()
    val plans = FakeInstallmentPlans()
    val repo = ShopRepository(products, sales, purchases, partners, accounts, parties, payments, returns, expenses, distributions, shopProfile, investors, capital, investorPayouts, object : Transactor {
        override suspend fun <T> run(block: suspend () -> T): T = block()
    }, clock = { clockValue }, installments = plans)
    init {
        products.onDelete = { id -> sales.rows.value = sales.rows.value.map { if (it.productId == id) it.copy(productId = null) else it } }
    }
}

class RepositoryTest {
    private val products = FakeProducts()
    private val sales = FakeSales()
    private val purchases = FakePurchases()
    private val partners = FakePartners()
    private val repo = ShopRepository(products, sales, purchases, partners, FakeAccounts(), FakeParties(), FakePayments(), FakeReturns(), FakeExpenses(), FakeDistributions(), FakeShopProfile(), FakeInvestors(), FakeCapital(), FakeInvestorPayouts(), object : Transactor {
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
        // an item that still has a live sale cannot be deleted
        assertTrue(repo.deleteProduct(pid) is SaveResult.Rejected)
        assertEquals(1, products.rows.value.size)
        // once the sale is cancelled the item can go, and the sale keeps its history
        assertTrue(repo.voidSale(sid) is SaveResult.Success)
        assertTrue(repo.deleteProduct(pid) is SaveResult.Success)
        assertEquals(0, products.rows.value.size)
        val s = sales.rows.value.single()
        assertEquals(sid, s.id)
        assertNull(s.productId)
        assertEquals("Samsung Galaxy A15 · 8/128 GB · Black", s.itemLabel)
    }

    @Test fun quickBuyThenOneTapSellUpdatesStatusAndProfit() = runBlocking {
        val quick = ProductData(
            brand = "", model = "iPhone 13 Pro", ramGb = 0, storageGb = 0, colour = "", imei1 = null, imei2 = null,
            purchasePrice = 90_000, sellingPrice = 0, quantity = 1
        )
        id(repo.recordPurchase(purchase(quick, cost = 90_000)))
        val pid = products.rows.value.single().id
        assertEquals("iPhone 13 Pro", purchases.rows.value.single().itemLabel)
        id(repo.recordSale(sale(pid, price = 100_000)))
        assertEquals(0, products.rows.value.single().quantity) // now "Sold"
        val s = sales.rows.value.single()
        assertEquals(90_000L, s.unitCost)
        assertEquals(10_000L, s.unitPrice - s.unitCost)
    }

    @Test fun partnerDealIsSnapshottedAndNamesAreRemembered() = runBlocking {
        val deal = PartnerDeal("Asad", 50_000, 40)
        val pd = phone().copy(partner = deal)
        id(repo.recordPurchase(purchase(pd)))
        assertEquals("Asad", products.rows.value.single().partnerName)
        assertEquals(40, purchases.rows.value.single().partnerSharePct)
        val pid = products.rows.value.single().id
        id(repo.recordSale(sale(pid).copy(partner = deal)))
        val s = sales.rows.value.single()
        assertEquals("Asad", s.partnerName)
        assertEquals(50_000L, s.partnerCapital)
        assertEquals(listOf("Asad"), partners.rows.value.map { it.name })
        // a second deal with the same partner does not duplicate the name
        id(repo.addProduct(phone(imei1 = "356938035643809").copy(partner = deal)))
        assertEquals(1, partners.rows.value.size)
    }

    @Test fun exportThenRestoreReplacesEverythingAndKeepsHistory() = runBlocking {
        val deal = PartnerDeal("Kashif", 0, 30)
        val pid = id(repo.addProduct(phone().copy(partner = deal)))
        id(repo.recordSale(sale(pid).copy(partner = deal)))
        id(repo.recordPurchase(purchase(phone(imei1 = "356938035643809"))))
        val backup = repo.exportAll()
        assertEquals(2, backup.products.size)
        // wreck the data, then restore
        repo.deleteProduct(pid)
        sales.rows.value = emptyList()
        val r = repo.restoreAll(backup)
        assertTrue(r is SaveResult.Success)
        assertEquals(2, products.rows.value.size)
        assertEquals(1, sales.rows.value.size)
        assertEquals(1, purchases.rows.value.size)
        assertEquals("Kashif", sales.rows.value.single().partnerName)
    }

    @Test fun restoreDetachesHistoryFromMissingProducts() = runBlocking {
        val backup = BackupData(
            products = emptyList(),
            sales = listOf(com.mobileshop.manager.data.Sale(
                id = 5, productId = 77, itemLabel = "Old phone", imei1 = null, imei2 = null, customerName = "A",
                customerPhone = "", quantity = 1, unitCost = 1, unitPrice = 2, amountPaid = 2, soldAt = 1, note = "", createdAt = 1
            )),
            purchases = emptyList(), partners = emptyList()
        )
        assertTrue(repo.restoreAll(backup) is SaveResult.Success)
        assertNull(sales.rows.value.single().productId)
    }
}


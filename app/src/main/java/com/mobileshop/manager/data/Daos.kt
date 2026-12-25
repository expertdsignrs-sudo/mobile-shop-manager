package com.mobileshop.manager.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY brand COLLATE NOCASE, model COLLATE NOCASE, id")
    fun observeAll(): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): Product?

    /** Finds another product that already uses [imei] as either IMEI 1 or IMEI 2. */
    @Query("SELECT * FROM products WHERE (imei1 = :imei OR imei2 = :imei) AND id != :excludeId LIMIT 1")
    suspend fun findByImei(imei: String, excludeId: Long): Product?

    @Insert
    suspend fun insert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Atomic guarded decrement: returns 0 rows if there is not enough stock. */
    @Query("UPDATE products SET quantity = quantity - :qty, updatedAt = :now WHERE id = :id AND quantity >= :qty")
    suspend fun decrementStock(id: Long, qty: Int, now: Long): Int

    @Query("UPDATE products SET quantity = quantity + :qty, updatedAt = :now WHERE id = :id")
    suspend fun incrementStock(id: Long, qty: Int, now: Long): Int

    @Query("UPDATE products SET quantity = quantity + :qty, purchasePrice = :newCost, updatedAt = :now WHERE id = :id")
    suspend fun restock(id: Long, qty: Int, newCost: Long, now: Long): Int

    @Query("SELECT * FROM products ORDER BY id")
    suspend fun getAll(): List<Product>

    @Query("DELETE FROM products")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(products: List<Product>)
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY soldAt DESC, id DESC")
    fun observeAll(): Flow<List<Sale>>

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getById(id: Long): Sale?

    @Insert
    suspend fun insert(sale: Sale): Long

    @Query("UPDATE sales SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("UPDATE sales SET invoiceId = :invoiceId WHERE id IN (:ids)")
    suspend fun setInvoice(ids: List<Long>, invoiceId: Long): Int

    @Query("UPDATE sales SET returnedQty = :returnedQty, amountPaid = :paid WHERE id = :id AND voided = 0")
    suspend fun applyReturn(id: Long, returnedQty: Int, paid: Long): Int

    @Query("UPDATE sales SET amountPaid = :paid WHERE id = :id AND voided = 0")
    suspend fun updatePaid(id: Long, paid: Long): Int

    @Query("SELECT * FROM sales WHERE voided = 0 AND (imei1 = :imei OR imei2 = :imei) LIMIT 1")
    suspend fun findActiveByImei(imei: String): Sale?

    @Query("SELECT * FROM sales ORDER BY id")
    suspend fun getAll(): List<Sale>

    @Query("DELETE FROM sales")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(sales: List<Sale>)
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY purchasedAt DESC, id DESC")
    fun observeAll(): Flow<List<Purchase>>

    @Insert
    suspend fun insert(purchase: Purchase): Long

    @Query("SELECT * FROM purchases ORDER BY id")
    suspend fun getAll(): List<Purchase>

    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getById(id: Long): Purchase?

    @Query("UPDATE purchases SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("UPDATE purchases SET amountPaid = :paid WHERE id = :id")
    suspend fun updatePaid(id: Long, paid: Long): Int

    @Query("DELETE FROM purchases")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(purchases: List<Purchase>)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY id")
    fun observeAll(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY id")
    suspend fun getAll(): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): Account?

    @Query("SELECT * FROM accounts WHERE type = 'CASH' ORDER BY id LIMIT 1")
    suspend fun firstCash(): Account?

    @Query("UPDATE accounts SET openingBalance = :opening WHERE id = :id")
    suspend fun setOpening(id: Long, opening: Long): Int

    @Insert
    suspend fun insert(account: Account): Long

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(accounts: List<Account>)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Party>>

    @Query("SELECT * FROM parties ORDER BY id")
    suspend fun getAll(): List<Party>

    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun getById(id: Long): Party?

    @Query("SELECT * FROM parties WHERE kind = :kind AND name = :name COLLATE NOCASE AND phone = :phone LIMIT 1")
    suspend fun find(kind: String, name: String, phone: String): Party?

    @Insert
    suspend fun insert(party: Party): Long

    @Query("UPDATE parties SET openingBalance = :opening WHERE id = :id")
    suspend fun setOpening(id: Long, opening: Long): Int

    @Query("DELETE FROM parties")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(parties: List<Party>)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paidAt DESC, id DESC")
    fun observeAll(): Flow<List<Payment>>

    @Query("SELECT * FROM payments ORDER BY id")
    suspend fun getAll(): List<Payment>

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getById(id: Long): Payment?

    @Query("SELECT * FROM payments WHERE reversalOf = :id LIMIT 1")
    suspend fun findReversalOf(id: Long): Payment?

    @Query("SELECT * FROM payments WHERE saleId = :saleId ORDER BY id")
    suspend fun forSale(saleId: Long): List<Payment>

    @Query("SELECT * FROM payments WHERE purchaseId = :purchaseId ORDER BY id")
    suspend fun forPurchase(purchaseId: Long): List<Payment>

    @Insert
    suspend fun insert(payment: Payment): Long

    @Query("DELETE FROM payments")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(payments: List<Payment>)
}

@Dao
interface SaleReturnDao {
    @Query("SELECT * FROM sale_returns ORDER BY returnedAt DESC, id DESC")
    fun observeAll(): Flow<List<SaleReturn>>

    @Query("SELECT * FROM sale_returns ORDER BY id")
    suspend fun getAll(): List<SaleReturn>

    @Insert
    suspend fun insert(r: SaleReturn): Long

    @Query("DELETE FROM sale_returns")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(returns: List<SaleReturn>)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY spentAt DESC, id DESC")
    fun observeAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses ORDER BY id")
    suspend fun getAll(): List<Expense>

    @Insert
    suspend fun insert(e: Expense): Long

    @Query("UPDATE expenses SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<Expense>)
}

@Dao
interface DistributionDao {
    @Query("SELECT * FROM distributions ORDER BY paidAt DESC, id DESC")
    fun observeAll(): Flow<List<Distribution>>

    @Query("SELECT * FROM distributions ORDER BY id")
    suspend fun getAll(): List<Distribution>

    @Insert
    suspend fun insert(d: Distribution): Long

    @Query("UPDATE distributions SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("DELETE FROM distributions")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<Distribution>)
}

@Dao
interface ShopProfileDao {
    @Query("SELECT * FROM shop_profile WHERE id = 1")
    fun observe(): Flow<ShopProfile?>

    @Query("SELECT * FROM shop_profile WHERE id = 1")
    suspend fun get(): ShopProfile?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun save(profile: ShopProfile)

    @Query("DELETE FROM shop_profile")
    suspend fun deleteAll()
}

@Dao
interface InvestorDao {
    @Query("SELECT * FROM investors ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Investor>>

    @Query("SELECT * FROM investors ORDER BY id")
    suspend fun getAll(): List<Investor>

    @Query("SELECT * FROM investors WHERE id = :id")
    suspend fun getById(id: Long): Investor?

    @Query("SELECT * FROM investors WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findByName(name: String): Investor?

    @Insert
    suspend fun insert(i: Investor): Long

    @Query("DELETE FROM investors")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<Investor>)
}

@Dao
interface CapitalDao {
    @Query("SELECT * FROM capital_entries ORDER BY effectiveAt DESC, id DESC")
    fun observeAll(): Flow<List<CapitalEntry>>

    @Query("SELECT * FROM capital_entries ORDER BY id")
    suspend fun getAll(): List<CapitalEntry>

    @Insert
    suspend fun insert(e: CapitalEntry): Long

    @Query("UPDATE capital_entries SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("DELETE FROM capital_entries")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<CapitalEntry>)
}

@Dao
interface InvestorPayoutDao {
    @Query("SELECT * FROM investor_payouts ORDER BY paidAt DESC, id DESC")
    fun observeAll(): Flow<List<InvestorPayout>>

    @Query("SELECT * FROM investor_payouts ORDER BY id")
    suspend fun getAll(): List<InvestorPayout>

    @Insert
    suspend fun insert(p: InvestorPayout): Long

    @Query("UPDATE investor_payouts SET voided = 1, voidedAt = :now WHERE id = :id AND voided = 0")
    suspend fun markVoided(id: Long, now: Long): Int

    @Query("DELETE FROM investor_payouts")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(list: List<InvestorPayout>)
}

@Dao
interface PartnerDao {
    @Query("SELECT * FROM partners ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Partner>>

    @Query("SELECT * FROM partners ORDER BY id")
    suspend fun getAll(): List<Partner>

    /** Adds the partner name if it is new; an existing name is left alone. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(partner: Partner): Long

    @Query("DELETE FROM partners")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(partners: List<Partner>)
}

@Dao
interface InstallmentPlanDao {
    @Query("SELECT * FROM installment_plans ORDER BY id DESC")
    fun observeAll(): Flow<List<InstallmentPlan>>

    @Query("SELECT * FROM installment_plans ORDER BY id")
    suspend fun getAll(): List<InstallmentPlan>

    @Query("SELECT * FROM installment_plans WHERE id = :id")
    suspend fun getById(id: Long): InstallmentPlan?

    @Insert
    suspend fun insert(plan: InstallmentPlan): Long

    @Query("DELETE FROM installment_plans")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(plans: List<InstallmentPlan>)
}

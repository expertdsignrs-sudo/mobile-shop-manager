package com.mobileshop.manager.data

import androidx.room.Dao
import androidx.room.Insert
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

    @Query("UPDATE sales SET amountPaid = :paid WHERE id = :id AND voided = 0")
    suspend fun updatePaid(id: Long, paid: Long): Int

    @Query("SELECT * FROM sales WHERE voided = 0 AND (imei1 = :imei OR imei2 = :imei) LIMIT 1")
    suspend fun findActiveByImei(imei: String): Sale?
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY purchasedAt DESC, id DESC")
    fun observeAll(): Flow<List<Purchase>>

    @Insert
    suspend fun insert(purchase: Purchase): Long
}

package com.mobileshop.manager.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.mobileshop.manager.domain.Costing
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.PartnerDeal
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import kotlinx.coroutines.flow.Flow

/**
 * The only place that writes business data. Every operation runs inside one database
 * transaction, so a stock change and the record that explains it are saved together or not at
 * all, and rules (duplicate IMEI, enough stock, payment limits) are checked on the committed data.
 */
class ShopRepository(
    private val products: ProductDao,
    private val sales: SaleDao,
    private val purchases: PurchaseDao,
    private val partners: PartnerDao,
    private val transactor: Transactor,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    constructor(db: AppDatabase) : this(db.productDao(), db.saleDao(), db.purchaseDao(), db.partnerDao(), RoomTransactor(db))

    val allProducts: Flow<List<Product>> = products.observeAll()
    val allSales: Flow<List<Sale>> = sales.observeAll()
    val allPurchases: Flow<List<Purchase>> = purchases.observeAll()
    val allPartners: Flow<List<Partner>> = partners.observeAll()

    suspend fun getProduct(id: Long): Product? = products.getById(id)

    /* ---------------- inventory ---------------- */

    suspend fun addProduct(d: ProductData): SaveResult = guarded {
        transactor.run {
            val conflict = imeiConflict(d.imei1, d.imei2, excludeId = 0L)
            if (conflict != null) {
                conflict
            } else {
                val now = clock()
                rememberPartner(d.partner, now)
                SaveResult.Success(products.insert(d.toEntity(id = 0L, createdAt = now, updatedAt = now)))
            }
        }
    }

    suspend fun updateProduct(id: Long, d: ProductData): SaveResult = guarded {
        transactor.run {
            val current = products.getById(id)
            if (current == null) {
                SaveResult.Rejected(Field.PRODUCT, "This item no longer exists")
            } else {
                val conflict = imeiConflict(d.imei1, d.imei2, excludeId = id)
                if (conflict != null) {
                    conflict
                } else {
                    val now = clock()
                    rememberPartner(d.partner, now)
                    products.update(d.toEntity(id = id, createdAt = current.createdAt, updatedAt = now))
                    SaveResult.Success(id)
                }
            }
        }
    }

    /** Deletes the stock record only; past sales and purchases keep their own copy of the details. */
    suspend fun deleteProduct(id: Long) {
        products.deleteById(id)
    }

    /* ---------------- purchases ---------------- */

    suspend fun recordPurchase(d: PurchaseData): SaveResult = guarded {
        transactor.run {
            val now = clock()
            if (d.existingProductId == null) {
                val pd = d.product
                if (pd == null) {
                    SaveResult.Rejected(Field.PRODUCT, "Missing phone details")
                } else {
                    val conflict = imeiConflict(pd.imei1, pd.imei2, excludeId = 0L)
                    if (conflict != null) {
                        conflict
                    } else {
                        rememberPartner(pd.partner, now)
                        val productId = products.insert(pd.toEntity(id = 0L, createdAt = now, updatedAt = now))
                        val id = purchases.insert(
                            Purchase(
                                productId = productId, itemLabel = pd.label,
                                imei1 = pd.imei1, imei2 = pd.imei2,
                                supplierName = d.supplierName, supplierPhone = d.supplierPhone,
                                quantity = d.quantity, unitCost = d.unitCost,
                                purchasedAt = d.purchasedAt, note = d.note, createdAt = now,
                                partnerName = pd.partner?.name, partnerCapital = pd.partner?.capital ?: 0L,
                                partnerSharePct = pd.partner?.sharePct ?: 0
                            )
                        )
                        SaveResult.Success(id)
                    }
                }
            } else {
                val p = products.getById(d.existingProductId)
                if (p == null) {
                    SaveResult.Rejected(Field.PRODUCT, "This item no longer exists")
                } else if (p.imei1 != null) {
                    SaveResult.Rejected(
                        Field.PRODUCT,
                        "Phones with an IMEI are single units - record a new purchase with the new IMEI instead"
                    )
                } else {
                    val newCost = Costing.weightedAverage(p.quantity, p.purchasePrice, d.quantity, d.unitCost)
                    products.restock(p.id, d.quantity, newCost, now)
                    val id = purchases.insert(
                        Purchase(
                            productId = p.id, itemLabel = p.label(), imei1 = null, imei2 = null,
                            supplierName = d.supplierName, supplierPhone = d.supplierPhone,
                            quantity = d.quantity, unitCost = d.unitCost,
                            purchasedAt = d.purchasedAt, note = d.note, createdAt = now
                        )
                    )
                    SaveResult.Success(id)
                }
            }
        }
    }

    /* ---------------- sales ---------------- */

    suspend fun recordSale(d: SaleData): SaveResult = guarded {
        transactor.run {
            val now = clock()
            val p = products.getById(d.productId)
            if (p == null) {
                SaveResult.Rejected(Field.PRODUCT, "This item no longer exists")
            } else if (p.imei1 != null && d.quantity != 1) {
                SaveResult.Rejected(Field.QUANTITY, "A phone with an IMEI is sold one at a time")
            } else if (p.quantity < d.quantity) {
                SaveResult.Rejected(
                    Field.QUANTITY,
                    if (p.quantity == 0) "This item is out of stock" else "Only ${p.quantity} in stock"
                )
            } else {
                var imei1 = p.imei1
                var imei2 = p.imei2
                var rejected: SaveResult.Rejected? = null
                if (p.imei1 == null && d.imei != null) {
                    // Bulk stock: the employee may record the IMEI of the unit being sold.
                    val inStock = products.findByImei(d.imei, excludeId = 0L)
                    val alreadySold = sales.findActiveByImei(d.imei)
                    rejected = when {
                        inStock != null -> SaveResult.Rejected(Field.IMEI1, "This IMEI belongs to another item: ${inStock.label()}")
                        alreadySold != null -> SaveResult.Rejected(Field.IMEI1, "This IMEI is already recorded in a sale")
                        else -> null
                    }
                    imei1 = d.imei
                    imei2 = null
                }
                val total = d.unitPrice * d.quantity
                if (rejected != null) {
                    rejected
                } else if (d.amountPaid < 0L || d.amountPaid > total) {
                    SaveResult.Rejected(Field.AMOUNT_PAID, "Amount received must be between 0 and the total")
                } else if (products.decrementStock(p.id, d.quantity, now) == 0) {
                    SaveResult.Rejected(Field.QUANTITY, "Not enough stock")
                } else {
                    rememberPartner(d.partner, now)
                    val id = sales.insert(
                        Sale(
                            productId = p.id, itemLabel = p.label(), imei1 = imei1, imei2 = imei2,
                            customerName = d.customerName, customerPhone = d.customerPhone,
                            quantity = d.quantity, unitCost = p.purchasePrice, unitPrice = d.unitPrice,
                            amountPaid = d.amountPaid, soldAt = d.soldAt, note = d.note, createdAt = now,
                            partnerName = d.partner?.name, partnerCapital = d.partner?.capital ?: 0L,
                            partnerSharePct = d.partner?.sharePct ?: 0
                        )
                    )
                    SaveResult.Success(id)
                }
            }
        }
    }

    /** Cancels a sale: it is kept (marked cancelled) and the stock goes back on the shelf. */
    suspend fun voidSale(id: Long): SaveResult = guarded {
        transactor.run {
            val s = sales.getById(id)
            if (s == null) {
                SaveResult.Rejected(Field.PRODUCT, "Sale not found")
            } else if (s.voided) {
                SaveResult.Rejected(Field.PRODUCT, "This sale is already cancelled")
            } else {
                val now = clock()
                sales.markVoided(id, now)
                val productId = s.productId
                if (productId != null) products.incrementStock(productId, s.quantity, now)
                SaveResult.Success(id)
            }
        }
    }

    suspend fun updatePayment(id: Long, amountPaid: Long): SaveResult = guarded {
        transactor.run {
            val s = sales.getById(id)
            val total = if (s == null) 0L else s.unitPrice * s.quantity
            if (s == null) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Sale not found")
            } else if (s.voided) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "A cancelled sale cannot be changed")
            } else when (val v = Validators.validatePaymentAmount(amountPaid.toString(), total)) {
                is Validated.Invalid -> SaveResult.Rejected(v.errors)
                is Validated.Valid -> {
                    sales.updatePaid(id, v.value)
                    SaveResult.Success(id)
                }
            }
        }
    }

    /* ---------------- backup ---------------- */

    /** A consistent copy of every record, read inside one transaction. */
    suspend fun exportAll(): BackupData = transactor.run {
        BackupData(products.getAll(), sales.getAll(), purchases.getAll(), partners.getAll())
    }

    /**
     * Replaces everything with the contents of a backup. It all happens in one transaction: if any
     * record is rejected the shop's current data is left exactly as it was.
     */
    suspend fun restoreAll(data: BackupData): SaveResult =
        try {
            transactor.run {
                val productIds = data.products.map { it.id }.toSet()
                sales.deleteAll()
                purchases.deleteAll()
                products.deleteAll()
                partners.deleteAll()
                products.insertAll(data.products)
                sales.insertAll(data.sales.map { if (it.productId != null && it.productId !in productIds) it.copy(productId = null) else it })
                purchases.insertAll(data.purchases.map { if (it.productId != null && it.productId !in productIds) it.copy(productId = null) else it })
                partners.insertAll(data.partners)
                SaveResult.Success()
            }
        } catch (e: SQLiteConstraintException) {
            SaveResult.Rejected(Field.PRODUCT, "The backup has duplicate records (for example the same IMEI twice) - nothing was changed")
        }

    /* ---------------- helpers ---------------- */

    /** Backstop: the unique indexes also reject a duplicate IMEI if a race ever got past the checks. */
    private suspend fun guarded(block: suspend () -> SaveResult): SaveResult =
        try {
            block()
        } catch (e: SQLiteConstraintException) {
            SaveResult.Rejected(Field.IMEI1, "This IMEI already exists in the database")
        }

    private suspend fun imeiConflict(imei1: String?, imei2: String?, excludeId: Long): SaveResult.Rejected? {
        val errors = linkedMapOf<Field, String>()
        if (imei1 != null) products.findByImei(imei1, excludeId)?.let { errors[Field.IMEI1] = conflictMessage(it) }
        if (imei2 != null) products.findByImei(imei2, excludeId)?.let { errors[Field.IMEI2] = conflictMessage(it) }
        return if (errors.isEmpty()) null else SaveResult.Rejected(errors)
    }

    private fun conflictMessage(p: Product): String =
        "Already registered to ${Labels.name(p.brand, p.model)} (${if (p.quantity > 0) "unsold" else "sold"})"

    private suspend fun rememberPartner(partner: PartnerDeal?, now: Long) {
        if (partner != null) partners.insertIgnore(Partner(name = partner.name, createdAt = now))
    }

    private fun ProductData.toEntity(id: Long, createdAt: Long, updatedAt: Long) = Product(
        id = id, brand = brand, model = model, ramGb = ramGb, storageGb = storageGb, colour = colour,
        imei1 = imei1, imei2 = imei2, purchasePrice = purchasePrice, sellingPrice = sellingPrice,
        quantity = quantity, createdAt = createdAt, updatedAt = updatedAt,
        partnerName = partner?.name, partnerCapital = partner?.capital ?: 0L, partnerSharePct = partner?.sharePct ?: 0
    )

    private fun Product.label(): String = Labels.product(brand, model, ramGb, storageGb, colour)
}

/** Runs a block of database work atomically: all of it is committed, or none of it. */
interface Transactor {
    suspend fun <T> run(block: suspend () -> T): T
}

class RoomTransactor(private val db: AppDatabase) : Transactor {
    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction(block)
}

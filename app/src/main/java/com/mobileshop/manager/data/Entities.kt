package com.mobileshop.manager.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A phone (or a bulk stock line) held in the shop.
 *
 * A phone with IMEI numbers is a single unit (quantity 0 or 1). Items without an IMEI can be
 * stocked in bulk (quantity > 1). IMEI columns carry unique indexes so the same IMEI can never
 * be stored twice; the repository additionally checks IMEI 1 against IMEI 2 across rows.
 * Money is stored in whole rupees.
 */
@Entity(
    tableName = "products",
    indices = [
        Index(value = ["imei1"], unique = true),
        Index(value = ["imei2"], unique = true)
    ]
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val brand: String,
    val model: String,
    val ramGb: Int,
    val storageGb: Int,
    val colour: String,
    val imei1: String?,
    val imei2: String?,
    val purchasePrice: Long,
    val sellingPrice: Long,
    val quantity: Int,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * A sale. The item description, IMEIs and unit cost are copied (snapshotted) into the row, so
 * history stays correct even if the product is later edited or deleted. Cancelled sales are
 * flagged, never erased.
 */
@Entity(
    tableName = "sales",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("productId"), Index("soldAt")]
)
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long?,
    val itemLabel: String,
    val imei1: String?,
    val imei2: String?,
    val customerName: String,
    val customerPhone: String,
    val quantity: Int,
    val unitCost: Long,
    val unitPrice: Long,
    val amountPaid: Long,
    val soldAt: Long,
    val note: String,
    val voided: Boolean = false,
    val voidedAt: Long? = null,
    val createdAt: Long
)

/** A stock purchase from a supplier (also snapshotted, see [Sale]). */
@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("productId"), Index("purchasedAt")]
)
data class Purchase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long?,
    val itemLabel: String,
    val imei1: String?,
    val imei2: String?,
    val supplierName: String,
    val supplierPhone: String,
    val quantity: Int,
    val unitCost: Long,
    val purchasedAt: Long,
    val note: String,
    val createdAt: Long
)

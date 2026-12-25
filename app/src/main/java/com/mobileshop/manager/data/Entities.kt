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
    val updatedAt: Long,
    /** Optional partner / investor in this deal (null = solo). */
    val partnerName: String? = null,
    val partnerCapital: Long = 0,
    val partnerSharePct: Int = 0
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
    val createdAt: Long,
    /** Partner deal copied from the sale form; the partner gets [partnerSharePct]% of the profit. */
    val partnerName: String? = null,
    val partnerCapital: Long = 0,
    val partnerSharePct: Int = 0,
    /** Customer ledger this sale is booked to (null = walk-in sale that was paid in full). */
    val partyId: Long? = null,
    /** How many of the sold units came back (see [SaleReturn]); the sale's money and profit count only the rest. */
    val returnedQty: Int = 0,
    /** Sales rung up together on one invoice share this number (the id of the first line); null = single-item sale. */
    val invoiceId: Long? = null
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
    val createdAt: Long,
    val partnerName: String? = null,
    val partnerCapital: Long = 0,
    val partnerSharePct: Int = 0,
    /** Supplier ledger this purchase is booked to (null = paid-in-full cash purchase, no supplier kept). */
    val partyId: Long? = null,
    /** Cached total of the non-reversed payments of this purchase; the payments table is the truth. */
    val amountPaid: Long = 0,
    /** A wrong purchase is cancelled, not deleted: it stays in history but no longer counts anywhere. */
    val voided: Boolean = false,
    val voidedAt: Long? = null
)

/** Names of partners / investors used before, so they can be picked again with one tap. */
@Entity(tableName = "partners", indices = [Index(value = ["name"], unique = true)])
data class Partner(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long
)

/** A customer returning some units of a sale. Stock goes back; any money already paid for them is refunded. */
@Entity(
    tableName = "sale_returns",
    foreignKeys = [ForeignKey(entity = Sale::class, parentColumns = ["id"], childColumns = ["saleId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("saleId")]
)
data class SaleReturn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val quantity: Int,
    /** Cash handed back to the customer at the time (0 when it only reduced what they owed). */
    val refundAmount: Long,
    val reason: String,
    val returnedAt: Long,
    val createdAt: Long
)

/** Money the shop spends that is not stock: rent, salary, electricity... Paid from an account. */
@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("accountId"), Index("spentAt")]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val amount: Long,
    val accountId: Long,
    val note: String,
    val spentAt: Long,
    val createdAt: Long,
    /** A wrong entry is cancelled, not deleted; cancelled expenses do not count anywhere. */
    val voided: Boolean = false,
    val voidedAt: Long? = null
)

/** Profit paid out to a partner for one month. Comes out of an account. */
@Entity(
    tableName = "distributions",
    foreignKeys = [ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("accountId"), Index("monthStart")]
)
data class Distribution(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partnerName: String,
    /** First millisecond of the month this payout is for. */
    val monthStart: Long,
    val amount: Long,
    val accountId: Long,
    val paidAt: Long,
    val createdAt: Long,
    val voided: Boolean = false,
    val voidedAt: Long? = null
)

/** The shop's own details, printed on every invoice and report. There is only ever one row (id = 1). */
@Entity(tableName = "shop_profile")
data class ShopProfile(
    @PrimaryKey val id: Long = 1,
    val name: String = "",
    val owner: String = "",
    val address: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val ntn: String = "",
    val footer: String = "",
    /** File name of the logo inside the app's private folder, or null. */
    val logoFile: String? = null
)

/** A person who has money invested in the shop (a capital partner). */
@Entity(tableName = "investors", indices = [Index(value = ["name"], unique = true)])
data class Investor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val createdAt: Long
)

/** Money a partner puts into the shop (INVEST) or takes back out (WITHDRAW). Moves cash in or out of an account. */
@Entity(
    tableName = "capital_entries",
    foreignKeys = [
        ForeignKey(entity = Investor::class, parentColumns = ["id"], childColumns = ["investorId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("investorId"), Index("accountId")]
)
data class CapitalEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val investorId: Long,
    val kind: String,
    val amount: Long,
    val accountId: Long,
    val effectiveAt: Long,
    val description: String,
    val createdAt: Long,
    val voided: Boolean = false,
    val voidedAt: Long? = null
)

/** Profit actually paid out to a capital partner for one month. Separate from capital withdrawals. */
@Entity(
    tableName = "investor_payouts",
    foreignKeys = [
        ForeignKey(entity = Investor::class, parentColumns = ["id"], childColumns = ["investorId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("investorId"), Index("accountId")]
)
data class InvestorPayout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val investorId: Long,
    val monthStart: Long,
    val amount: Long,
    val accountId: Long,
    val paidAt: Long,
    val createdAt: Long,
    val voided: Boolean = false,
    val voidedAt: Long? = null
)

/**
 * The instalment terms of one sale. The sale holds the price and the money received (the down payment and every
 * instalment go through the normal ledger and cash accounts); this row only adds the plan: how much is financed,
 * over how many months, from which day, and who stands guarantor. The schedule is worked out, never stored.
 */
@Entity(
    tableName = "installment_plans",
    foreignKeys = [
        ForeignKey(entity = Sale::class, parentColumns = ["id"], childColumns = ["saleId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Party::class, parentColumns = ["id"], childColumns = ["partyId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index(value = ["saleId"], unique = true), Index("partyId")]
)
data class InstallmentPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val partyId: Long,
    /** Paid on the day of sale. */
    val downPayment: Long,
    /** Sale price minus the down payment: what the instalments add up to. */
    val financed: Long,
    val months: Int,
    val firstDueAt: Long,
    val guarantorName: String,
    val guarantorPhone: String,
    /** Customer's CNIC as typed (optional, may be empty). */
    val cnic: String,
    val note: String,
    val createdAt: Long
)

/** Everything the app stores, as one unit (used for backup and restore). */
data class BackupData(
    val products: List<Product>,
    val sales: List<Sale>,
    val purchases: List<Purchase>,
    val partners: List<Partner>,
    val accounts: List<Account> = emptyList(),
    val parties: List<Party> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val saleReturns: List<SaleReturn> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val distributions: List<Distribution> = emptyList(),
    val shopProfile: ShopProfile? = null,
    val investors: List<Investor> = emptyList(),
    val capitalEntries: List<CapitalEntry> = emptyList(),
    val investorPayouts: List<InvestorPayout> = emptyList(),
    val installmentPlans: List<InstallmentPlan> = emptyList()
)

/** A place money is kept: the cash drawer or a bank / mobile-wallet account. */
@Entity(tableName = "accounts", indices = [Index(value = ["name"], unique = true)])
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** "CASH" or "BANK". */
    val type: String,
    val openingBalance: Long = 0,
    val createdAt: Long
)

/** A customer or supplier with their own running ledger. */
@Entity(tableName = "parties", indices = [Index(value = ["kind", "name"])])
data class Party(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "CUSTOMER" or "SUPPLIER". */
    val kind: String,
    val name: String,
    val phone: String = "",
    /** Customer: amount they already owed us. Supplier: amount we already owed them. */
    val openingBalance: Long = 0,
    val createdAt: Long
)

/**
 * One money movement. Rows are never edited or deleted: a mistake is corrected by a reversal row
 * (negative [amount], [reversalOf] pointing at the original) followed by a fresh entry.
 *
 * kind RECEIPT = money in from a customer, PAYOUT = money out to a supplier.
 */
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Sale::class, parentColumns = ["id"], childColumns = ["saleId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Purchase::class, parentColumns = ["id"], childColumns = ["purchaseId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Party::class, parentColumns = ["id"], childColumns = ["partyId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("accountId"), Index("saleId"), Index("purchaseId"), Index("partyId"), Index("reversalOf")]
)
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    /** Positive for a normal entry, negative for a reversal. */
    val amount: Long,
    val saleId: Long? = null,
    val purchaseId: Long? = null,
    val partyId: Long? = null,
    val accountId: Long,
    val method: String = "CASH",
    val reference: String = "",
    val note: String = "",
    val paidAt: Long,
    val createdAt: Long,
    val createdBy: String = "owner",
    val reversalOf: Long? = null
)

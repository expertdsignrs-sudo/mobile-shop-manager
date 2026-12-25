package com.mobileshop.manager.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.mobileshop.manager.domain.AccountType
import com.mobileshop.manager.domain.Costing
import com.mobileshop.manager.domain.CapitalKind
import com.mobileshop.manager.domain.ReportData
import com.mobileshop.manager.domain.InvestmentMath
import com.mobileshop.manager.domain.InvestorMonth
import com.mobileshop.manager.domain.Integrity
import com.mobileshop.manager.domain.Issue
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.PayKind
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.netQuantity
import com.mobileshop.manager.domain.PartyKind
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Installments
import com.mobileshop.manager.domain.PlanData
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.PartnerDeal
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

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
    private val accounts: AccountDao,
    private val parties: PartyDao,
    private val payments: PaymentDao,
    private val saleReturns: SaleReturnDao,
    private val expenses: ExpenseDao,
    private val distributions: DistributionDao,
    private val shopProfiles: ShopProfileDao,
    private val investors: InvestorDao,
    private val capital: CapitalDao,
    private val investorPayouts: InvestorPayoutDao,
    private val transactor: Transactor,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val writeGate: WriteGate = WriteGate.OPEN,
    private val installments: InstallmentPlanDao? = null
) {
    constructor(db: AppDatabase, writeGate: WriteGate = WriteGate.OPEN) : this(db.productDao(), db.saleDao(), db.purchaseDao(), db.partnerDao(), db.accountDao(), db.partyDao(), db.paymentDao(), db.saleReturnDao(), db.expenseDao(), db.distributionDao(), db.shopProfileDao(), db.investorDao(), db.capitalDao(), db.investorPayoutDao(), RoomTransactor(db), writeGate = writeGate, installments = db.installmentPlanDao())

    val allProducts: Flow<List<Product>> = products.observeAll()
    val allSales: Flow<List<Sale>> = sales.observeAll()
    val allPurchases: Flow<List<Purchase>> = purchases.observeAll()
    val allPartners: Flow<List<Partner>> = partners.observeAll()
    val allAccounts: Flow<List<Account>> = accounts.observeAll()
    val allParties: Flow<List<Party>> = parties.observeAll()
    val allPayments: Flow<List<Payment>> = payments.observeAll()
    val allReturns: Flow<List<SaleReturn>> = saleReturns.observeAll()
    val allExpenses: Flow<List<Expense>> = expenses.observeAll()
    val allDistributions: Flow<List<Distribution>> = distributions.observeAll()
    val shopProfile: Flow<ShopProfile?> = shopProfiles.observe()
    val allInvestors: Flow<List<Investor>> = investors.observeAll()
    val allCapital: Flow<List<CapitalEntry>> = capital.observeAll()
    val allInvestorPayouts: Flow<List<InvestorPayout>> = investorPayouts.observeAll()
    val allPlans: Flow<List<InstallmentPlan>> = installments?.observeAll() ?: flowOf(emptyList())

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
                val hasHistory = purchases.getAll().any { it.productId == id && !it.voided }
                if (conflict != null) {
                    conflict
                } else if (hasHistory && d.quantity != current.quantity) {
                    SaveResult.Rejected(Field.QUANTITY, "Stock of an item that was bought changes only through purchases, sales and returns")
                } else if (current.imei1 != null && d.quantity != current.quantity) {
                    SaveResult.Rejected(Field.QUANTITY, "Stock of a phone with an IMEI changes only through purchases, sales and returns")
                } else if (hasHistory && d.purchasePrice != current.purchasePrice) {
                    SaveResult.Rejected(Field.PURCHASE_PRICE, "The cost comes from the purchase. Cancel the purchase and record it again with the right cost")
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
    suspend fun deleteProduct(id: Long): SaveResult = write {
        val used = purchases.getAll().any { it.productId == id && !it.voided } || sales.getAll().any { it.productId == id && !it.voided }
        if (used) {
            SaveResult.Rejected(Field.PRODUCT, "This item has purchases or sales. Cancel those first (or keep the item with stock 0)")
        } else {
            products.deleteById(id)
            SaveResult.Success(id)
        }
    }

    /**
     * Cancels a purchase made by mistake: it stays in history, the stock it added is taken off, and
     * every payment made to the supplier is reversed so the supplier balance and cash follow.
     * Not possible once some of those units were sold (cancel or return those sales first).
     */
    suspend fun voidPurchase(id: Long): SaveResult = guarded {
        transactor.run {
            val p = purchases.getById(id)
            if (p == null) {
                SaveResult.Rejected(Field.PRODUCT, "Purchase not found")
            } else if (p.voided) {
                SaveResult.Rejected(Field.PRODUCT, "This purchase is already cancelled")
            } else {
                val now = clock()
                val product = p.productId?.let { products.getById(it) }
                if (product != null && product.quantity < p.quantity) {
                    SaveResult.Rejected(Field.PRODUCT, "Some of these units were already sold. Cancel or return those sales first")
                } else {
                    for (pay in payments.forPurchase(id)) {
                        if (pay.reversalOf == null && payments.findReversalOf(pay.id) == null) {
                            payments.insert(pay.copy(id = 0, amount = -pay.amount, reversalOf = pay.id, note = "Purchase cancelled", paidAt = now, createdAt = now))
                        }
                    }
                    purchases.updatePaid(id, 0L)
                    purchases.markVoided(id, now)
                    if (product != null) {
                        products.decrementStock(product.id, p.quantity, now)
                        // Nothing else uses this stock record any more: remove it so the IMEI can be entered again correctly.
                        val others = purchases.getAll().any { it.productId == product.id && it.id != id && !it.voided } ||
                            sales.getAll().any { it.productId == product.id && !it.voided }
                        if (!others && product.quantity - p.quantity == 0) products.deleteById(product.id)
                    }
                    SaveResult.Success(id)
                }
            }
        }
    }

    /* ---------------- purchases ---------------- */

    suspend fun recordPurchase(d: PurchaseData): SaveResult = guarded {
        transactor.run {
            val now = clock()
            val total = d.unitCost * d.quantity
            val paid = d.amountPaid ?: total
            val supplier = d.supplierName.trim()
            if (paid < 0L || paid > total) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Amount paid must be between 0 and the total")
            } else if (paid < total && supplier.isEmpty()) {
                SaveResult.Rejected(Field.SUPPLIER_NAME, "Enter the supplier's name when part of the amount is still owed")
            } else if (d.existingProductId == null) {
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
                        val partyId = partyFor(PartyKind.SUPPLIER, d.supplierName, d.supplierPhone, now)
                        val id = purchases.insert(
                            Purchase(
                                productId = productId, itemLabel = pd.label,
                                imei1 = pd.imei1, imei2 = pd.imei2,
                                supplierName = d.supplierName, supplierPhone = d.supplierPhone,
                                quantity = d.quantity, unitCost = d.unitCost,
                                purchasedAt = d.purchasedAt, note = d.note, createdAt = now,
                                partnerName = pd.partner?.name, partnerCapital = pd.partner?.capital ?: 0L,
                                partnerSharePct = pd.partner?.sharePct ?: 0,
                                partyId = partyId, amountPaid = paid
                            )
                        )
                        if (paid > 0L) payments.insert(newPayment(PayKind.PAYOUT, paid, null, id, partyId, d.accountId, d.method, d.reference, "", d.purchasedAt, now))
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
                    val partyId = partyFor(PartyKind.SUPPLIER, d.supplierName, d.supplierPhone, now)
                    val id = purchases.insert(
                        Purchase(
                            productId = p.id, itemLabel = p.label(), imei1 = null, imei2 = null,
                            supplierName = d.supplierName, supplierPhone = d.supplierPhone,
                            quantity = d.quantity, unitCost = d.unitCost,
                            purchasedAt = d.purchasedAt, note = d.note, createdAt = now,
                            partyId = partyId, amountPaid = paid
                        )
                    )
                    if (paid > 0L) payments.insert(newPayment(PayKind.PAYOUT, paid, null, id, partyId, d.accountId, d.method, d.reference, "", d.purchasedAt, now))
                    SaveResult.Success(id)
                }
            }
        }
    }

    /* ---------------- sales ---------------- */

    suspend fun recordSale(d: SaleData): SaveResult = guarded {
        transactor.run { saleLine(d, d.amountPaid) }
    }

    /** Thrown inside the transaction so that a failing line undoes the lines already written. */
    private class InvoiceAbort(val result: SaveResult.Rejected) : RuntimeException()

    /**
     * One invoice with several items for one customer. Everything is saved together or not at all.
     * [totalPaid] is received once for the whole invoice and is spread over the lines in order.
     */
    suspend fun recordInvoice(lines: List<SaleData>, totalPaid: Long): SaveResult = guarded {
        if (lines.isEmpty()) return@guarded SaveResult.Rejected(Field.PRODUCT, "Add at least one item")
        val total = lines.sumOf { it.unitPrice * it.quantity }
        val first = lines.first()
        if (totalPaid < 0L || totalPaid > total) return@guarded SaveResult.Rejected(Field.AMOUNT_PAID, "Amount received must be between 0 and the invoice total")
        if (totalPaid < total && !isNamedParty(first.customerName)) {
            return@guarded SaveResult.Rejected(Field.CUSTOMER_NAME, "Enter the customer's name when part of the amount is still owed")
        }
        try {
            transactor.run {
                // check stock for the whole basket first, so a shortage is reported before anything is written
                for ((pid, qty) in lines.groupBy { it.productId }.mapValues { e -> e.value.sumOf { it.quantity } }) {
                    val p = products.getById(pid) ?: throw InvoiceAbort(SaveResult.Rejected(Field.PRODUCT, "An item on this invoice no longer exists"))
                    if (p.quantity < qty) throw InvoiceAbort(SaveResult.Rejected(Field.QUANTITY, "Only ${p.quantity} of ${p.label()} in stock"))
                    if (p.imei1 != null && qty != 1) throw InvoiceAbort(SaveResult.Rejected(Field.QUANTITY, "A phone with an IMEI is sold one at a time"))
                }
                var left = totalPaid
                val ids = mutableListOf<Long>()
                for (line in lines) {
                    val lineTotal = line.unitPrice * line.quantity
                    val paid = minOf(left, lineTotal)
                    left -= paid
                    val r = saleLine(line.copy(customerName = first.customerName, customerPhone = first.customerPhone, soldAt = first.soldAt, note = first.note), paid)
                    if (r is SaveResult.Rejected) throw InvoiceAbort(r)
                    ids += (r as SaveResult.Success).id
                }
                sales.setInvoice(ids, ids.first())
                SaveResult.Success(ids.first())
            }
        } catch (e: InvoiceAbort) {
            e.result
        }
    }

    private suspend fun saleLine(d: SaleData, paid: Long): SaveResult {
        val now = clock()
        val p = products.getById(d.productId)
        return if (p == null) {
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
            } else if (paid < 0L || paid > total) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Amount received must be between 0 and the total")
            } else if (paid < total && !isNamedParty(d.customerName)) {
                SaveResult.Rejected(Field.CUSTOMER_NAME, "Enter the customer's name when part of the amount is still owed")
            } else if (products.decrementStock(p.id, d.quantity, now) == 0) {
                SaveResult.Rejected(Field.QUANTITY, "Not enough stock")
            } else {
                rememberPartner(d.partner, now)
                val partyId = partyFor(PartyKind.CUSTOMER, d.customerName, d.customerPhone, now)
                val id = sales.insert(
                    Sale(
                        productId = p.id, itemLabel = p.label(), imei1 = imei1, imei2 = imei2,
                        customerName = d.customerName, customerPhone = d.customerPhone,
                        quantity = d.quantity, unitCost = p.purchasePrice, unitPrice = d.unitPrice,
                        amountPaid = paid, soldAt = d.soldAt, note = d.note, createdAt = now,
                        partnerName = d.partner?.name, partnerCapital = d.partner?.capital ?: 0L,
                        partnerSharePct = d.partner?.sharePct ?: 0,
                        partyId = partyId
                    )
                )
                if (paid > 0L) payments.insert(newPayment(PayKind.RECEIPT, paid, id, null, partyId, d.accountId, d.method, d.reference, "", d.soldAt, now))
                SaveResult.Success(id)
            }
        }
    }

    /**
     * Sells one phone on instalments: the sale is recorded exactly like a normal sale (stock goes down, the down
     * payment is a receipt, the rest stays on the customer's ledger) and the plan is saved with it, all in one
     * transaction. Nothing is saved if any part is rejected.
     */
    suspend fun recordInstallmentSale(d: SaleData, plan: PlanData): SaveResult = guarded {
        val dao = installments ?: return@guarded SaveResult.Rejected(Field.PRODUCT, "Instalments are not available")
        transactor.run {
            val total = d.unitPrice * d.quantity
            val planProblem = Installments.planError(total, d.amountPaid, plan.months)
            if (!isNamedParty(d.customerName)) {
                SaveResult.Rejected(Field.CUSTOMER_NAME, "Enter the customer's name")
            } else if (d.customerPhone.isBlank()) {
                SaveResult.Rejected(Field.CUSTOMER_PHONE, "Enter the customer's phone so reminders can be sent")
            } else if (planProblem != null) {
                SaveResult.Rejected(Field.AMOUNT_PAID, planProblem)
            } else {
                val r = saleLine(d, d.amountPaid)
                if (r !is SaveResult.Success) {
                    r
                } else {
                    val sale = sales.getById(r.id)
                    val partyId = sale?.partyId
                    if (sale == null || partyId == null) {
                        throw IllegalStateException("The sale was saved without a customer")
                    }
                    dao.insert(
                        InstallmentPlan(
                            saleId = sale.id, partyId = partyId, downPayment = d.amountPaid, financed = total - d.amountPaid,
                            months = plan.months, firstDueAt = plan.firstDueAt,
                            guarantorName = plan.guarantorName.trim(), guarantorPhone = plan.guarantorPhone.trim(),
                            cnic = plan.cnic.trim(), note = plan.note.trim(), createdAt = clock()
                        )
                    )
                    r
                }
            }
        }
    }

    /**
     * Cancels a sale: it is kept (marked cancelled), the stock goes back on the shelf and every
     * payment received for it is reversed, so the cash account and the customer's balance follow.
     */
    suspend fun voidSale(id: Long): SaveResult = guarded {
        transactor.run {
            val s = sales.getById(id)
            if (s == null) {
                SaveResult.Rejected(Field.PRODUCT, "Sale not found")
            } else if (s.voided) {
                SaveResult.Rejected(Field.PRODUCT, "This sale is already cancelled")
            } else if (s.returnedQty > 0) {
                SaveResult.Rejected(Field.PRODUCT, "This sale already has returned items, so it cannot be cancelled")
            } else {
                val now = clock()
                for (pay in payments.forSale(id)) {
                    if (pay.reversalOf == null && payments.findReversalOf(pay.id) == null) {
                        payments.insert(pay.copy(id = 0, amount = -pay.amount, reversalOf = pay.id, note = "Sale cancelled", paidAt = now, createdAt = now))
                    }
                }
                sales.updatePaid(id, 0L)
                sales.markVoided(id, now)
                val productId = s.productId
                if (productId != null) products.incrementStock(productId, s.quantity, now)
                SaveResult.Success(id)
            }
        }
    }

    /** Records money received from a customer against a sale. */
    suspend fun receivePayment(saleId: Long, amount: Long, accountId: Long?, method: String, reference: String, note: String, paidAt: Long): SaveResult = guarded {
        transactor.run {
            val s = sales.getById(saleId)
            val total = if (s == null) 0L else Ledger.saleTotal(s)
            val outstanding = total - (s?.amountPaid ?: 0L)
            if (s == null) SaveResult.Rejected(Field.AMOUNT_PAID, "Sale not found")
            else if (s.voided) SaveResult.Rejected(Field.AMOUNT_PAID, "A cancelled sale cannot take payments")
            else if (amount <= 0L) SaveResult.Rejected(Field.AMOUNT_PAID, "Enter an amount above 0")
            else if (amount > outstanding) SaveResult.Rejected(Field.AMOUNT_PAID, "Only $outstanding is still due on this sale")
            else if (s.partyId == null && amount < outstanding) SaveResult.Rejected(Field.AMOUNT_PAID, "A walk-in sale must be paid in full")
            else {
                val now = clock()
                val pid = payments.insert(newPayment(PayKind.RECEIPT, amount, saleId, null, s.partyId, accountId, method, reference, note, paidAt, now))
                sales.updatePaid(saleId, s.amountPaid + amount)
                SaveResult.Success(pid)
            }
        }
    }

    /**
     * Older entry point: "the customer has now paid X in total". An increase is recorded as a new
     * receipt; lowering the total is not allowed here (reverse the specific payment instead).
     */
    suspend fun updatePayment(id: Long, totalPaid: Long): SaveResult = write {
        val s = sales.getById(id)
        when {
            s == null -> SaveResult.Rejected(Field.AMOUNT_PAID, "Sale not found")
            s.voided -> SaveResult.Rejected(Field.AMOUNT_PAID, "A cancelled sale cannot be changed")
            totalPaid < s.amountPaid -> SaveResult.Rejected(Field.AMOUNT_PAID, "To lower the amount received, reverse the payment instead")
            totalPaid == s.amountPaid -> SaveResult.Success(id)
            else -> receivePayment(id, totalPaid - s.amountPaid, null, "CASH", "", "", clock())
        }
    }

    /** Records money paid to a supplier against a purchase. */
    suspend fun payPurchase(purchaseId: Long, amount: Long, accountId: Long?, method: String, reference: String, note: String, paidAt: Long): SaveResult = guarded {
        transactor.run {
            val p = purchases.getById(purchaseId)
            val outstanding = if (p == null) 0L else Ledger.purchaseTotal(p) - p.amountPaid
            if (p == null) SaveResult.Rejected(Field.AMOUNT_PAID, "Purchase not found")
            else if (amount <= 0L) SaveResult.Rejected(Field.AMOUNT_PAID, "Enter an amount above 0")
            else if (amount > outstanding) SaveResult.Rejected(Field.AMOUNT_PAID, "Only $outstanding is still owed on this purchase")
            else {
                val now = clock()
                val pid = payments.insert(newPayment(PayKind.PAYOUT, amount, null, purchaseId, p.partyId, accountId, method, reference, note, paidAt, now))
                purchases.updatePaid(purchaseId, p.amountPaid + amount)
                SaveResult.Success(pid)
            }
        }
    }

    /**
     * Undoes a payment without deleting it: a negative entry is added that cancels it exactly, so
     * the history stays complete and the balances return to what they were before it.
     */
    suspend fun reversePayment(paymentId: Long, reason: String): SaveResult = guarded {
        transactor.run {
            val pay = payments.getById(paymentId)
            if (pay == null) SaveResult.Rejected(Field.AMOUNT_PAID, "Payment not found")
            else if (pay.reversalOf != null) SaveResult.Rejected(Field.AMOUNT_PAID, "A reversal cannot be reversed")
            else if (payments.findReversalOf(paymentId) != null) SaveResult.Rejected(Field.AMOUNT_PAID, "This payment was already reversed")
            else {
                val sale = pay.saleId?.let { sales.getById(it) }
                if (sale != null && sale.voided) {
                    SaveResult.Rejected(Field.AMOUNT_PAID, "This sale is cancelled")
                } else {
                    val now = clock()
                    val newPaid = if (sale != null) sale.amountPaid - PayKind.paidEffect(pay.kind, pay.amount) else 0L
                    if (sale != null && (newPaid < 0L || newPaid > Ledger.saleTotal(sale))) {
                        SaveResult.Rejected(Field.AMOUNT_PAID, "This payment cannot be reversed because of the returns on this sale")
                    } else if (sale != null && sale.partyId == null && newPaid < Ledger.saleTotal(sale)) {
                        SaveResult.Rejected(Field.AMOUNT_PAID, "A walk-in sale must stay fully paid. Cancel the sale instead")
                    } else {
                        val rid = payments.insert(pay.copy(id = 0, amount = -pay.amount, reversalOf = pay.id, note = reason.ifBlank { "Reversed" }, paidAt = now, createdAt = now))
                        if (sale != null) sales.updatePaid(sale.id, newPaid)
                        val purchase = pay.purchaseId?.let { purchases.getById(it) }
                        if (purchase != null) purchases.updatePaid(purchase.id, purchase.amountPaid - pay.amount)
                        SaveResult.Success(rid)
                    }
                }
            }
        }
    }

    /**
     * A customer brings units back. Stock goes back on the shelf; the sale (and so the customer's
     * bill, the profit and the reports) shrinks by those units. If the customer had already paid
     * more than the reduced bill, the difference is handed back as a refund from the cash account.
     */
    suspend fun returnSale(saleId: Long, quantity: Int, reason: String, accountId: Long?, returnedAt: Long): SaveResult = guarded {
        transactor.run {
            val s = sales.getById(saleId)
            if (s == null) SaveResult.Rejected(Field.QUANTITY, "Sale not found")
            else if (s.voided) SaveResult.Rejected(Field.QUANTITY, "This sale was cancelled")
            else if (quantity < 1 || quantity > s.netQuantity) {
                SaveResult.Rejected(Field.QUANTITY, if (s.netQuantity == 0) "Everything on this sale was already returned" else "Enter 1 to ${s.netQuantity}")
            } else {
                val now = clock()
                val newReturned = s.returnedQty + quantity
                val newTotal = s.unitPrice * (s.quantity - newReturned)
                val refund = maxOf(0L, s.amountPaid - newTotal)
                if (refund > 0L) {
                    payments.insert(newPayment(PayKind.REFUND, refund, saleId, null, s.partyId, accountId, "CASH", "", "Refund for returned items", returnedAt, now))
                }
                sales.applyReturn(saleId, newReturned, s.amountPaid - refund)
                saleReturns.insert(SaleReturn(saleId = saleId, quantity = quantity, refundAmount = refund, reason = reason.trim(), returnedAt = returnedAt, createdAt = now))
                val productId = s.productId
                if (productId != null) products.incrementStock(productId, quantity, now)
                SaveResult.Success(saleId)
            }
        }
    }

    /** Records money the shop spent (rent, salary...). It comes out of the chosen account. */
    suspend fun addExpense(category: String, amount: Long, accountId: Long?, note: String, spentAt: Long): SaveResult = guarded {
        transactor.run {
            val cat = category.trim()
            if (cat.isEmpty()) SaveResult.Rejected(Field.CATEGORY, "Choose or type a category")
            else if (cat.length > 40) SaveResult.Rejected(Field.CATEGORY, "Category is too long")
            else if (amount <= 0L) SaveResult.Rejected(Field.AMOUNT_PAID, "Enter an amount above 0")
            else {
                val now = clock()
                SaveResult.Success(expenses.insert(Expense(category = cat, amount = amount, accountId = accountOrDefault(accountId, now), note = note.trim(), spentAt = spentAt, createdAt = now)))
            }
        }
    }

    /** Cancels a wrong expense: it stays in history but no longer counts, and the money returns to the account. */
    suspend fun voidExpense(id: Long): SaveResult = write {
        if (expenses.markVoided(id, clock()) == 0) SaveResult.Rejected(Field.AMOUNT_PAID, "Expense not found or already cancelled") else SaveResult.Success(id)
    }

    /** Pays a partner (part of) what the month's net profit gives them. Cannot pay more than is still due. */
    suspend fun payPartner(partnerName: String, monthStart: Long, amount: Long, accountId: Long?, paidAt: Long): SaveResult = guarded {
        transactor.run {
            val range = ProfitMath.monthRange(monthStart)
            val report = ProfitMath.month(range, sales.getAll(), expenses.getAll(), distributions.getAll(), saleReturns.getAll())
            val line = report.partners.firstOrNull { it.name == partnerName }
            if (line == null) SaveResult.Rejected(Field.PARTNER_NAME, "This partner has no profit share in that month")
            else if (amount <= 0L) SaveResult.Rejected(Field.AMOUNT_PAID, "Enter an amount above 0")
            else if (amount > line.remaining) SaveResult.Rejected(Field.AMOUNT_PAID, "Only ${maxOf(0L, line.remaining)} is still due to this partner for the month")
            else {
                val now = clock()
                SaveResult.Success(distributions.insert(Distribution(partnerName = partnerName, monthStart = range.startInclusive, amount = amount, accountId = accountOrDefault(accountId, now), paidAt = paidAt, createdAt = now)))
            }
        }
    }

    suspend fun voidPartnerPayout(id: Long): SaveResult = write {
        if (distributions.markVoided(id, clock()) == 0) SaveResult.Rejected(Field.AMOUNT_PAID, "Payout not found or already cancelled") else SaveResult.Success(id)
    }


    /** One consistent snapshot of everything the reports need. */
    suspend fun reportData(): ReportData = transactor.run {
        ReportData(
            products.getAll(), sales.getAll(), purchases.getAll(), parties.getAll(), payments.getAll(), accounts.getAll(),
            saleReturns.getAll(), expenses.getAll(), distributions.getAll(), investors.getAll(), capital.getAll(), investorPayouts.getAll()
        )
    }

    suspend fun shopProfileNow(): ShopProfile? = shopProfiles.get()

    /* ---------------- shop profile ---------------- */

    suspend fun saveShopProfile(profile: ShopProfile): SaveResult = write {
        if (profile.name.trim().isEmpty()) {
            SaveResult.Rejected(Field.PARTNER_NAME, "Enter the shop name")
        } else {
            shopProfiles.save(profile.copy(id = 1, name = profile.name.trim(), owner = profile.owner.trim(), address = profile.address.trim(), phone = profile.phone.trim(), whatsapp = profile.whatsapp.trim(), ntn = profile.ntn.trim(), footer = profile.footer.trim()))
            SaveResult.Success(1L)
        }
    }

    /* ---------------- capital partners ---------------- */

    /** Adds a partner. A first investment above 0 is booked as an INVEST entry that brings cash into [accountId]. */
    suspend fun addInvestor(name: String, phone: String, initial: Long, accountId: Long?, at: Long): SaveResult = guarded {
        transactor.run {
            val n = name.trim()
            if (n.isEmpty()) SaveResult.Rejected(Field.PARTNER_NAME, "Enter the partner's name")
            else if (n.length > 60) SaveResult.Rejected(Field.PARTNER_NAME, "Partner name is too long (max 60 characters)")
            else if (initial < 0L) SaveResult.Rejected(Field.PARTNER_CAPITAL, "Investment cannot be negative")
            else if (investors.findByName(n) != null) SaveResult.Rejected(Field.PARTNER_NAME, "A partner with this name already exists")
            else {
                val now = clock()
                val id = investors.insert(Investor(name = n, phone = phone.trim(), createdAt = now))
                if (initial > 0L) {
                    capital.insert(CapitalEntry(investorId = id, kind = CapitalKind.INVEST, amount = initial, accountId = accountOrDefault(accountId, now), effectiveAt = at, description = "Initial investment", createdAt = now))
                }
                SaveResult.Success(id)
            }
        }
    }

    /** Partner puts in more money ([invest] = true) or takes some back. A withdrawal cannot exceed the partner's capital. */
    suspend fun changeCapital(investorId: Long, invest: Boolean, amount: Long, accountId: Long?, at: Long, description: String): SaveResult = guarded {
        transactor.run {
            val inv = investors.getById(investorId)
            if (inv == null) SaveResult.Rejected(Field.PARTNER_NAME, "Partner not found")
            else if (amount <= 0L) SaveResult.Rejected(Field.PARTNER_CAPITAL, "Enter an amount above 0")
            else {
                val now = clock()
                val current = InvestmentMath.currentCapital(investorId, capital.getAll())
                if (!invest && amount > current) {
                    SaveResult.Rejected(Field.PARTNER_CAPITAL, "Only $current is invested by this partner")
                } else {
                    val acc = accountOrDefault(accountId, now)
                    val cash = Ledger.accountBalance(accounts.getById(acc)!!, payments.getAll(), expenses.getAll(), distributions.getAll(), capital.getAll(), investorPayouts.getAll())
                    if (!invest && amount > cash) {
                        SaveResult.Rejected(Field.PARTNER_CAPITAL, "That account only has $cash")
                    } else {
                        val desc = description.trim().ifEmpty { if (invest) "Investment increased" else "Investment withdrawn" }
                        SaveResult.Success(capital.insert(CapitalEntry(investorId = investorId, kind = if (invest) CapitalKind.INVEST else CapitalKind.WITHDRAW, amount = amount, accountId = acc, effectiveAt = at, description = desc, createdAt = now)))
                    }
                }
            }
        }
    }

    /** Cancels a capital entry made by mistake. Rejected if it would leave a partner with negative capital. */
    suspend fun voidCapitalEntry(id: Long): SaveResult = write {
        val all = capital.getAll()
        val e = all.firstOrNull { it.id == id }
        if (e == null || e.voided) {
            SaveResult.Rejected(Field.PARTNER_CAPITAL, "Entry not found or already cancelled")
        } else if (InvestmentMath.currentCapital(e.investorId, all.filter { it.id != id }) < 0L) {
            SaveResult.Rejected(Field.PARTNER_CAPITAL, "Cancelling this would leave the partner with negative capital")
        } else {
            capital.markVoided(id, clock())
            SaveResult.Success(id)
        }
    }

    /** The profit pool for a month: net profit after expenses and after per-deal partners' shares. */
    private suspend fun investorMonth(monthStart: Long): InvestorMonth {
        val range = ProfitMath.monthRange(monthStart)
        val report = ProfitMath.month(range, sales.getAll(), expenses.getAll(), distributions.getAll(), saleReturns.getAll())
        return InvestmentMath.month(range, report.shopShare, investors.getAll(), capital.getAll(), investorPayouts.getAll())
    }

    /** Pays a capital partner (part of) the profit of a month. Cannot exceed what is still due; never touches capital. */
    suspend fun payInvestorProfit(investorId: Long, monthStart: Long, amount: Long, accountId: Long?, paidAt: Long): SaveResult = guarded {
        transactor.run {
            val line = investorMonth(monthStart).lines.firstOrNull { it.investor.id == investorId }
            if (line == null) SaveResult.Rejected(Field.PARTNER_NAME, "This partner has no share in that month")
            else if (amount <= 0L) SaveResult.Rejected(Field.AMOUNT_PAID, "Enter an amount above 0")
            else if (amount > line.remaining) SaveResult.Rejected(Field.AMOUNT_PAID, "Only ${maxOf(0L, line.remaining)} is still due to this partner for the month")
            else {
                val now = clock()
                SaveResult.Success(investorPayouts.insert(InvestorPayout(investorId = investorId, monthStart = ProfitMath.monthRange(monthStart).startInclusive, amount = amount, accountId = accountOrDefault(accountId, now), paidAt = paidAt, createdAt = now)))
            }
        }
    }

    suspend fun voidInvestorPayout(id: Long): SaveResult = write {
        if (investorPayouts.markVoided(id, clock()) == 0) SaveResult.Rejected(Field.AMOUNT_PAID, "Payout not found or already cancelled") else SaveResult.Success(id)
    }

    /** Adds a cash, bank or wallet account with the money already in it. Names are unique. */
    suspend fun addAccount(name: String, type: String, opening: Long): SaveResult = guarded {
        transactor.run {
            val n = name.trim()
            if (n.isEmpty()) SaveResult.Rejected(Field.PARTNER_NAME, "Enter the account name")
            else if (n.length > 40) SaveResult.Rejected(Field.PARTNER_NAME, "Account name is too long (max 40 characters)")
            else if (type != AccountType.CASH && type != AccountType.BANK) SaveResult.Rejected(Field.PARTNER_NAME, "Choose cash or bank")
            else if (accounts.getAll().any { it.name.equals(n, ignoreCase = true) }) SaveResult.Rejected(Field.PARTNER_NAME, "An account with this name already exists")
            else SaveResult.Success(accounts.insert(Account(name = n, type = type, openingBalance = opening, createdAt = clock())))
        }
    }

    /** Sets the money an account already held when the app started being used. */
    suspend fun setAccountOpening(accountId: Long, opening: Long): SaveResult = write {
        if (accounts.setOpening(accountId, opening) == 0) SaveResult.Rejected(Field.PARTNER_NAME, "Account not found") else SaveResult.Success(accountId)
    }

    /** Sets the opening balance of a customer / supplier (money carried in). */
    suspend fun setPartyOpening(partyId: Long, opening: Long): SaveResult = write {
        if (parties.setOpening(partyId, opening) == 0) SaveResult.Rejected(Field.PRODUCT, "Not found") else SaveResult.Success(partyId)
    }

    /** Looks at every record and reports anything where two places disagree. Empty = all consistent. */
    suspend fun integrityIssues(): List<Issue> = transactor.run {
        Integrity.check(products.getAll(), sales.getAll(), purchases.getAll(), accounts.getAll(), parties.getAll(), payments.getAll(), saleReturns.getAll(), expenses.getAll(), distributions.getAll(), investors.getAll(), capital.getAll())
    }

    /* ---------------- backup ---------------- */

    /** A consistent copy of every record, read inside one transaction. */
    suspend fun exportAll(): BackupData = transactor.run {
        BackupData(products.getAll(), sales.getAll(), purchases.getAll(), partners.getAll(), accounts.getAll(), parties.getAll(), payments.getAll(), saleReturns.getAll(), expenses.getAll(), distributions.getAll(), shopProfiles.get(), investors.getAll(), capital.getAll(), investorPayouts.getAll(), installments?.getAll() ?: emptyList())
    }

    /**
     * Replaces everything with the contents of a backup. It all happens in one transaction: if any
     * record is rejected the shop's current data is left exactly as it was.
     */
    suspend fun restoreAll(data: BackupData): SaveResult =
        blocked() ?: try {
            transactor.run {
                val productIds = data.products.map { it.id }.toSet()
                installments?.deleteAll()
                investorPayouts.deleteAll()
                capital.deleteAll()
                investors.deleteAll()
                shopProfiles.deleteAll()
                distributions.deleteAll()
                expenses.deleteAll()
                payments.deleteAll()
                saleReturns.deleteAll()
                sales.deleteAll()
                purchases.deleteAll()
                products.deleteAll()
                partners.deleteAll()
                parties.deleteAll()
                accounts.deleteAll()
                accounts.insertAll(data.accounts)
                parties.insertAll(data.parties)
                products.insertAll(data.products)
                sales.insertAll(data.sales.map { if (it.productId != null && it.productId !in productIds) it.copy(productId = null) else it })
                purchases.insertAll(data.purchases.map { if (it.productId != null && it.productId !in productIds) it.copy(productId = null) else it })
                partners.insertAll(data.partners)
                saleReturns.insertAll(data.saleReturns)
                expenses.insertAll(data.expenses)
                data.shopProfile?.let { shopProfiles.save(it) }
                investors.insertAll(data.investors)
                capital.insertAll(data.capitalEntries)
                investorPayouts.insertAll(data.investorPayouts)
                distributions.insertAll(data.distributions)
                payments.insertAll(data.payments)
                installments?.insertAll(data.installmentPlans)
                SaveResult.Success()
            }
        } catch (e: SQLiteConstraintException) {
            SaveResult.Rejected(Field.PRODUCT, "The backup has duplicate records (for example the same IMEI twice) - nothing was changed")
        }

    /* ---------------- helpers ---------------- */

    /** Read-only mode: a rejection for every write while the account does not allow changes. */
    private fun blocked(): SaveResult.Rejected? =
        if (writeGate.canWrite()) null else SaveResult.Rejected(Field.ACCOUNT, WriteGate.MESSAGE)

    /** A write that does not need the IMEI backstop: checks the gate, then runs in one transaction. */
    private suspend fun write(block: suspend () -> SaveResult): SaveResult = blocked() ?: transactor.run(block)

    /** Backstop: the unique indexes also reject a duplicate IMEI if a race ever got past the checks. */
    private suspend fun guarded(block: suspend () -> SaveResult): SaveResult =
        try {
            blocked() ?: block()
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

    private fun isNamedParty(name: String): Boolean = name.isNotBlank() && !name.trim().equals(Validators.WALK_IN, ignoreCase = true)

    /** Finds or creates the customer/supplier ledger entry. Walk-in / unnamed means no ledger. */
    private suspend fun partyFor(kind: String, name: String, phone: String, now: Long): Long? {
        if (!isNamedParty(name)) return null
        val n = name.trim()
        val ph = phone.trim()
        return parties.find(kind, n, ph)?.id ?: parties.insert(Party(kind = kind, name = n, phone = ph, openingBalance = 0L, createdAt = now))
    }

    /** The cash account is created on first use so a new shop works without any setup. */
    private suspend fun accountOrDefault(accountId: Long?, now: Long): Long {
        if (accountId != null) accounts.getById(accountId)?.let { return it.id }
        return accounts.firstCash()?.id ?: accounts.insert(Account(name = "Cash", type = AccountType.CASH, openingBalance = 0L, createdAt = now))
    }

    private suspend fun newPayment(
        kind: String, amount: Long, saleId: Long?, purchaseId: Long?, partyId: Long?,
        accountId: Long?, method: String, reference: String, note: String, paidAt: Long, now: Long
    ) = Payment(
        kind = kind, amount = amount, saleId = saleId, purchaseId = purchaseId, partyId = partyId,
        accountId = accountOrDefault(accountId, now), method = method, reference = reference.trim(),
        note = note.trim(), paidAt = paidAt, createdAt = now
    )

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

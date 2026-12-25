package com.mobileshop.manager.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mobileshop.manager.data.Account
import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.domain.MonthReport
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.data.BackupCrypto
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.domain.AccountBalance
import com.mobileshop.manager.domain.Issue
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.PartyBalance
import com.mobileshop.manager.data.BackupData
import com.mobileshop.manager.data.BackupException
import com.mobileshop.manager.data.Partner
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.security.BackupPrefs
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.DashboardStats
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.ProductInput
import com.mobileshop.manager.domain.PurchaseInput
import com.mobileshop.manager.domain.PurchaseMode
import com.mobileshop.manager.domain.ReportPeriod
import com.mobileshop.manager.domain.PeriodMath
import com.mobileshop.manager.domain.SaleInput
import com.mobileshop.manager.domain.AccountType
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val WhileVisible = SharingStarted.WhileSubscribed(5_000)

/** `null` while the first database read is still loading. */

/** Money position taken from the ledgers: what is in cash/bank, what customers owe, what is owed to suppliers. */
data class LedgerStats(val cashAndBank: Long, val receivable: Long, val payable: Long)

class DashboardViewModel(repo: ShopRepository) : ViewModel() {
    val stats: StateFlow<DashboardStats?> =
        combine(repo.allProducts, repo.allSales, repo.allPurchases) { p, s, pu -> Calc.dashboard(p, s, pu) as DashboardStats? }
            .stateIn(viewModelScope, WhileVisible, null)

    val ledger: StateFlow<LedgerStats?> =
        combine(
            combine(repo.allAccounts, repo.allParties, repo.allSales) { a, pa, s -> Triple(a, pa, s) },
            combine(repo.allPurchases, repo.allPayments, repo.allExpenses, repo.allDistributions) { pu, pay, ex, di -> listOf(pu, pay, ex, di) },
            combine(repo.allCapital, repo.allInvestorPayouts) { c, ip -> Pair(c, ip) }
        ) { (a, pa, s), rest, (cap, ip) ->
            @Suppress("UNCHECKED_CAST")
            val pu = rest[0] as List<Purchase>
            @Suppress("UNCHECKED_CAST")
            val pay = rest[1] as List<Payment>
            @Suppress("UNCHECKED_CAST")
            val ex = rest[2] as List<Expense>
            @Suppress("UNCHECKED_CAST")
            val di = rest[3] as List<Distribution>
            LedgerStats(
                Ledger.accountBalances(a, pay, ex, di, cap, ip).sumOf { it.balance },
                Ledger.totalReceivable(pa, s, pay),
                Ledger.totalPayable(pa, pu, pay)
            ) as LedgerStats?
        }.stateIn(viewModelScope, WhileVisible, null)

    /** This month's net profit for the dashboard. */
    val thisMonth: StateFlow<MonthReport?> =
        combine(repo.allSales, repo.allExpenses, repo.allDistributions, repo.allReturns) { s, e, d, r ->
            ProfitMath.month(ProfitMath.monthRange(System.currentTimeMillis()), s, e, d, r) as MonthReport?
        }.stateIn(viewModelScope, WhileVisible, null)
}

class ProfitViewModel(private val repo: ShopRepository) : ViewModel() {
    var anchor by mutableStateOf(System.currentTimeMillis())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val data: StateFlow<ProfitState?> =
        combine(repo.allSales, repo.allExpenses, repo.allDistributions, repo.allReturns) { s, e, d, r -> listOf(s, e, d, r) }
            .combine(snapshotFlow { anchor }) { l, a ->
                @Suppress("UNCHECKED_CAST") val s = l[0] as List<Sale>
                @Suppress("UNCHECKED_CAST") val e = l[1] as List<Expense>
                @Suppress("UNCHECKED_CAST") val d = l[2] as List<Distribution>
                @Suppress("UNCHECKED_CAST") val r = l[3] as List<com.mobileshop.manager.data.SaleReturn>
                val range = ProfitMath.monthRange(a)
                ProfitState(ProfitMath.month(range, s, e, d, r), e.filter { it.spentAt in range }, d.filter { it.monthStart == range.startInclusive }) as ProfitState?
            }.stateIn(viewModelScope, WhileVisible, null)

    fun shift(steps: Int) { anchor = PeriodMath.shift(ReportPeriod.MONTH, anchor, steps) }
    fun consumeMessage() { message = null }

    private fun write(block: suspend () -> SaveResult) {
        viewModelScope.launch {
            val r = try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Something went wrong - nothing was changed")
            }
            if (r is SaveResult.Rejected) message = r.errors.values.firstOrNull()
        }
    }

    fun addExpense(category: String, amount: Long, note: String) =
        write { repo.addExpense(category, amount, null, note, minOf(System.currentTimeMillis(), PeriodMath.rangeFor(ReportPeriod.MONTH, anchor).endExclusive - 1)) }
    fun voidExpense(id: Long) = write { repo.voidExpense(id) }
    fun payPartner(name: String, monthStart: Long, amount: Long) =
        write { repo.payPartner(name, monthStart, amount, null, System.currentTimeMillis()) }
    fun voidPayout(id: Long) = write { repo.voidPartnerPayout(id) }
}

data class ProfitState(val report: MonthReport, val expenses: List<Expense>, val payouts: List<Distribution>)

class AccountsViewModel(private val repo: ShopRepository) : ViewModel() {
    /** Creates a cash or bank account. [onDone] gets null on success, otherwise the reason. */
    fun addAccount(name: String, bank: Boolean, opening: Long, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val r = repo.addAccount(name, if (bank) AccountType.BANK else AccountType.CASH, opening)
            onDone((r as? SaveResult.Rejected)?.errors?.values?.firstOrNull())
        }
    }

    fun setOpening(accountId: Long, opening: Long, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val r = repo.setAccountOpening(accountId, opening)
            onDone((r as? SaveResult.Rejected)?.errors?.values?.firstOrNull())
        }
    }

    val state: StateFlow<AccountsState?> =
        combine(
            combine(repo.allAccounts, repo.allParties, repo.allSales) { a, pa, s -> Triple(a, pa, s) },
            combine(repo.allPurchases, repo.allPayments, repo.allReturns) { pu, pay, ret -> Triple(pu, pay, ret) },
            combine(repo.allExpenses, repo.allDistributions, repo.allCapital, repo.allInvestorPayouts) { ex, di, cap, ip -> listOf(ex, di, cap, ip) }
        ) { (a, pa, s), (pu, pay, ret), extra ->
            @Suppress("UNCHECKED_CAST")
            val ex = extra[0] as List<Expense>
            @Suppress("UNCHECKED_CAST")
            val di = extra[1] as List<Distribution>
            @Suppress("UNCHECKED_CAST")
            val cap = extra[2] as List<CapitalEntry>
            @Suppress("UNCHECKED_CAST")
            val ip = extra[3] as List<InvestorPayout>
            AccountsState(a, Ledger.accountBalances(a, pay, ex, di, cap, ip), Ledger.partyBalances(pa, s, pu, pay), pa, s, pu, pay, ret, ex) as AccountsState?
        }.stateIn(viewModelScope, WhileVisible, null)

    var message by mutableStateOf<String?>(null)
        private set
    var checkResult by mutableStateOf<List<Issue>?>(null)
        private set

    fun consumeMessage() { message = null }
    fun closeCheck() { checkResult = null }

    fun reverse(paymentId: Long, reason: String) {
        viewModelScope.launch {
            val r = try { repo.reversePayment(paymentId, reason) } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Something went wrong - nothing was changed")
            }
            message = if (r is SaveResult.Rejected) r.errors.values.firstOrNull() else "Payment reversed"
        }
    }

    fun runCheck() {
        viewModelScope.launch {
            checkResult = try { repo.integrityIssues() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                listOf(Issue("Check", "Could not read the data: ${e.message}"))
            }
        }
    }
}

data class AccountsState(
    val accounts: List<Account>,
    val accountBalances: List<AccountBalance>,
    val partyBalances: List<PartyBalance>,
    val parties: List<Party>,
    val sales: List<Sale>,
    val purchases: List<Purchase>,
    val payments: List<Payment>,
    val returns: List<com.mobileshop.manager.data.SaleReturn> = emptyList(),
    val expenses: List<Expense> = emptyList()
)

class InventoryViewModel(repo: ShopRepository) : ViewModel() {
    val products: StateFlow<List<Product>?> =
        repo.allProducts.map<List<Product>, List<Product>?> { it }.stateIn(viewModelScope, WhileVisible, null)
}

class PurchasesViewModel(private val repo: ShopRepository) : ViewModel() {
    val purchases: StateFlow<List<Purchase>?> =
        repo.allPurchases.map<List<Purchase>, List<Purchase>?> { it }.stateIn(viewModelScope, WhileVisible, null)

    var message by mutableStateOf<String?>(null)
        private set

    fun consumeMessage() { message = null }

    fun pay(purchaseId: Long, amount: Long) {
        viewModelScope.launch {
            val r = try {
                repo.payPurchase(purchaseId, amount, null, "CASH", "", "", System.currentTimeMillis())
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Something went wrong - nothing was changed")
            }
            if (r is SaveResult.Rejected) message = r.errors.values.firstOrNull()
        }
    }

    fun cancel(purchaseId: Long) {
        viewModelScope.launch {
            val r = try { repo.voidPurchase(purchaseId) } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.PRODUCT, "Something went wrong - nothing was changed")
            }
            if (r is SaveResult.Rejected) message = r.errors.values.firstOrNull()
        }
    }
}

class SalesViewModel(private val repo: ShopRepository) : ViewModel() {
    val sales: StateFlow<List<Sale>?> =
        repo.allSales.map<List<Sale>, List<Sale>?> { it }.stateIn(viewModelScope, WhileVisible, null)

    var message by mutableStateOf<String?>(null)
        private set

    fun consumeMessage() { message = null }

    /** The invoice a sale belongs to, built from saved records, and the shop details to print on it. */
    suspend fun invoiceFor(saleId: Long): Pair<com.mobileshop.manager.domain.Invoice, com.mobileshop.manager.data.ShopProfile?>? {
        val d = repo.reportData()
        val sale = d.sales.firstOrNull { it.id == saleId } ?: return null
        return com.mobileshop.manager.domain.InvoiceBuilder.forSale(sale, d.sales, d.payments, d.parties) to repo.shopProfileNow()
    }

    fun reportProblem(text: String) { message = text }

    fun cancelSale(id: Long) = launchWrite { repo.voidSale(id) }

    fun returnItems(id: Long, quantity: Int, reason: String) =
        launchWrite { repo.returnSale(id, quantity, reason, null, System.currentTimeMillis()) }

    fun receive(id: Long, amount: Long) =
        launchWrite { repo.receivePayment(id, amount, null, "CASH", "", "", System.currentTimeMillis()) }

    private fun launchWrite(block: suspend () -> SaveResult) {
        viewModelScope.launch {
            val result = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Rejected(Field.PRODUCT, "Something went wrong - nothing was changed")
            }
            if (result is SaveResult.Rejected) message = result.errors.values.firstOrNull()
        }
    }
}

class ReportsViewModel(repo: ShopRepository) : ViewModel() {
    val sales: StateFlow<List<Sale>?> =
        repo.allSales.map<List<Sale>, List<Sale>?> { it }.stateIn(viewModelScope, WhileVisible, null)
    val purchases: StateFlow<List<Purchase>?> =
        repo.allPurchases.map<List<Purchase>, List<Purchase>?> { it }.stateIn(viewModelScope, WhileVisible, null)

    var period by mutableStateOf(ReportPeriod.DAY)
        private set
    var anchor by mutableStateOf(System.currentTimeMillis())
        private set

    fun selectPeriod(p: ReportPeriod) { period = p; anchor = System.currentTimeMillis() }
    fun step(steps: Int) { anchor = PeriodMath.shift(period, anchor, steps) }
    fun today() { anchor = System.currentTimeMillis() }
}

/* ---------------------------------------------------------------------------------------------
 * Form view models keep the typed text in Compose state, so it survives screen rotation.
 * ------------------------------------------------------------------------------------------- */

class ProductFormViewModel(private val repo: ShopRepository, val productId: Long) : ViewModel() {
    val isEditing: Boolean = productId > 0L

    /** Partner names used before, for one-tap picking. */
    val partners: StateFlow<List<Partner>> =
        repo.allPartners.stateIn(viewModelScope, WhileVisible, emptyList())

    var input by mutableStateOf(ProductInput())
        private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap())
        private set
    var loading by mutableStateOf(isEditing)
        private set
    var notFound by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    init {
        if (isEditing) {
            viewModelScope.launch {
                val p = repo.getProduct(productId)
                if (p == null) notFound = true else input = p.toInput()
                loading = false
            }
        }
    }

    fun edit(field: Field, transform: (ProductInput) -> ProductInput) {
        input = transform(input)
        errors = errors - field
    }

    fun consumeMessage() { message = null }

    fun save(onSaved: () -> Unit) {
        if (saving) return
        when (val v = Validators.validateProduct(input)) {
            is Validated.Invalid -> errors = v.errors
            is Validated.Valid -> {
                saving = true
                viewModelScope.launch {
                    val result = try {
                        if (isEditing) repo.updateProduct(productId, v.value) else repo.addProduct(v.value)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SaveResult.Rejected(Field.PRODUCT, "Could not save - nothing was changed. Please try again.")
                    }
                    saving = false
                    when (result) {
                        is SaveResult.Success -> onSaved()
                        is SaveResult.Rejected -> { errors = result.errors; message = result.errors.values.firstOrNull() }
                    }
                }
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (!isEditing || saving) return
        saving = true
        viewModelScope.launch {
            try {
                val r = repo.deleteProduct(productId)
                saving = false
                when (r) {
                    is SaveResult.Success -> onDeleted()
                    is SaveResult.Rejected -> message = r.errors.values.firstOrNull() ?: "Could not delete"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                saving = false
                message = "Could not delete - nothing was changed."
            }
        }
    }

    private fun Product.toInput() = ProductInput(
        brand = brand, model = model,
        ram = if (ramGb > 0) ramGb.toString() else "", storage = if (storageGb > 0) storageGb.toString() else "",
        colour = colour, imei1 = imei1.orEmpty(), imei2 = imei2.orEmpty(),
        purchasePrice = purchasePrice.toString(),
        sellingPrice = if (sellingPrice > 0) sellingPrice.toString() else "",
        quantity = quantity.toString(),
        partnerName = partnerName.orEmpty(),
        partnerCapital = if (partnerCapital > 0) partnerCapital.toString() else "",
        partnerShare = if (partnerSharePct > 0) partnerSharePct.toString() else ""
    )
}

/** One item on a multi-item invoice. */
data class CartLine(val data: SaleData, val label: String)

class SaleFormViewModel(private val repo: ShopRepository, private val presetProductId: Long = 0L) : ViewModel() {
    val accounts: StateFlow<List<Account>> =
        repo.allAccounts.stateIn(viewModelScope, WhileVisible, emptyList())

    val partners: StateFlow<List<Partner>> =
        repo.allPartners.stateIn(viewModelScope, WhileVisible, emptyList())

    /** True while the "partner deal" switch is on. */
    var partnerOn by mutableStateOf(false)
        private set

    init {
        // One-tap sell: the phone chosen on the Stock screen is already selected.
        if (presetProductId > 0L) {
            viewModelScope.launch {
                val p = repo.getProduct(presetProductId)
                if (p != null && p.quantity > 0) select(p)
            }
        }
    }

    fun switchPartner(on: Boolean) {
        partnerOn = on
        if (!on) input = input.copy(partnerName = "", partnerCapital = "", partnerShare = "")
        errors = errors - Field.PARTNER_NAME - Field.PARTNER_CAPITAL - Field.PARTNER_SHARE
    }

    /** The partner's cut of the profit for the amounts typed so far (null if not enough is entered). */
    val partnerShareAmount: Long?
        get() {
            val pr = profit ?: return null
            if (!partnerOn || input.partnerName.isBlank()) return null
            val pct = input.partnerShare.toIntOrNull() ?: return null
            if (pct !in 1..99) return null
            return pr * pct / 100
        }

    /** Only items that can actually be sold. */
    val products: StateFlow<List<Product>?> =
        repo.allProducts.map<List<Product>, List<Product>?> { list -> list.filter { it.quantity > 0 } }
            .stateIn(viewModelScope, WhileVisible, null)

    var input by mutableStateOf(SaleInput())
        private set
    var selected by mutableStateOf<Product?>(null)
        private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap())
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    val total: Long?
        get() {
            val q = input.quantity.toIntOrNull() ?: return null
            val p = Validators.parseMoney(input.unitPrice) ?: return null
            return q.toLong() * p
        }

    val profit: Long?
        get() {
            val t = total ?: return null
            val s = selected ?: return null
            val q = input.quantity.toIntOrNull() ?: return null
            return t - s.purchasePrice * q
        }

    fun select(p: Product) {
        selected = p
        input = input.copy(
            productId = p.id, quantity = "1", imei = "",
            unitPrice = if (p.sellingPrice > 0) p.sellingPrice.toString() else "",
            // the partner chosen when buying carries over to the sale (and can be changed)
            partnerName = p.partnerName.orEmpty(),
            partnerCapital = if (p.partnerCapital > 0) p.partnerCapital.toString() else "",
            partnerShare = if (p.partnerSharePct > 0) p.partnerSharePct.toString() else ""
        )
        partnerOn = p.partnerName != null
        errors = errors - Field.PRODUCT - Field.QUANTITY - Field.UNIT_PRICE
    }

    fun edit(field: Field, transform: (SaleInput) -> SaleInput) {
        input = transform(input)
        errors = errors - field
    }

    fun consumeMessage() { message = null }

    /** Items already added to this invoice (shown above the buyer details). */
    val cart = mutableStateListOf<CartLine>()

    val cartTotal: Long get() = cart.sumOf { it.data.unitPrice * it.data.quantity }

    fun removeFromCart(index: Int) { if (index in cart.indices) cart.removeAt(index) }

    /** Puts the item on the form onto the invoice and clears the item fields for the next one. */
    fun addToCart() {
        val s = selected
        if (s == null) { errors = errors + (Field.PRODUCT to "Choose the phone being sold"); return }
        when (val v = Validators.validateSale(input.copy(paymentStatus = PaymentStatus.PAID))) {
            is Validated.Invalid -> errors = v.errors
            is Validated.Valid -> {
                val used = cart.filter { it.data.productId == s.id }.sumOf { it.data.quantity }
                if (s.imei1 != null && used > 0) {
                    errors = errors + (Field.PRODUCT to "This phone is already on the invoice")
                    return
                }
                if (used + v.value.quantity > s.quantity) {
                    errors = errors + (Field.QUANTITY to "Only ${s.quantity} in stock")
                    return
                }
                cart.add(CartLine(v.value, s.label()))
                selected = null
                input = input.copy(productId = null, quantity = "1", imei = "", unitPrice = "", partnerName = "", partnerCapital = "", partnerShare = "")
                partnerOn = false
                errors = emptyMap()
            }
        }
    }

    private fun Product.label(): String = Labels.product(brand, model, ramGb, storageGb, colour)

    private fun saveInvoice(onSaved: () -> Unit) {
        val lines = cart.map { it.data }.toMutableList()
        if (selected != null) {
            when (val v = Validators.validateSale(input.copy(paymentStatus = PaymentStatus.PAID))) {
                is Validated.Invalid -> { errors = v.errors; return }
                is Validated.Valid -> lines += v.value
            }
        }
        val total = lines.sumOf { it.unitPrice * it.quantity }
        val paid: Long = when (input.paymentStatus) {
            PaymentStatus.PAID -> total
            PaymentStatus.PENDING -> 0L
            PaymentStatus.PARTIAL -> {
                val p = Validators.parseMoney(input.amountPaid)
                if (p == null || p <= 0L || p >= total) {
                    errors = errors + (Field.AMOUNT_PAID to "Enter an amount received that is below the invoice total ($total)")
                    return
                }
                p
            }
        }
        val name = input.customerName.trim().ifEmpty { Validators.WALK_IN }
        val fixed = lines.map { it.copy(customerName = name, customerPhone = input.customerPhone.trim(), soldAt = input.soldAt, note = input.note.trim()) }
        saving = true
        viewModelScope.launch {
            val result = try {
                repo.recordInvoice(fixed, paid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Rejected(Field.PRODUCT, "Could not save the invoice - nothing was changed. Please try again.")
            }
            saving = false
            when (result) {
                is SaveResult.Success -> onSaved()
                is SaveResult.Rejected -> { errors = result.errors; message = result.errors.values.firstOrNull() }
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        if (saving) return
        if (cart.isNotEmpty()) { saveInvoice(onSaved); return }
        when (val v = Validators.validateSale(input)) {
            is Validated.Invalid -> errors = v.errors
            is Validated.Valid -> {
                saving = true
                viewModelScope.launch {
                    val result = try {
                        repo.recordSale(v.value)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SaveResult.Rejected(Field.PRODUCT, "Could not save the sale - nothing was changed. Please try again.")
                    }
                    saving = false
                    when (result) {
                        is SaveResult.Success -> onSaved()
                        is SaveResult.Rejected -> { errors = result.errors; message = result.errors.values.firstOrNull() }
                    }
                }
            }
        }
    }
}

class PurchaseFormViewModel(private val repo: ShopRepository) : ViewModel() {
    val accounts: StateFlow<List<Account>> =
        repo.allAccounts.stateIn(viewModelScope, WhileVisible, emptyList())

    val partners: StateFlow<List<Partner>> =
        repo.allPartners.stateIn(viewModelScope, WhileVisible, emptyList())

    /** Items without an IMEI can be restocked; IMEI phones are always a new purchase. */
    val bulkProducts: StateFlow<List<Product>?> =
        repo.allProducts.map<List<Product>, List<Product>?> { list -> list.filter { it.imei1 == null } }
            .stateIn(viewModelScope, WhileVisible, null)

    var input by mutableStateOf(PurchaseInput())
        private set
    var restockTarget by mutableStateOf<Product?>(null)
        private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap())
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun setMode(mode: PurchaseMode) {
        input = input.copy(mode = mode)
        errors = emptyMap()
    }

    fun selectRestock(p: Product) {
        restockTarget = p
        input = input.copy(existingProductId = p.id, restockCost = p.purchasePrice.toString())
        errors = errors - Field.PRODUCT - Field.PURCHASE_PRICE
    }

    fun edit(field: Field, transform: (PurchaseInput) -> PurchaseInput) {
        input = transform(input)
        errors = errors - field
    }

    fun editProduct(field: Field, transform: (ProductInput) -> ProductInput) =
        edit(field) { it.copy(product = transform(it.product)) }

    fun consumeMessage() { message = null }

    fun save(onSaved: () -> Unit) {
        if (saving) return
        when (val v = Validators.validatePurchase(input)) {
            is Validated.Invalid -> errors = v.errors
            is Validated.Valid -> {
                saving = true
                viewModelScope.launch {
                    val result = try {
                        repo.recordPurchase(v.value)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SaveResult.Rejected(Field.PRODUCT, "Could not save the purchase - nothing was changed. Please try again.")
                    }
                    saving = false
                    when (result) {
                        is SaveResult.Success -> onSaved()
                        is SaveResult.Rejected -> { errors = result.errors; message = result.errors.values.firstOrNull() }
                    }
                }
            }
        }
    }
}

/** Backup and restore. File access itself happens in the screen; this holds the data work and state. */
class SettingsViewModel(
    private val repo: ShopRepository,
    private val prefs: BackupPrefs,
    private val safetyDir: java.io.File? = null
) : ViewModel() {
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var lastBackupAt by mutableStateOf(prefs.lastBackupAt)
        private set

    /** A decoded backup waiting for the owner to confirm the restore. */
    var pendingRestore by mutableStateOf<BackupData?>(null)
        private set
    val pendingSummary: String get() = pendingRestore?.let { BackupCodec.summary(it) }.orEmpty()

    fun consumeMessage() { message = null }

    /** Reads everything and hands the finished JSON text to [onReady]. */
    fun buildBackup(password: String?, onReady: (String) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.Default) {
                    val plain = BackupCodec.encode(repo.exportAll(), System.currentTimeMillis())
                    if (password != null) BackupCrypto.encrypt(plain, password) else plain
                }
                busy = false
                onReady(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                busy = false
                message = "Could not create the backup. Nothing was changed."
            }
        }
    }

    /** Call once the file has really been written or shared. */
    fun markBackedUp() {
        val now = System.currentTimeMillis()
        prefs.lastBackupAt = now
        lastBackupAt = now
    }

    fun reportMessage(text: String) { message = text }

    /** Checks a chosen file. Nothing is changed until [confirmRestore]. */
    fun prepareRestore(text: String, password: String? = null) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.Default) {
                    val plain = if (BackupCrypto.isEncrypted(text)) {
                        BackupCrypto.decrypt(text, password ?: throw BackupException("This backup is protected. Enter its password."))
                    } else text
                    BackupCodec.decode(plain)
                }
                pendingRestore = data
            } catch (e: BackupException) {
                message = e.message
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Could not read this file."
            } finally {
                busy = false
            }
        }
    }

    fun cancelRestore() { pendingRestore = null }

    /** The newest copy of the data that was saved just before a restore, if there is one. */
    private fun safetyFiles(): List<java.io.File> =
        safetyDir?.listFiles { f -> f.name.startsWith("before-restore-") }?.sortedByDescending { it.name } ?: emptyList()

    var hasSafetyCopy by mutableStateOf(safetyFiles().isNotEmpty())
        private set

    /** Loads the copy saved before the last restore so the owner can confirm going back to it. */
    fun prepareUndo() {
        val f = safetyFiles().firstOrNull() ?: run { message = "There is no earlier copy to go back to."; return }
        val text = try { f.readText(Charsets.UTF_8) } catch (e: Exception) { null }
        if (text == null) message = "Could not read the saved copy." else prepareRestore(text)
    }

    private suspend fun writeSafetyCopy(): Boolean = try {
        val dir = safetyDir
        if (dir == null) {
            true
        } else {
            val plain = BackupCodec.encode(repo.exportAll(), System.currentTimeMillis())
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                val name = "before-restore-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date()) + ".json"
                val tmp = java.io.File(dir, "$name.part")
                tmp.writeText(plain, Charsets.UTF_8)
                val ok = tmp.renameTo(java.io.File(dir, name))
                safetyFiles().drop(3).forEach { it.delete() } // keep the three newest
                ok
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    fun confirmRestore() {
        val data = pendingRestore ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            val result = try {
                // The current data is saved first; if that fails nothing is replaced.
                val safe = writeSafetyCopy()
                if (!safe) {
                    SaveResult.Rejected(Field.PRODUCT, "Could not save a safety copy of your current data first, so nothing was replaced.")
                } else {
                    hasSafetyCopy = true
                    repo.restoreAll(data)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Rejected(Field.PRODUCT, "Restore failed - your current data was not changed.")
            }
            busy = false
            pendingRestore = null
            message = when (result) {
                is SaveResult.Success -> "Backup restored: ${BackupCodec.summary(data)}"
                is SaveResult.Rejected -> result.errors.values.firstOrNull() ?: "Restore failed"
            }
        }
    }
}

/** Creates view models by hand (no DI framework). [productId] is only used by the product form. */
class ShopViewModelFactory(
    private val repo: ShopRepository,
    private val productId: Long = 0L,
    private val backupPrefs: BackupPrefs? = null,
    private val safetyDir: java.io.File? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm: ViewModel = when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(repo)
            modelClass.isAssignableFrom(AccountsViewModel::class.java) -> AccountsViewModel(repo)
            modelClass.isAssignableFrom(ProfitViewModel::class.java) -> ProfitViewModel(repo)
            modelClass.isAssignableFrom(PartnersViewModel::class.java) -> PartnersViewModel(repo)
            modelClass.isAssignableFrom(ShopProfileViewModel::class.java) -> ShopProfileViewModel(repo)
            modelClass.isAssignableFrom(InventoryViewModel::class.java) -> InventoryViewModel(repo)
            modelClass.isAssignableFrom(SalesViewModel::class.java) -> SalesViewModel(repo)
            modelClass.isAssignableFrom(PurchasesViewModel::class.java) -> PurchasesViewModel(repo)
            modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(repo)
            modelClass.isAssignableFrom(ProductFormViewModel::class.java) -> ProductFormViewModel(repo, productId)
            modelClass.isAssignableFrom(SaleFormViewModel::class.java) -> SaleFormViewModel(repo, productId)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(repo, backupPrefs ?: throw IllegalStateException("Backup settings are not available"), safetyDir)
            modelClass.isAssignableFrom(PurchaseFormViewModel::class.java) -> PurchaseFormViewModel(repo)
            modelClass.isAssignableFrom(InstallmentsViewModel::class.java) -> InstallmentsViewModel(repo)
            modelClass.isAssignableFrom(InstallmentDetailViewModel::class.java) -> InstallmentDetailViewModel(repo, productId)
            modelClass.isAssignableFrom(InstallmentFormViewModel::class.java) -> InstallmentFormViewModel(repo)
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return vm as T
    }
}

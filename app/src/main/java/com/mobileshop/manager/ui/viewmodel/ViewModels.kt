package com.mobileshop.manager.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.ShopRepository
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
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val WhileVisible = SharingStarted.WhileSubscribed(5_000)

/** `null` while the first database read is still loading. */

class DashboardViewModel(repo: ShopRepository) : ViewModel() {
    val stats: StateFlow<DashboardStats?> =
        combine(repo.allProducts, repo.allSales, repo.allPurchases) { p, s, pu -> Calc.dashboard(p, s, pu) as DashboardStats? }
            .stateIn(viewModelScope, WhileVisible, null)
}

class InventoryViewModel(repo: ShopRepository) : ViewModel() {
    val products: StateFlow<List<Product>?> =
        repo.allProducts.map<List<Product>, List<Product>?> { it }.stateIn(viewModelScope, WhileVisible, null)
}

class PurchasesViewModel(repo: ShopRepository) : ViewModel() {
    val purchases: StateFlow<List<Purchase>?> =
        repo.allPurchases.map<List<Purchase>, List<Purchase>?> { it }.stateIn(viewModelScope, WhileVisible, null)
}

class SalesViewModel(private val repo: ShopRepository) : ViewModel() {
    val sales: StateFlow<List<Sale>?> =
        repo.allSales.map<List<Sale>, List<Sale>?> { it }.stateIn(viewModelScope, WhileVisible, null)

    var message by mutableStateOf<String?>(null)
        private set

    fun consumeMessage() { message = null }

    fun cancelSale(id: Long) = launchWrite { repo.voidSale(id) }

    fun updatePayment(id: Long, amount: Long) = launchWrite { repo.updatePayment(id, amount) }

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

class ProductFormViewModel(private val repo: ShopRepository, private val productId: Long) : ViewModel() {
    val isEditing: Boolean = productId > 0L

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
                repo.deleteProduct(productId)
                saving = false
                onDeleted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                saving = false
                message = "Could not delete - nothing was changed."
            }
        }
    }

    private fun Product.toInput() = ProductInput(
        brand = brand, model = model, ram = ramGb.toString(), storage = storageGb.toString(), colour = colour,
        imei1 = imei1.orEmpty(), imei2 = imei2.orEmpty(),
        purchasePrice = purchasePrice.toString(), sellingPrice = sellingPrice.toString(), quantity = quantity.toString()
    )
}

class SaleFormViewModel(private val repo: ShopRepository) : ViewModel() {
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
        input = input.copy(productId = p.id, quantity = "1", unitPrice = p.sellingPrice.toString(), imei = "")
        errors = errors - Field.PRODUCT - Field.QUANTITY - Field.UNIT_PRICE
    }

    fun edit(field: Field, transform: (SaleInput) -> SaleInput) {
        input = transform(input)
        errors = errors - field
    }

    fun consumeMessage() { message = null }

    fun save(onSaved: () -> Unit) {
        if (saving) return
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

/** Creates view models by hand (no DI framework). [productId] is only used by the product form. */
class ShopViewModelFactory(
    private val repo: ShopRepository,
    private val productId: Long = 0L
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm: ViewModel = when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(repo)
            modelClass.isAssignableFrom(InventoryViewModel::class.java) -> InventoryViewModel(repo)
            modelClass.isAssignableFrom(SalesViewModel::class.java) -> SalesViewModel(repo)
            modelClass.isAssignableFrom(PurchasesViewModel::class.java) -> PurchasesViewModel(repo)
            modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(repo)
            modelClass.isAssignableFrom(ProductFormViewModel::class.java) -> ProductFormViewModel(repo, productId)
            modelClass.isAssignableFrom(SaleFormViewModel::class.java) -> SaleFormViewModel(repo)
            modelClass.isAssignableFrom(PurchaseFormViewModel::class.java) -> PurchaseFormViewModel(repo)
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return vm as T
    }
}

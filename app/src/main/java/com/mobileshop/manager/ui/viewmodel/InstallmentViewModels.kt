package com.mobileshop.manager.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileshop.manager.data.InstallmentPlan
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Installments
import com.mobileshop.manager.domain.InstallmentDue
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.PlanData
import com.mobileshop.manager.domain.PlanState
import com.mobileshop.manager.domain.PlanStatus
import com.mobileshop.manager.domain.Reminder
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validators
import com.mobileshop.manager.util.Fmt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private val PlansWhileVisible = SharingStarted.WhileSubscribed(5_000)

/** One instalment plan with its sale, customer and where it stands today. */
data class PlanRow(val plan: InstallmentPlan, val sale: Sale, val party: Party?, val status: PlanStatus) {
    val customer: String get() = party?.name?.ifBlank { null } ?: sale.customerName
    val phone: String get() = party?.phone?.ifBlank { null } ?: sale.customerPhone
    val item: String get() = sale.itemLabel
    val active: Boolean get() = status.state != PlanState.COMPLETE && status.state != PlanState.CANCELLED
}

data class InstallmentsState(
    val rows: List<PlanRow>,
    /** Unpaid money from instalments already past their day. */
    val overdueTotal: Long,
    val overdueCount: Int,
    /** Unpaid money from instalments due today. */
    val dueTodayTotal: Long,
    val dueTodayCount: Int,
    /** Everything customers still owe on active plans. */
    val outstanding: Long
)

/** A WhatsApp message ready to send after an action (for example a receipt after an instalment is received). */
data class WhatsAppDraft(val phone: String, val text: String)

/** The same receipt in both languages, so the shopkeeper picks one. */
data class ReceiptDrafts(val urdu: WhatsAppDraft, val english: WhatsAppDraft)

internal fun buildPlanRows(plans: List<InstallmentPlan>, sales: List<Sale>, parties: List<Party>, now: Long): List<PlanRow> {
    val saleById = sales.associateBy { it.id }
    val partyById = parties.associateBy { it.id }
    return plans.mapNotNull { p ->
        val sale = saleById[p.saleId] ?: return@mapNotNull null
        val status = Installments.status(p.financed, p.months, p.firstDueAt, p.downPayment, sale.amountPaid, now, cancelled = sale.voided)
        PlanRow(p, sale, partyById[p.partyId], status)
    }
}

/** Worst first: the most days late, then due today, then the soonest next due day, then finished plans. */
internal fun sortPlanRows(rows: List<PlanRow>): List<PlanRow> =
    rows.sortedWith(
        compareBy<PlanRow> {
            when (it.status.state) {
                PlanState.OVERDUE -> 0
                PlanState.DUE_TODAY -> 1
                PlanState.UPCOMING -> 2
                PlanState.COMPLETE -> 3
                PlanState.CANCELLED -> 4
            }
        }.thenByDescending { it.status.daysLate }
            .thenBy { it.status.next?.dueAt ?: Long.MAX_VALUE }
            .thenByDescending { it.plan.id }
    )

internal fun summarize(rows: List<PlanRow>): InstallmentsState {
    val active = rows.filter { it.active }
    return InstallmentsState(
        rows = sortPlanRows(rows),
        overdueTotal = active.sumOf { it.status.overdue },
        overdueCount = active.count { it.status.overdue > 0L },
        dueTodayTotal = active.sumOf { it.status.dueToday },
        dueTodayCount = active.count { it.status.dueToday > 0L },
        outstanding = active.sumOf { it.status.remaining }
    )
}

/** What the shopkeeper still has to collect right now for a plan (overdue plus due today), or the next instalment if none is due yet. */
internal fun amountToAsk(row: PlanRow): Long {
    val s = row.status
    val now = s.overdue + s.dueToday
    return if (now > 0L) now else s.nextLeft
}

internal fun reminderFor(row: PlanRow, shop: String, language: Reminder.Language): WhatsAppDraft? {
    val number = Reminder.whatsappNumber(row.phone) ?: return null
    val s = row.status
    val next = s.next ?: return null
    val late = s.overdue > 0L
    val text = Reminder.installmentMessage(
        shop = shop, customer = row.customer, item = row.item, due = amountToAsk(row),
        dueDate = Fmt.date(next.dueAt), late = late, left = s.remaining, language = language
    )
    return WhatsAppDraft(number, text)
}

class InstallmentsViewModel(repo: ShopRepository) : ViewModel() {
    val state: StateFlow<InstallmentsState?> =
        combine(repo.allPlans, repo.allSales, repo.allParties) { plans, sales, parties ->
            summarize(buildPlanRows(plans, sales, parties, System.currentTimeMillis())) as InstallmentsState?
        }.stateIn(viewModelScope, PlansWhileVisible, null)

    val shopName: StateFlow<String> =
        repo.shopProfile.map { it?.name.orEmpty() }.stateIn(viewModelScope, PlansWhileVisible, "")
}

class InstallmentDetailViewModel(private val repo: ShopRepository, private val planId: Long) : ViewModel() {
    /** Null while loading or when the plan does not exist. */
    val row: StateFlow<PlanRow?> =
        combine(repo.allPlans, repo.allSales, repo.allParties) { plans, sales, parties ->
            buildPlanRows(plans.filter { it.id == planId }, sales, parties, System.currentTimeMillis()).firstOrNull()
        }.stateIn(viewModelScope, PlansWhileVisible, null)

    val shopName: StateFlow<String> =
        repo.shopProfile.map { it?.name.orEmpty() }.stateIn(viewModelScope, PlansWhileVisible, "")

    var message by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    /** Set after an instalment is received so the screen can offer to send a receipt on WhatsApp. */
    var receipt by mutableStateOf<ReceiptDrafts?>(null)
        private set

    fun consumeMessage() { message = null }
    fun consumeReceipt() { receipt = null }

    fun collect(amount: Long) {
        val r = row.value ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val result = try {
                repo.receivePayment(r.sale.id, amount, null, "CASH", "", "Instalment", now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Could not save the payment - nothing was changed. Please try again.")
            }
            saving = false
            when (result) {
                is SaveResult.Success -> {
                    message = "Received ${Fmt.money(amount)}"
                    val number = Reminder.whatsappNumber(r.phone)
                    if (number != null) {
                        val left = (r.status.remaining - amount).coerceAtLeast(0L)
                        fun draft(l: Reminder.Language) = WhatsAppDraft(
                            number,
                            Reminder.installmentReceipt(shopName.value, r.customer, r.item, amount, Fmt.date(now), left, l)
                        )
                        receipt = ReceiptDrafts(draft(Reminder.Language.ROMAN_URDU), draft(Reminder.Language.ENGLISH))
                    }
                }
                is SaveResult.Rejected -> message = result.errors.values.firstOrNull()
            }
        }
    }

    fun reminder(language: Reminder.Language): WhatsAppDraft? = row.value?.let { reminderFor(it, shopName.value, language) }
}

class InstallmentFormViewModel(private val repo: ShopRepository) : ViewModel() {
    /** Only phones that are in stock can be sold. */
    val products: StateFlow<List<Product>?> =
        repo.allProducts.map<List<Product>, List<Product>?> { list -> list.filter { it.quantity > 0 } }
            .stateIn(viewModelScope, PlansWhileVisible, null)

    var selected by mutableStateOf<Product?>(null)
        private set
    var price by mutableStateOf("")
        private set
    var down by mutableStateOf("")
        private set
    var months by mutableStateOf("10")
        private set
    var firstDue by mutableStateOf(defaultFirstDue())
        private set
    var customerName by mutableStateOf("")
        private set
    var customerPhone by mutableStateOf("")
        private set
    var cnic by mutableStateOf("")
        private set
    var guarantorName by mutableStateOf("")
        private set
    var guarantorPhone by mutableStateOf("")
        private set
    var note by mutableStateOf("")
        private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap())
        private set
    var monthsError by mutableStateOf<String?>(null)
        private set
    var cnicError by mutableStateOf<String?>(null)
        private set
    var guarantorPhoneError by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun consumeMessage() { message = null }

    fun select(p: Product) {
        selected = p
        price = if (p.sellingPrice > 0L) p.sellingPrice.toString() else ""
        errors = errors - Field.PRODUCT - Field.UNIT_PRICE
    }

    fun editPrice(v: String) { price = v; errors = errors - Field.UNIT_PRICE - Field.AMOUNT_PAID }
    fun editDown(v: String) { down = v; errors = errors - Field.AMOUNT_PAID }
    fun editMonths(v: String) { months = v.filter { it.isDigit() }.take(2); monthsError = null; errors = errors - Field.AMOUNT_PAID }
    fun editFirstDue(v: Long) { firstDue = v }
    fun editCustomerName(v: String) { customerName = v; errors = errors - Field.CUSTOMER_NAME }
    fun editCustomerPhone(v: String) { customerPhone = v; errors = errors - Field.CUSTOMER_PHONE }
    fun editCnic(v: String) { cnic = v.take(15); cnicError = null }
    fun editGuarantorName(v: String) { guarantorName = v }
    fun editGuarantorPhone(v: String) { guarantorPhone = v; guarantorPhoneError = null }
    fun editNote(v: String) { note = v }

    private val priceValue: Long? get() = Validators.parseMoney(price)
    private val downValue: Long get() = if (down.isBlank()) 0L else (Validators.parseMoney(down) ?: -1L)
    private val monthsValue: Int? get() = months.toIntOrNull()

    /** The instalments for the numbers typed so far, or empty until they make sense. */
    val preview: List<InstallmentDue>
        get() {
            val total = priceValue ?: return emptyList()
            val m = monthsValue ?: return emptyList()
            val d = downValue
            if (d < 0L || Installments.planError(total, d, m) != null) return emptyList()
            return Installments.schedule(total - d, m, firstDue)
        }

    val financed: Long?
        get() {
            val total = priceValue ?: return null
            val d = downValue
            return if (d < 0L || d >= total) null else total - d
        }

    fun save(onSaved: (Long) -> Unit) {
        if (saving) return
        val product = selected
        val problems = linkedMapOf<Field, String>()
        if (product == null) problems[Field.PRODUCT] = "Choose the phone being sold"
        val total = priceValue
        if (total == null || total <= 0L) problems[Field.UNIT_PRICE] = "Enter the instalment price"
        val d = downValue
        if (d < 0L) problems[Field.AMOUNT_PAID] = "Enter the down payment as a number"
        val m = monthsValue
        monthsError = if (m == null) "Enter the number of months" else null
        if (customerName.isBlank()) problems[Field.CUSTOMER_NAME] = "Enter the customer's name"
        Validators.phoneError(customerPhone, required = true)?.let { problems[Field.CUSTOMER_PHONE] = it }
        cnicError = Installments.cnicError(cnic)
        guarantorPhoneError = Validators.phoneError(guarantorPhone, required = false)
        if (total != null && total > 0L && d >= 0L && m != null && !problems.containsKey(Field.AMOUNT_PAID)) {
            Installments.planError(total, d, m)?.let { err ->
                if (err.startsWith("Months") || err.startsWith("Too many")) monthsError = err else problems[Field.AMOUNT_PAID] = err
            }
        }
        errors = problems
        if (product == null || total == null || m == null || problems.isNotEmpty() || monthsError != null || cnicError != null || guarantorPhoneError != null) return

        val sale = SaleData(
            productId = product.id, quantity = 1, unitPrice = total, amountPaid = d,
            customerName = customerName.trim(), customerPhone = customerPhone.trim(), imei = null,
            soldAt = System.currentTimeMillis(), note = note.trim()
        )
        val plan = PlanData(
            months = m, firstDueAt = firstDue, guarantorName = guarantorName.trim(), guarantorPhone = guarantorPhone.trim(),
            cnic = cnic.trim(), note = note.trim()
        )
        saving = true
        viewModelScope.launch {
            val result = try {
                repo.recordInstallmentSale(sale, plan)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SaveResult.Rejected(Field.PRODUCT, "Could not save the sale - nothing was changed. Please try again.")
            }
            saving = false
            when (result) {
                is SaveResult.Success -> onSaved(result.id)
                is SaveResult.Rejected -> { errors = result.errors; message = result.errors.values.firstOrNull() }
            }
        }
    }

    private fun defaultFirstDue(): Long =
        Calendar.getInstance().apply { add(Calendar.MONTH, 1); set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    fun productLabel(p: Product): String = Labels.product(p.brand, p.model, p.ramGb, p.storageGb, p.colour)
}

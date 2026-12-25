package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Installments
import com.mobileshop.manager.domain.PlanState
import com.mobileshop.manager.domain.Reminder
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.DateField
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.NumberField
import com.mobileshop.manager.ui.components.PickerDialog
import com.mobileshop.manager.ui.components.PrimaryButton
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.SelectorField
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.components.Tag
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Info
import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.theme.Warning
import com.mobileshop.manager.ui.theme.glassBorder
import com.mobileshop.manager.ui.theme.glassCardColors
import com.mobileshop.manager.ui.viewmodel.InstallmentDetailViewModel
import com.mobileshop.manager.ui.viewmodel.InstallmentFormViewModel
import com.mobileshop.manager.ui.viewmodel.InstallmentsViewModel
import com.mobileshop.manager.ui.viewmodel.PlanRow
import com.mobileshop.manager.ui.viewmodel.WhatsAppDraft
import com.mobileshop.manager.ui.viewmodel.amountToAsk
import com.mobileshop.manager.util.Fmt

private enum class PlanFilter(val label: String) { ACTION("Needs action"), ACTIVE("All active"), DONE("Finished") }

@Composable
private fun stateColor(state: PlanState): Color = when (state) {
    PlanState.OVERDUE -> Danger
    PlanState.DUE_TODAY -> Warning
    PlanState.UPCOMING -> Info
    PlanState.COMPLETE -> Success
    PlanState.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun stateLabel(row: PlanRow): String = when (row.status.state) {
    PlanState.OVERDUE -> "Late ${row.status.daysLate} day" + (if (row.status.daysLate == 1) "" else "s")
    PlanState.DUE_TODAY -> "Due today"
    PlanState.UPCOMING -> "On time"
    PlanState.COMPLETE -> "Finished"
    PlanState.CANCELLED -> "Cancelled"
}

/** Opens WhatsApp with the message typed in. The shopkeeper presses Send; the app never sends anything itself. */
private fun openWhatsApp(context: android.content.Context, draft: WhatsAppDraft?) {
    if (draft == null) {
        android.widget.Toast.makeText(context, "This customer has no valid phone number.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val link = Reminder.link(draft.phone, draft.text)
    try {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app can open WhatsApp links on this phone.", android.widget.Toast.LENGTH_LONG).show()
    }
}

/* ------------------------------------------------------------------ list */

@Composable
fun InstallmentsScreen(vm: InstallmentsViewModel, onNew: () -> Unit, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    var filterIndex by rememberSaveable { mutableStateOf(0) }
    val filter = PlanFilter.values()[filterIndex]

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppTopBar("Instalments", onBack) }
    ) { padding ->
        val s = state
        if (s == null) {
            CenteredProgress(Modifier.padding(padding))
            return@Scaffold
        }
        val rows = when (filter) {
            PlanFilter.ACTION -> s.rows.filter { it.status.state == PlanState.OVERDUE || it.status.state == PlanState.DUE_TODAY }
            PlanFilter.ACTIVE -> s.rows.filter { it.active }
            PlanFilter.DONE -> s.rows.filter { !it.active }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { PrimaryButton("New instalment sale", onClick = onNew, writes = true) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        "Late", Fmt.money(s.overdueTotal), Modifier.weight(1f),
                        valueColor = if (s.overdueTotal > 0L) Danger else null, caption = "${s.overdueCount} customer" + (if (s.overdueCount == 1) "" else "s")
                    )
                    StatCard(
                        "Due today", Fmt.money(s.dueTodayTotal), Modifier.weight(1f),
                        valueColor = if (s.dueTodayTotal > 0L) Warning else null, caption = "${s.dueTodayCount} customer" + (if (s.dueTodayCount == 1) "" else "s")
                    )
                }
            }
            item { StatCard("Still to collect on all plans", Fmt.money(s.outstanding), highlight = true) }
            item { ChipRow(PlanFilter.values().toList(), filter, { it.label }, { filterIndex = it.ordinal }) }
            if (rows.isEmpty()) {
                item {
                    when (filter) {
                        PlanFilter.ACTION -> EmptyState("Nobody to chase today", "Customers who are late or due today appear here.")
                        PlanFilter.ACTIVE -> EmptyState("No active plans", "Tap New instalment sale to sell a phone on instalments.")
                        PlanFilter.DONE -> EmptyState("Nothing finished yet", "Plans appear here once every instalment is paid.")
                    }
                }
            }
            items(rows, key = { it.plan.id }) { row -> PlanCard(row) { onOpen(row.plan.id) } }
        }
    }
}

@Composable
private fun PlanCard(row: PlanRow, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val s = row.status
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = Radius.medium, colors = glassCardColors(), border = glassBorder()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.customer, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
                Tag(stateLabel(row), stateColor(s.state))
            }
            Text(row.item, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Text(
                "${s.paidCount} of ${s.schedule.size} instalments paid - left ${Fmt.money(s.remaining)}",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
            )
            if (row.active) {
                val ask = amountToAsk(row)
                val next = s.next
                Text(
                    when {
                        s.overdue > 0L -> "Late: ${Fmt.money(s.overdue)}" + (if (next != null) " since ${Fmt.date(next.dueAt)}" else "")
                        s.dueToday > 0L -> "Collect today: ${Fmt.money(s.dueToday)}"
                        next != null -> "Next: ${Fmt.money(ask)} on ${Fmt.date(next.dueAt)}"
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium, color = stateColor(s.state)
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ detail */

@Composable
fun InstallmentDetailScreen(vm: InstallmentDetailViewModel, onBack: () -> Unit) {
    val row by vm.row.collectAsState()
    val context = LocalContext.current
    var collecting by rememberSaveable { mutableStateOf(false) }
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppTopBar(row?.customer ?: "Instalment plan", onBack) }
    ) { padding ->
        val r = row
        if (r == null) {
            CenteredProgress(Modifier.padding(padding))
            return@Scaffold
        }
        val s = r.status
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag(stateLabel(r), stateColor(s.state))
                Text(r.item, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Still to pay", Fmt.money(s.remaining), Modifier.weight(1f), highlight = true)
                StatCard("Paid so far", Fmt.money(s.paid + r.plan.downPayment), Modifier.weight(1f), caption = "down payment included")
            }
            if (s.overdue > 0L) StatCard("Late", Fmt.money(s.overdue), valueColor = Danger, caption = "${s.daysLate} days since the oldest unpaid instalment")

            if (r.active) {
                PrimaryButton("Receive instalment", onClick = { collecting = true }, busy = vm.saving, writes = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openWhatsApp(context, vm.reminder(Reminder.Language.ROMAN_URDU)) }, modifier = Modifier.weight(1f)) { Text("Remind (Urdu)") }
                    OutlinedButton(onClick = { openWhatsApp(context, vm.reminder(Reminder.Language.ENGLISH)) }, modifier = Modifier.weight(1f)) { Text("Remind (English)") }
                }
            }

            SectionTitle("Schedule")
            val today = Installments.startOfDay(System.currentTimeMillis())
            var end = 0L
            s.schedule.forEach { d ->
                val start = end
                end += d.amount
                val (label, color) = when {
                    s.paid >= end -> "Paid" to Success
                    s.paid > start -> "Part paid - left ${Fmt.money(end - s.paid)}" to Warning
                    Installments.startOfDay(d.dueAt) < today -> "Late" to Danger
                    Installments.startOfDay(d.dueAt) == today -> "Due today" to Warning
                    else -> "Upcoming" to Info
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Instalment ${d.number}", style = MaterialTheme.typography.bodyMedium)
                        Text(Fmt.date(d.dueAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.money(d.amount), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
                    Tag(label, if (s.state == PlanState.CANCELLED) MaterialTheme.colorScheme.onSurfaceVariant else color)
                }
            }

            SectionTitle("Details")
            DetailLine("Customer phone", r.phone)
            if (r.plan.cnic.isNotBlank()) DetailLine("CNIC", r.plan.cnic)
            if (r.plan.guarantorName.isNotBlank() || r.plan.guarantorPhone.isNotBlank()) {
                DetailLine("Guarantor", listOf(r.plan.guarantorName, r.plan.guarantorPhone).filter { it.isNotBlank() }.joinToString(" - "))
            }
            DetailLine("Sale price", Fmt.money(r.plan.financed + r.plan.downPayment))
            DetailLine("Down payment", Fmt.money(r.plan.downPayment))
            DetailLine("Sold on", Fmt.date(r.sale.soldAt))
            if (r.plan.note.isNotBlank()) DetailLine("Note", r.plan.note)
            Text(
                "Every instalment is recorded as a payment on this customer's ledger and in your cash account. To cancel the sale, use Sales.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }

        if (collecting) {
            CollectDialog(
                suggested = amountToAsk(r), remaining = s.remaining,
                onConfirm = { amount -> collecting = false; vm.collect(amount) },
                onDismiss = { collecting = false }
            )
        }
        val receipt = vm.receipt
        if (receipt != null) {
            AlertDialog(
                onDismissRequest = vm::consumeReceipt,
                title = { Text("Send a receipt?") },
                text = { Text("Send the customer a WhatsApp message confirming this payment.") },
                confirmButton = {
                    Row {
                        TextButton(onClick = { openWhatsApp(context, receipt.urdu); vm.consumeReceipt() }) { Text("Urdu") }
                        TextButton(onClick = { openWhatsApp(context, receipt.english); vm.consumeReceipt() }) { Text("English") }
                    }
                },
                dismissButton = { TextButton(onClick = vm::consumeReceipt) { Text("Not now") } }
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 16.dp))
    }
}

@Composable
private fun CollectDialog(suggested: Long, remaining: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (suggested > 0L) suggested.toString() else "") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Receive instalment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Still to pay: ${Fmt.money(remaining)}", style = MaterialTheme.typography.bodyMedium)
                MoneyField(text, { text = it; error = null }, "Amount received", error = error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = text.toLongOrNull()
                when {
                    amount == null || amount <= 0L -> error = "Enter the amount received"
                    amount > remaining -> error = "That is more than the balance (${Fmt.money(remaining)})"
                    else -> onConfirm(amount)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/* ------------------------------------------------------------------ new sale */

@Composable
fun InstallmentFormScreen(vm: InstallmentFormViewModel, onSaved: (Long) -> Unit, onBack: () -> Unit) {
    val products by vm.products.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    val errors = vm.errors
    val selected = vm.selected
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppTopBar("Sell on instalments", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionTitle("Phone")
            SelectorField(
                label = "Phone being sold",
                value = selected?.let { vm.productLabel(it) },
                placeholder = "Tap to choose an unsold phone",
                onClick = { picking = true },
                error = errors[Field.PRODUCT]
            )
            MoneyField(vm.price, vm::editPrice, "Instalment price (full price to be paid)", error = errors[Field.UNIT_PRICE])
            if (selected != null) {
                Text(
                    "Your cost: ${Fmt.money(selected.purchasePrice)}. Enter the total the customer will pay, including your profit.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionTitle("Plan")
            MoneyField(vm.down, vm::editDown, "Down payment today (0 if none)", error = errors[Field.AMOUNT_PAID])
            NumberField(vm.months, vm::editMonths, "Number of months", error = vm.monthsError, maxLength = 2)
            DateField("First instalment due on", vm.firstDue, vm::editFirstDue)

            val preview = vm.preview
            val financed = vm.financed
            if (financed != null) StatCard("To be paid in instalments", Fmt.money(financed), highlight = true)
            if (preview.isNotEmpty()) {
                val first = preview.first()
                val last = preview.last()
                StatCard(
                    "Each month", Fmt.money(first.amount),
                    caption = if (last.amount != first.amount) "${preview.size - 1} months, then ${Fmt.money(last.amount)} in the last month (${Fmt.date(last.dueAt)})"
                    else "${preview.size} months, last on ${Fmt.date(last.dueAt)}"
                )
            }

            SectionTitle("Customer")
            AppTextField(
                vm.customerName, vm::editCustomerName, "Customer name",
                error = errors[Field.CUSTOMER_NAME], capitalization = KeyboardCapitalization.Words
            )
            AppTextField(
                vm.customerPhone, vm::editCustomerPhone, "Customer phone (for WhatsApp reminders)",
                error = errors[Field.CUSTOMER_PHONE], keyboardType = KeyboardType.Phone
            )
            AppTextField(
                vm.cnic, vm::editCnic, "CNIC (optional)", error = vm.cnicError, keyboardType = KeyboardType.Number,
                hint = "13 digits, for example 35101-1234567-1"
            )

            SectionTitle("Guarantor (optional)")
            AppTextField(vm.guarantorName, vm::editGuarantorName, "Guarantor name", capitalization = KeyboardCapitalization.Words)
            AppTextField(
                vm.guarantorPhone, vm::editGuarantorPhone, "Guarantor phone",
                error = vm.guarantorPhoneError, keyboardType = KeyboardType.Phone
            )
            AppTextField(vm.note, vm::editNote, "Note (optional)", imeAction = androidx.compose.ui.text.input.ImeAction.Done)

            Spacer(Modifier.height(8.dp))
            PrimaryButton("Save instalment sale", onClick = { vm.save(onSaved) }, busy = vm.saving, writes = true)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (picking) {
        PickerDialog(
            title = "Choose phone",
            items = products.orEmpty(),
            primaryText = { com.mobileshop.manager.domain.Labels.name(it.brand, it.model) },
            secondaryText = {
                listOfNotNull(
                    com.mobileshop.manager.domain.Labels.product("", "", it.ramGb, it.storageGb, it.colour).ifEmpty { null },
                    "Cost ${Fmt.money(it.purchasePrice)}",
                    "${it.quantity} unsold",
                    it.imei1?.let { i -> "IMEI $i" }
                ).joinToString(" · ")
            },
            searchText = { listOfNotNull(it.brand, it.model, it.colour, it.imei1, it.imei2).joinToString(" ") },
            onPick = { vm.select(it); picking = false },
            onDismiss = { picking = false },
            emptyMessage = "No unsold phones. Record a purchase first."
        )
    }
}

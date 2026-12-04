package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import com.mobileshop.manager.domain.outstanding
import com.mobileshop.manager.domain.paymentStatus
import com.mobileshop.manager.domain.total
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.ScreenHeader
import com.mobileshop.manager.ui.components.SearchField
import com.mobileshop.manager.ui.components.TxnItem
import com.mobileshop.manager.ui.viewmodel.SalesViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun SalesScreen(vm: SalesViewModel, onNewSale: () -> Unit) {
    val sales by vm.sales.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<PaymentStatus?>(null) }
    var paymentFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var cancelFor by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)

    val all = sales
    if (all == null) {
        CenteredProgress()
        return
    }
    val shown = remember(all, query, filter) {
        val rows = all.map { Calc.saleRow(it) }
        Calc.filterRows(rows, query, com.mobileshop.manager.domain.KindFilter.ALL, filter)
    }
    val byId = remember(all) { all.associateBy { it.id } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Sales", subtitle = "${all.count { !it.voided }} sales recorded") }
            item { SearchField(query, { query = it }, "Search customer, phone, item or IMEI") }
            item {
                ChipRow(
                    listOf<PaymentStatus?>(null) + PaymentStatus.values().toList(), filter,
                    { it?.label ?: "All" }, { filter = it }
                )
            }
            if (shown.isEmpty()) {
                item {
                    if (all.isEmpty()) EmptyState("No sales yet", "Tap New sale to record your first one.")
                    else EmptyState("No matches", "Try a different search or filter.")
                }
            } else {
                items(shown, key = { it.key }) { row ->
                    val sale = byId[row.id]
                    TxnItem(row) {
                        if (sale != null && !sale.voided) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (sale.outstanding > 0) {
                                    TextButton(onClick = { paymentFor = sale.id }) { Text("Update payment") }
                                }
                                TextButton(onClick = { cancelFor = sale.id }) {
                                    Text("Cancel sale", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNewSale,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("New sale") }
        )
    }

    val payTarget = paymentFor?.let { byId[it] }
    if (payTarget != null) {
        PaymentDialog(
            sale = payTarget,
            onSave = { amount -> vm.updatePayment(payTarget.id, amount); paymentFor = null },
            onDismiss = { paymentFor = null }
        )
    }
    val cancelTarget = cancelFor?.let { byId[it] }
    if (cancelTarget != null) {
        ConfirmDialog(
            title = "Cancel this sale?",
            text = "${cancelTarget.itemLabel} sold to ${cancelTarget.customerName} will be marked cancelled and the stock returns to inventory. The record stays in history.",
            confirmLabel = "Cancel sale",
            destructive = true,
            onConfirm = { vm.cancelSale(cancelTarget.id); cancelFor = null },
            onDismiss = { cancelFor = null }
        )
    }
}

@Composable
private fun PaymentDialog(sale: Sale, onSave: (Long) -> Unit, onDismiss: () -> Unit) {
    var amount by rememberSaveable(sale.id) { mutableStateOf(sale.amountPaid.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update payment") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    "Total ${Fmt.money(sale.total)} · received so far ${Fmt.money(sale.amountPaid)}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                MoneyField(
                    amount, { amount = it; error = null }, "Total amount received",
                    error = error, imeAction = androidx.compose.ui.text.input.ImeAction.Done
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (val v = Validators.validatePaymentAmount(amount, sale.total)) {
                    is Validated.Valid -> onSave(v.value)
                    is Validated.Invalid -> error = v.errors[Field.AMOUNT_PAID]
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

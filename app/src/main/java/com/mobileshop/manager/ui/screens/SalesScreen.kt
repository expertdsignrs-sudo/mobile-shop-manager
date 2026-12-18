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
import kotlinx.coroutines.launch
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
import com.mobileshop.manager.domain.netQuantity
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
    val scanToSearch = com.mobileshop.manager.ui.components.rememberImeiScanner { query = it }
    var filter by rememberSaveable { mutableStateOf<PaymentStatus?>(null) }
    var paymentFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var cancelFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var returnFor by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Sales", subtitle = "${all.count { !it.voided }} sales recorded") }
            item { SearchField(query, { query = it }, "Search customer, phone, item or IMEI", onScan = scanToSearch) }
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
                                TextButton(onClick = {
                                    scope.launch {
                                        val data = vm.invoiceFor(sale.id)
                                        if (data == null || !shareInvoicePdf(context, data.first, data.second)) vm.reportProblem("Could not create the invoice")
                                    }
                                }) { Text("Invoice") }
                                if (sale.outstanding > 0) {
                                    TextButton(onClick = { paymentFor = sale.id }) { Text("Receive payment") }
                                }
                                if (sale.netQuantity > 0) {
                                    TextButton(onClick = { returnFor = sale.id }) { Text("Return") }
                                }
                                if (sale.returnedQty == 0) TextButton(onClick = { cancelFor = sale.id }) {
                                    Text("Cancel sale", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!com.mobileshop.manager.ui.components.LocalReadOnly.current) {
            ExtendedFloatingActionButton(
                onClick = onNewSale,
                modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New sale") }
            )
        }
    }

    val payTarget = paymentFor?.let { byId[it] }
    if (payTarget != null) {
        AmountDialog(
            key = payTarget.id,
            title = "Receive payment",
            info = "${payTarget.customerName} - total ${Fmt.money(payTarget.total)}, received so far ${Fmt.money(payTarget.amountPaid)}",
            label = "Amount received now",
            outstanding = payTarget.outstanding,
            onSave = { amount -> vm.receive(payTarget.id, amount); paymentFor = null },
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

    val returnTarget = returnFor?.let { byId[it] }
    if (returnTarget != null) {
        ReturnDialog(returnTarget, onSave = { qty, reason -> vm.returnItems(returnTarget.id, qty, reason); returnFor = null }, onDismiss = { returnFor = null })
    }
}

@Composable
private fun ReturnDialog(sale: Sale, onSave: (Int, String) -> Unit, onDismiss: () -> Unit) {
    var qty by rememberSaveable(sale.id) { mutableStateOf(sale.netQuantity.toString()) }
    var reason by rememberSaveable(sale.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val n = qty.toIntOrNull() ?: 0
    val newTotal = sale.unitPrice * (sale.netQuantity - n)
    val refund = if (n in 1..sale.netQuantity) maxOf(0L, sale.amountPaid - newTotal) else 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer return") },
        text = {
            androidx.compose.foundation.layout.Column {
                Text("${sale.itemLabel} - ${sale.netQuantity} unit(s) with ${sale.customerName}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                com.mobileshop.manager.ui.components.NumberField(qty, { qty = it; error = null }, "Units returned", error = error, maxLength = 6)
                Spacer(Modifier.height(8.dp))
                com.mobileshop.manager.ui.components.AppTextField(reason, { reason = it }, "Reason (optional)")
                Text(
                    if (refund > 0) "Cash to hand back: ${Fmt.money(refund)}" else "No cash to hand back - it only reduces what the customer owes.",
                    modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (n in 1..sale.netQuantity) onSave(n, reason) else error = "Enter 1 to ${sale.netQuantity}"
            }) { Text("Save return") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.KindFilter
import com.mobileshop.manager.domain.total
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.util.Fmt
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.ScreenHeader
import com.mobileshop.manager.ui.components.SearchField
import com.mobileshop.manager.ui.components.TxnItem
import com.mobileshop.manager.ui.viewmodel.PurchasesViewModel

@Composable
fun PurchasesScreen(vm: PurchasesViewModel, onNewPurchase: () -> Unit) {
    val purchases by vm.purchases.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val scanToSearch = com.mobileshop.manager.ui.components.rememberImeiScanner { query = it }
    var payFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var cancelFor by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)
    val all = purchases
    if (all == null) {
        CenteredProgress()
        return
    }
    val shown = remember(all, query) {
        Calc.filterRows(all.map { Calc.purchaseRow(it) }, query, KindFilter.ALL, null)
    }
    val byId = remember(all) { all.associateBy { it.id } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Purchases", subtitle = "${all.size} purchases recorded") }
            item { SearchField(query, { query = it }, "Search supplier, item or IMEI", onScan = scanToSearch) }
            if (shown.isEmpty()) {
                item {
                    if (all.isEmpty()) EmptyState("No purchases yet", "Tap New purchase to record stock you bought.")
                    else EmptyState("No matches", "Try a different search.")
                }
            } else {
                items(shown, key = { it.key }) { row ->
                    val purchase = byId[row.id]
                    TxnItem(row) {
                        if (purchase != null && !purchase.voided) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (purchase.total - purchase.amountPaid > 0) TextButton(onClick = { payFor = purchase.id }) { Text("Pay supplier") }
                                TextButton(onClick = { cancelFor = purchase.id }) { Text("Cancel purchase", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
        if (!com.mobileshop.manager.ui.components.LocalReadOnly.current) {
            ExtendedFloatingActionButton(
                onClick = onNewPurchase,
                modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New purchase") }
            )
        }
    }
    val cancelTarget = cancelFor?.let { byId[it] }
    if (cancelTarget != null) {
        com.mobileshop.manager.ui.components.ConfirmDialog(
            title = "Cancel this purchase?",
            text = "${cancelTarget.itemLabel} bought for ${Fmt.money(cancelTarget.total)} is marked cancelled, its stock is taken off, and any money paid to the supplier is reversed. Not possible once some units were sold.",
            confirmLabel = "Cancel purchase",
            destructive = true,
            onConfirm = { vm.cancel(cancelTarget.id); cancelFor = null },
            onDismiss = { cancelFor = null }
        )
    }
    val target = payFor?.let { byId[it] }
    if (target != null) {
        AmountDialog(
            key = target.id,
            title = "Pay supplier",
            info = "${target.supplierName.ifBlank { "Supplier" }} - ${target.itemLabel}, total ${Fmt.money(target.total)}, paid so far ${Fmt.money(target.amountPaid)}",
            label = "Amount paid now",
            outstanding = target.total - target.amountPaid,
            onSave = { amount -> vm.pay(target.id, amount); payFor = null },
            onDismiss = { payFor = null }
        )
    }
}

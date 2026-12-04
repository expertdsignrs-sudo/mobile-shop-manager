package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
    val all = purchases
    if (all == null) {
        CenteredProgress()
        return
    }
    val shown = remember(all, query) {
        Calc.filterRows(all.map { Calc.purchaseRow(it) }, query, KindFilter.ALL, null)
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Purchases", subtitle = "${all.size} purchases recorded") }
            item { SearchField(query, { query = it }, "Search supplier, item or IMEI") }
            if (shown.isEmpty()) {
                item {
                    if (all.isEmpty()) EmptyState("No purchases yet", "Tap New purchase to record stock you bought.")
                    else EmptyState("No matches", "Try a different search.")
                }
            } else {
                items(shown, key = { it.key }) { row -> TxnItem(row) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNewPurchase,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("New purchase") }
        )
    }
}

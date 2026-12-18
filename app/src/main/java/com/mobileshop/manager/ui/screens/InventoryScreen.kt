package com.mobileshop.manager.ui.screens

import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.domain.Inventory
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.StockFilter
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.ScreenHeader
import com.mobileshop.manager.ui.components.SearchField
import com.mobileshop.manager.ui.components.Tag
import com.mobileshop.manager.ui.theme.Info
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.theme.Warning
import com.mobileshop.manager.ui.viewmodel.InventoryViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun InventoryScreen(vm: InventoryViewModel, onAdd: () -> Unit, onEdit: (Long) -> Unit, onSell: (Long) -> Unit) {
    val products by vm.products.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val scanToSearch = com.mobileshop.manager.ui.components.rememberImeiScanner { query = it }
    var stock by rememberSaveable { mutableStateOf(StockFilter.ALL) }

    val all = products
    if (all == null) {
        CenteredProgress()
        return
    }
    val shown = remember(all, query, stock) { Inventory.filter(all, query, stock) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Stock", subtitle = "${all.sumOf { it.quantity }} unsold · ${all.count { it.quantity == 0 }} sold") }
            item { SearchField(query, { query = it }, "Search brand, model, colour or IMEI", onScan = scanToSearch) }
            item { ChipRow(StockFilter.values().toList(), stock, { it.label }, { stock = it }) }
            if (shown.isEmpty()) {
                item {
                    if (all.isEmpty()) EmptyState("No phones yet", "Record a purchase (Purchases tab) or tap Add phone.")
                    else EmptyState("No matches", "Try a different search or filter.")
                }
            } else {
                items(shown, key = { it.id }) { p -> ProductCard(p, onClick = { onEdit(p.id) }, onSell = { onSell(p.id) }) }
            }
        }
        if (!com.mobileshop.manager.ui.components.LocalReadOnly.current) {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                modifier = Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add phone") }
            )
        }
    }
}

@Composable
private fun ProductCard(p: Product, onClick: () -> Unit, onSell: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = Radius.medium,
        colors = CardDefaults.outlinedCardColors(containerColor = com.mobileshop.manager.ui.theme.LocalGlass.current.fill),
        border = glassBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(Labels.name(p.brand, p.model), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val specs = Labels.product("", "", p.ramGb, p.storageGb, p.colour)
                    if (specs.isNotEmpty()) Text(specs, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                StockTag(p.quantity)
            }
            if (p.imei1 != null) {
                Spacer(Modifier.height(6.dp))
                Text("IMEI 1: ${p.imei1}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                if (p.imei2 != null) Text("IMEI 2: ${p.imei2}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Cost", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    Text(Fmt.money(p.purchasePrice), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Selling price", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    Text(
                        if (p.sellingPrice > 0) Fmt.money(p.sellingPrice) else "Set at sale",
                        style = MaterialTheme.typography.bodyMedium, color = scheme.primary
                    )
                }
            }
            if (p.partnerName != null) {
                Spacer(Modifier.height(6.dp))
                Text("Partner: ${p.partnerName} · ${p.partnerSharePct}%", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            if (p.quantity > 0) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = onSell, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) { Text("Sell") }
            }
        }
    }
}

@Composable
private fun StockTag(quantity: Int) {
    when {
        quantity <= 0 -> Tag("Sold", Info)
        quantity == 1 -> Tag("Unsold", Success)
        quantity <= 2 -> Tag("$quantity unsold", Warning)
        else -> Tag("$quantity unsold", Success)
    }
}

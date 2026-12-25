package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import com.mobileshop.manager.ui.components.GlassAction
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.ScreenHeader
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.components.TxnItem
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.viewmodel.DashboardViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun DashboardScreen(vm: DashboardViewModel, onSettings: () -> Unit, onAccounts: () -> Unit, onProfit: () -> Unit, onDayClose: () -> Unit = {}, onInstallments: () -> Unit = {}) {
    val stats by vm.stats.collectAsState()
    val ledger by vm.ledger.collectAsState()
    val month by vm.thisMonth.collectAsState()
    val s = stats
    if (s == null) {
        CenteredProgress()
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader("Dashboard", subtitle = "Your shop at a glance") {
                IconButton(onClick = onSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings and backup", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Total sales", Fmt.money(s.totalSales), Modifier.weight(1f), highlight = true)
                StatCard("Total purchases", Fmt.money(s.totalPurchases), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    "Inventory value", Fmt.money(s.inventoryValue), Modifier.weight(1f),
                    caption = "${s.unitsInStock} unsold units"
                )
                StatCard(
                    "Total profit", Fmt.money(s.totalProfit), Modifier.weight(1f),
                    valueColor = if (s.totalProfit >= 0) Success else Danger,
                    caption = Fmt.percent(s.totalProfit, s.totalSales) + " margin"
                )
            }
        }
        if (s.partnerShare != 0L) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Partners' share", Fmt.money(s.partnerShare), Modifier.weight(1f))
                    StatCard(
                        "Your profit", Fmt.money(s.shopProfit), Modifier.weight(1f),
                        valueColor = if (s.shopProfit >= 0) Success else Danger, caption = "after partners"
                    )
                }
            }
        }
        ledger?.let { l ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        "Cash & bank", Fmt.money(l.cashAndBank), Modifier.weight(1f),
                        valueColor = if (l.cashAndBank >= 0) Success else Danger
                    )
                    StatCard("Customers owe you", Fmt.money(l.receivable), Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("You owe suppliers", Fmt.money(l.payable), Modifier.weight(1f))
                    StatCard("Net position", Fmt.money(l.cashAndBank + l.receivable - l.payable), Modifier.weight(1f), caption = "cash + owed to you - you owe")
                }
            }
        }
        month?.let { m ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Expenses this month", Fmt.money(m.expenseTotal), Modifier.weight(1f))
                    StatCard(
                        "Net profit this month", Fmt.money(m.netProfit), Modifier.weight(1f),
                        valueColor = if (m.netProfit >= 0) Success else Danger, caption = "gross profit - expenses"
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassAction("Accounts & ledgers", Icons.Filled.Person, onAccounts, Modifier.weight(1f))
                GlassAction("Profit & expenses", Icons.Filled.Star, onProfit, Modifier.weight(1f))
                GlassAction("Day close", Icons.Filled.DateRange, onDayClose, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassAction("Instalments", Icons.Filled.Notifications, onInstallments, Modifier.weight(1f))
                androidx.compose.foundation.layout.Spacer(Modifier.weight(2f))
            }
        }
        item { SectionTitle("Recent transactions") }
        if (s.recent.isEmpty()) {
            item { EmptyState("Nothing yet", "Add phones in Inventory, then record purchases and sales.") }
        } else {
            items(s.recent, key = { it.key }) { row -> TxnItem(row) }
        }
    }
}

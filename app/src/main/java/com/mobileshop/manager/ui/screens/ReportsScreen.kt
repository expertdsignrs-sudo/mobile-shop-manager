package com.mobileshop.manager.ui.screens

import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder
import com.mobileshop.manager.ui.theme.glassCardColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.KindFilter
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.PartnerSummary
import com.mobileshop.manager.domain.PeriodMath
import com.mobileshop.manager.domain.ReportPeriod
import com.mobileshop.manager.domain.ReportSummary
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.ScreenHeader
import com.mobileshop.manager.ui.components.SearchField
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.components.TxnItem
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.viewmodel.ReportsViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun ReportsScreen(vm: ReportsViewModel) {
    val sales by vm.sales.collectAsState()
    val purchases by vm.purchases.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(KindFilter.ALL) }
    var status by rememberSaveable { mutableStateOf<PaymentStatus?>(null) }

    val allSales = sales
    val allPurchases = purchases
    if (allSales == null || allPurchases == null) {
        CenteredProgress()
        return
    }
    val period = vm.period
    val anchor = vm.anchor
    val range = remember(period, anchor) { PeriodMath.rangeFor(period, anchor) }
    val inSales = remember(allSales, range) { allSales.filter { it.soldAt in range } }
    val inPurchases = remember(allPurchases, range) { allPurchases.filter { it.purchasedAt in range } }
    val summary = remember(inSales, inPurchases) { Calc.summarize(inSales, inPurchases) }
    val partnerRows = remember(inSales) { Calc.partnerSummaries(inSales) }
    val rows = remember(inSales, inPurchases, query, kind, status) {
        Calc.filterRows(Calc.rows(inSales, inPurchases), query, kind, status)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + com.mobileshop.manager.ui.components.LocalBarClearance.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("Reports", subtitle = "Sales, purchases and profit") }
        item {
            ChipRow(ReportPeriod.values().toList(), period, { it.label }, vm::selectPeriod)
        }
        if (period != ReportPeriod.ALL) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.step(-1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    Text(
                        PeriodMath.label(period, anchor),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    IconButton(onClick = { vm.step(1) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
                    }
                    TextButton(onClick = vm::today) { Text("Today") }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Sales", Fmt.money(summary.salesTotal), Modifier.weight(1f), highlight = true,
                    caption = "${summary.salesCount} sales · ${summary.unitsSold} units")
                StatCard("Purchases", Fmt.money(summary.purchasesTotal), Modifier.weight(1f),
                    caption = "${summary.purchasesCount} purchases · ${summary.unitsPurchased} units")
            }
        }
        item { ProfitLossCard(summary) }
        if (partnerRows.isNotEmpty()) {
            item { PartnerCard(partnerRows) }
        }
        item { SectionTitle("Transactions") }
        item { SearchField(query, { query = it }, "Search customer, supplier, item or IMEI") }
        item { ChipRow(KindFilter.values().toList(), kind, { it.label }, { kind = it }) }
        item {
            ChipRow(
                listOf<PaymentStatus?>(null) + PaymentStatus.values().toList(), status,
                { if (it == null) "Any payment" else it.label }, { status = it }
            )
        }
        if (rows.isEmpty()) {
            item { EmptyState("No transactions", "Nothing matches this period and filter.") }
        } else {
            items(rows, key = { it.key }) { TxnItem(it) }
        }
    }
}

@Composable
private fun ProfitLossCard(s: ReportSummary) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = Radius.medium,
        colors = glassCardColors(),
        border = glassBorder()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Profit and loss", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
            LineItem("Sales", Fmt.money(s.salesTotal))
            LineItem("Cost of phones sold", "- " + Fmt.money(s.costOfGoods))
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.5f))
            LineItem(
                "Gross profit", Fmt.money(s.grossProfit), bold = true,
                color = if (s.grossProfit >= 0) Success else Danger
            )
            LineItem("Margin", Fmt.percent(s.grossProfit, s.salesTotal))
            if (s.partnerShare != 0L) {
                LineItem("Partners' share", "- " + Fmt.money(s.partnerShare))
                LineItem(
                    "Your profit (after partners)", Fmt.money(s.shopProfit), bold = true,
                    color = if (s.shopProfit >= 0) Success else Danger
                )
            }
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.5f))
            LineItem("Payments collected", Fmt.money(s.collected))
            LineItem("Still to collect", Fmt.money(s.outstanding))
            Text(
                "Profit is sales minus the cost of the phones sold. Stock bought but not yet sold is not an expense.",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PartnerCard(rows: List<PartnerSummary>) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = Radius.medium,
        colors = glassCardColors(),
        border = glassBorder()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Partners", style = MaterialTheme.typography.titleMedium, color = scheme.primary)
            rows.forEach { r ->
                Column {
                    LineItem(r.name, Fmt.money(r.share), bold = true)
                    Text(
                        "${r.deals} sale" + (if (r.deals == 1) "" else "s") + " · profit " + Fmt.money(r.profit) +
                            (if (r.capital > 0) " · capital " + Fmt.money(r.capital) else ""),
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LineItem(label: String, value: String, bold: Boolean = false, color: Color? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = color ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

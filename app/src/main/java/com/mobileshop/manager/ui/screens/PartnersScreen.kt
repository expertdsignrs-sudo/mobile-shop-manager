package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.CapitalKind
import com.mobileshop.manager.domain.InvestorTotals
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.viewmodel.PartnersViewModel
import com.mobileshop.manager.util.Fmt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CapAction { INVEST, WITHDRAW }

@Composable
fun PartnersScreen(vm: PartnersViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    var addPartner by rememberSaveable { mutableStateOf(false) }
    var capFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var capAction by rememberSaveable { mutableStateOf(CapAction.INVEST) }
    var payFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }
    var voidCapId by rememberSaveable { mutableStateOf<Long?>(null) }
    var voidPayId by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)

    Column(Modifier.fillMaxSize()) {
        AppTopBar("Partners & investment", onBack = onBack)
        val s = state
        if (s == null) {
            CenteredProgress()
            return@Column
        }
        val r = s.monthReport
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { vm.shift(-1) }) { Text("< Earlier") }
                    Text(
                        SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date(r.range.startInclusive)),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { vm.shift(1) }) { Text("Later >") }
                }
            }
            item { SectionTitle("Monthly profit report") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Gross profit", Fmt.money(r.grossProfit), Modifier.weight(1f), caption = "sold items only")
                    StatCard("Expenses", Fmt.money(r.expenseTotal), Modifier.weight(1f), caption = "rent included")
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Net profit", Fmt.money(r.netProfit), Modifier.weight(1f), valueColor = if (r.netProfit >= 0) Success else Danger)
                    StatCard("To share", Fmt.money(s.month.pool), Modifier.weight(1f), highlight = true, caption = "after deal partners")
                }
            }
            if (s.isCurrentMonth) {
                item {
                    Text(
                        "This month is not finished: the amounts are an estimate and can still change.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { SectionTitle("This month by partner (total capital ${Fmt.money(s.month.totalCapital)})") }
            if (s.month.lines.isEmpty()) item { Text("No partners yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.month.lines, key = { "m${it.investor.id}" }) { l ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.investor.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Capital ${Fmt.money(l.capital)} (${"%.1f".format(Locale.ENGLISH, l.percent)}%)",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(Fmt.money(l.profit), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item {
                Text(
                    "Policy: each month's profit is shared by the capital each partner had at the start of that month. " +
                        "Money put in or taken out during a month counts from the next month, so finished months never change.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item { SectionTitle("Partners") }
            item { OutlinedButton(onClick = { addPartner = true }, modifier = Modifier.fillMaxWidth()) { Text("Add partner") } }
            items(s.totals, key = { "t${it.investor.id}" }) { t ->
                PartnerCard(
                    t, expanded == t.investor.id,
                    onToggle = { expanded = if (expanded == t.investor.id) null else t.investor.id },
                    onInvest = { capAction = CapAction.INVEST; capFor = t.investor.id },
                    onWithdraw = { capAction = CapAction.WITHDRAW; capFor = t.investor.id },
                    onPay = { payFor = t.investor.id },
                    history = s.entries.filter { it.investorId == t.investor.id }.sortedByDescending { it.effectiveAt },
                    payouts = s.payouts.filter { it.investorId == t.investor.id }.sortedByDescending { it.paidAt },
                    onVoidCapital = { voidCapId = it },
                    onVoidPayout = { voidPayId = it }
                )
            }
        }

        if (addPartner) AddPartnerDialog(onSave = { n, p, a -> vm.addPartner(n, p, a); addPartner = false }, onDismiss = { addPartner = false })

        val capPartner = capFor?.let { id -> s.totals.firstOrNull { it.investor.id == id } }
        if (capPartner != null) {
            val invest = capAction == CapAction.INVEST
            CapitalDialog(
                title = (if (invest) "Add investment - " else "Withdraw capital - ") + capPartner.investor.name,
                info = "Current capital ${Fmt.money(capPartner.currentCapital)}. The new amount counts for profit from next month.",
                max = if (invest) Long.MAX_VALUE else capPartner.currentCapital,
                onSave = { a, n -> if (invest) vm.invest(capPartner.investor.id, a, n) else vm.withdraw(capPartner.investor.id, a, n); capFor = null },
                onDismiss = { capFor = null }
            )
        }

        val payPartner = payFor?.let { id -> s.totals.firstOrNull { it.investor.id == id } }
        if (payPartner != null) {
            // Profit is paid for the month shown, and only up to what is still due for that month.
            val line = s.month.lines.firstOrNull { it.investor.id == payPartner.investor.id }
            val due = maxOf(0L, line?.remaining ?: 0L)
            AmountDialog(
                key = payPartner.investor.id,
                title = "Pay profit - ${payPartner.investor.name}",
                info = "Profit for ${SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date(r.range.startInclusive))}: " +
                    "${Fmt.money(line?.profit ?: 0L)}, paid ${Fmt.money(line?.paid ?: 0L)}. This is not capital.",
                label = "Amount paid now",
                outstanding = due,
                onSave = { a -> vm.payProfit(payPartner.investor.id, r.range.startInclusive, a); payFor = null },
                onDismiss = { payFor = null }
            )
        }
        voidCapId?.let { id ->
            ConfirmDialog("Cancel this entry?", "It stays in history but no longer counts. The money goes back or out of the account.", "Cancel entry", { vm.voidCapital(id); voidCapId = null }, { voidCapId = null }, destructive = true)
        }
        voidPayId?.let { id ->
            ConfirmDialog("Cancel this profit payment?", "The money goes back to the account and the profit becomes due again.", "Cancel payment", { vm.voidPayout(id); voidPayId = null }, { voidPayId = null }, destructive = true)
        }
    }
}

@Composable
private fun PartnerCard(
    t: InvestorTotals,
    open: Boolean,
    onToggle: () -> Unit,
    onInvest: () -> Unit,
    onWithdraw: () -> Unit,
    onPay: () -> Unit,
    history: List<com.mobileshop.manager.data.CapitalEntry>,
    payouts: List<com.mobileshop.manager.data.InvestorPayout>,
    onVoidCapital: (Long) -> Unit,
    onVoidPayout: (Long) -> Unit
) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(t.investor.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onToggle) { Text(if (open) "Hide" else "Details") }
            }
            Text("Current investment ${Fmt.money(t.currentCapital)}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Profit earned (finished months) ${Fmt.money(t.accumulatedProfit)}  ·  paid ${Fmt.money(t.profitPaid)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Profit payable ${Fmt.money(t.profitPayable)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (open) {
                Text(
                    "First investment ${Fmt.money(t.initialInvestment)}  ·  total put in ${Fmt.money(t.totalInvested)}  ·  total taken out ${Fmt.money(t.totalWithdrawn)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SectionTitle("Capital history")
                if (history.isEmpty()) Text("No entries.", style = MaterialTheme.typography.bodySmall)
                history.forEach { e ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (e.kind == CapitalKind.INVEST) "+ " else "- ") + Fmt.money(e.amount) + if (e.voided) " (cancelled)" else "",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text("${Fmt.date(e.effectiveAt)} · ${e.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!e.voided) TextButton(onClick = { onVoidCapital(e.id) }) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                    }
                }
                SectionTitle("Profit payments")
                if (payouts.isEmpty()) Text("Nothing paid yet.", style = MaterialTheme.typography.bodySmall)
                payouts.forEach { p ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Fmt.money(p.amount) + if (p.voided) " (cancelled)" else "", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "For ${SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date(p.monthStart))} · paid ${Fmt.date(p.paidAt)}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!p.voided) TextButton(onClick = { onVoidPayout(p.id) }) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onInvest) { Text("Invest") }
                TextButton(onClick = onWithdraw) { Text("Withdraw") }
                TextButton(onClick = onPay) { Text("Pay profit") }
            }
        }
    }
}

@Composable
private fun AddPartnerDialog(onSave: (String, String, Long) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add partner") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(name, { name = it; error = null }, "Name")
                AppTextField(phone, { phone = it }, "Phone (optional)")
                MoneyField(amount, { amount = it; error = null }, "Investment (cash put in)", error = error, imeAction = ImeAction.Done)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = if (amount.isBlank()) Validated.Valid(0L) else Validators.validatePaymentAmount(amount, Long.MAX_VALUE)
                if (name.isBlank()) error = "Enter the partner's name"
                else if (v is Validated.Valid) onSave(name, phone, v.value)
                else error = "Enter a valid amount"
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

@Composable
private fun CapitalDialog(title: String, info: String, max: Long, onSave: (Long, String) -> Unit, onDismiss: () -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(info, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyField(amount, { amount = it; error = null }, "Amount", error = error)
                AppTextField(note, { note = it }, "Note (optional)", imeAction = ImeAction.Done)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (val v = Validators.validatePaymentAmount(amount, max)) {
                    is Validated.Valid -> if (v.value <= 0L) error = "Enter an amount above 0" else onSave(v.value, note)
                    is Validated.Invalid -> error = "Enter an amount between 1 and ${Fmt.money(max)}"
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

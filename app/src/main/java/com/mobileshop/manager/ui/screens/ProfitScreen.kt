package com.mobileshop.manager.ui.screens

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
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.domain.ExpenseCategories
import com.mobileshop.manager.domain.PartnerLine
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.viewmodel.ProfitViewModel
import com.mobileshop.manager.util.Fmt
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfitScreen(vm: ProfitViewModel, onBack: () -> Unit) {
    val state by vm.data.collectAsState()
    var adding by rememberSaveable { mutableStateOf(false) }
    var payFor by rememberSaveable { mutableStateOf<String?>(null) }
    var voidExpenseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var voidPayoutId by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)

    Column(Modifier.fillMaxSize()) {
        AppTopBar("Profit & expenses", onBack = onBack)
        val s = state
        if (s == null) {
            CenteredProgress()
            return@Column
        }
        val r = s.report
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Sales", Fmt.money(r.salesTotal), Modifier.weight(1f))
                    StatCard("Gross profit", Fmt.money(r.grossProfit), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Expenses", Fmt.money(r.expenseTotal), Modifier.weight(1f))
                    StatCard(
                        "Net profit", Fmt.money(r.netProfit), Modifier.weight(1f), highlight = true,
                        valueColor = if (r.netProfit >= 0) Success else Danger, caption = "gross profit - expenses"
                    )
                }
            }

            item { SectionTitle("Expenses") }
            item { OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Add expense") } }
            if (s.expenses.isEmpty()) item { Text("No expenses recorded this month.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.expenses, key = { "e${it.id}" }) { e -> ExpenseRow(e) { voidExpenseId = e.id } }

            item { SectionTitle("Partners") }
            if (r.partners.isEmpty()) item { Text("No partner deals in this month's sales.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(r.partners, key = { "p${it.name}" }) { line ->
                PartnerCard(line) { payFor = line.name }
            }
            if (r.partners.isNotEmpty()) {
                item {
                    StatCard("Your (shop) share", Fmt.money(r.shopShare), highlight = true, caption = "net profit - partners' net shares")
                }
            }
            if (s.payouts.isNotEmpty()) {
                item { SectionTitle("Partner payouts this month") }
                items(s.payouts, key = { "d${it.id}" }) { d ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${d.partnerName} - ${Fmt.money(d.amount)}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                (if (d.voided) "Cancelled · " else "") + Fmt.date(d.paidAt),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!d.voided) TextButton(onClick = { voidPayoutId = d.id }) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }

        if (adding) AddExpenseDialog(onSave = { c, a, n -> vm.addExpense(c, a, n); adding = false }, onDismiss = { adding = false })
        val partner = payFor?.let { name -> r.partners.firstOrNull { it.name == name } }
        if (partner != null) {
            AmountDialog(
                key = partner.name.hashCode().toLong(),
                title = "Pay ${partner.name}",
                info = "Net share this month ${Fmt.money(partner.netShare)}, paid so far ${Fmt.money(partner.paid)}",
                label = "Amount paid now",
                outstanding = maxOf(0L, partner.remaining),
                onSave = { amount -> vm.payPartner(partner.name, r.range.startInclusive, amount); payFor = null },
                onDismiss = { payFor = null }
            )
        }
        voidExpenseId?.let { id ->
            ConfirmDialog("Cancel this expense?", "It stays in history but no longer counts, and the money goes back to the account.", "Cancel expense", { vm.voidExpense(id); voidExpenseId = null }, { voidExpenseId = null }, destructive = true)
        }
        voidPayoutId?.let { id ->
            ConfirmDialog("Cancel this payout?", "The money goes back to the account and the amount becomes due again.", "Cancel payout", { vm.voidPayout(id); voidPayoutId = null }, { voidPayoutId = null }, destructive = true)
        }
    }
}

@Composable
private fun ExpenseRow(e: Expense, onVoid: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.category + if (e.voided) " (cancelled)" else "", style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(Fmt.date(e.spentAt), e.note).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!e.voided) TextButton(onClick = onVoid) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
            }
            Text(Fmt.money(e.amount), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PartnerCard(line: PartnerLine, onPay: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(line.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("Share of profit ${Fmt.money(line.grossShare)}  -  expenses ${Fmt.money(line.expenseShare)}", style = MaterialTheme.typography.bodySmall)
            Text("Net share ${Fmt.money(line.netShare)}  ·  paid ${Fmt.money(line.paid)}", style = MaterialTheme.typography.bodyMedium)
            Text("Still due ${Fmt.money(line.remaining)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (line.remaining > 0) TextButton(onClick = onPay) { Text("Pay partner") }
        }
    }
}

@Composable
private fun AddExpenseDialog(onSave: (String, Long, String) -> Unit, onDismiss: () -> Unit) {
    var category by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipRow(ExpenseCategories.defaults, category.takeIf { it in ExpenseCategories.defaults }, { it }, { category = it })
                AppTextField(category, { category = it }, "Category")
                MoneyField(amount, { amount = it; error = null }, "Amount", error = error)
                AppTextField(note, { note = it }, "Note (optional)")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = Validators.validatePaymentAmount(amount, Long.MAX_VALUE)
                if (category.isBlank()) error = "Choose or type a category"
                else if (v is Validated.Valid && v.value > 0L) onSave(category, v.value, note)
                else error = "Enter an amount above 0"
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

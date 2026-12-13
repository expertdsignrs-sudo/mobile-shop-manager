package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.PartyKind
import com.mobileshop.manager.domain.PayKind
import com.mobileshop.manager.domain.Reminder
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.viewmodel.AccountsViewModel
import com.mobileshop.manager.util.Fmt

private enum class AccountsTab(val label: String) {
    CASH("Cash & bank"), CUSTOMERS("Customers"), SUPPLIERS("Suppliers"), PAYMENTS("Payments")
}

@Composable
fun AccountsScreen(vm: AccountsViewModel, shopName: String = "", onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var tab by rememberSaveable { mutableStateOf(AccountsTab.CASH) }
    var statementFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var reverseFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingAccount by rememberSaveable { mutableStateOf(false) }
    var editOpeningFor by rememberSaveable { mutableStateOf<Long?>(null) }
    MessageEffect(vm.message, vm::consumeMessage)

    if (addingAccount) {
        AccountDialog(
            title = "New account", initialName = "", initialBank = true, initialOpening = "", nameEditable = true,
            onSave = { name, bank, opening, fail -> vm.addAccount(name, bank, opening) { err -> if (err == null) addingAccount = false else fail(err) } },
            onDismiss = { addingAccount = false }
        )
    }
    state?.accountBalances?.firstOrNull { it.account.id == editOpeningFor }?.let { ab ->
        AccountDialog(
            title = ab.account.name, initialName = ab.account.name, initialBank = ab.account.type == "BANK",
            initialOpening = ab.account.openingBalance.toString(), nameEditable = false,
            onSave = { _, _, opening, fail -> vm.setOpening(ab.account.id, opening) { err -> if (err == null) editOpeningFor = null else fail(err) } },
            onDismiss = { editOpeningFor = null }
        )
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar("Accounts & ledgers", onBack = onBack)
        val s = state
        if (s == null) {
            CenteredProgress()
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ChipRow(AccountsTab.values().toList(), tab, { it.label }, { tab = it }) }
            when (tab) {
                AccountsTab.CASH -> {
                    item {
                        StatCard(
                            "Total cash & bank", Fmt.money(s.accountBalances.sumOf { it.balance }),
                            highlight = true, caption = "opening balance + money received - money paid out"
                        )
                    }
                    if (s.accountBalances.isEmpty()) {
                        item { EmptyState("No money recorded yet", "The Cash account is created with your first sale or purchase.") }
                    }
                    items(s.accountBalances, key = { it.account.id }) { ab ->
                        LedgerRow(
                            ab.account.name,
                            ab.account.type.lowercase().replaceFirstChar { it.uppercase() } + " - tap to set opening balance",
                            ab.balance, { editOpeningFor = ab.account.id }
                        )
                    }
                    item {
                        com.mobileshop.manager.ui.components.PrimaryButton("Add bank or wallet account", onClick = { addingAccount = true }, writes = true)
                    }
                    item {
                        TextButton(onClick = { vm.runCheck() }) { Text("Check data for mistakes") }
                    }
                }
                AccountsTab.CUSTOMERS -> {
                    val rows = s.partyBalances.filter { it.party.kind == PartyKind.CUSTOMER }
                    item { StatCard("Customers owe you", Fmt.money(rows.sumOf { it.balance })) }
                    if (rows.isEmpty()) item { EmptyState("No credit customers", "A customer appears here when a sale is not paid in full.") }
                    items(rows, key = { it.party.id }) { pb ->
                        LedgerRow(pb.party.name, pb.party.phone, pb.balance, { statementFor = pb.party.id })
                    }
                }
                AccountsTab.SUPPLIERS -> {
                    val rows = s.partyBalances.filter { it.party.kind == PartyKind.SUPPLIER }
                    item { StatCard("You owe suppliers", Fmt.money(rows.sumOf { it.balance })) }
                    if (rows.isEmpty()) item { EmptyState("No suppliers yet", "Suppliers appear when you enter a supplier name on a purchase.") }
                    items(rows, key = { it.party.id }) { pb ->
                        LedgerRow(pb.party.name, pb.party.phone, pb.balance, { statementFor = pb.party.id })
                    }
                }
                AccountsTab.PAYMENTS -> {
                    item { SectionTitle("Every payment, newest first") }
                    if (s.payments.isEmpty()) item { EmptyState("No payments yet", "Payments are recorded with each sale and purchase.") }
                    val reversedIds = s.payments.mapNotNull { it.reversalOf }.toSet()
                    items(s.payments.sortedByDescending { it.paidAt * 1000 + it.id }, key = { it.id }) { p ->
                        PaymentRow(p, s.accounts.firstOrNull { it.id == p.accountId }?.name ?: "?", canReverse = p.reversalOf == null && p.id !in reversedIds) {
                            reverseFor = p.id
                        }
                    }
                }
            }
        }

        val party = statementFor?.let { id -> s.parties.firstOrNull { it.id == id } }
        if (party != null) {
            val owed = s.partyBalances.firstOrNull { it.party.id == party.id }?.balance ?: 0L
            StatementDialog(
                party, Ledger.statement(party, s.sales, s.purchases, s.payments, s.returns),
                reminder = if (party.kind == PartyKind.CUSTOMER && owed > 0) {
                    { language -> sendReminder(context, shopName, party, owed, language) }
                } else null
            ) { statementFor = null }
        }
        val rev = reverseFor
        if (rev != null) {
            ConfirmDialog(
                title = "Reverse this payment?",
                text = "A matching negative entry is added so the balances go back as before. The original stays in history.",
                confirmLabel = "Reverse",
                destructive = true,
                onConfirm = { vm.reverse(rev, ""); reverseFor = null },
                onDismiss = { reverseFor = null }
            )
        }
        val check = vm.checkResult
        if (check != null) {
            AlertDialog(
                onDismissRequest = vm::closeCheck,
                title = { Text(if (check.isEmpty()) "No mismatch found in the checks listed here" else "${check.size} problem(s) found") },
                text = {
                    Text(
                        if (check.isEmpty()) "Stock, payments, customer and supplier balances and cash all match."
                        else check.take(12).joinToString("\n") { "${it.where}: ${it.message}" }
                    )
                },
                confirmButton = { TextButton(onClick = vm::closeCheck) { Text("OK") } }
            )
        }
    }
}

@Composable
private fun LedgerRow(title: String, subtitle: String, balance: Long, onClick: (() -> Unit)?) {
    Card(
        modifier = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(Fmt.money(balance), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PaymentRow(p: Payment, accountName: String, canReverse: Boolean, onReverse: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                val what = when (p.kind) { PayKind.RECEIPT -> "Received"; PayKind.REFUND -> "Refund to customer"; else -> "Paid out" }
                Text(if (p.amount < 0) "$what (reversal)" else what, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(accountName, Fmt.date(p.paidAt), p.note).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canReverse) TextButton(onClick = onReverse) { Text("Reverse", color = MaterialTheme.colorScheme.error) }
            }
            Text(Fmt.money(p.amount), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StatementDialog(
    party: Party, lines: List<Ledger.StatementLine>,
    reminder: ((Reminder.Language) -> Unit)?, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(party.name) },
        text = {
            Column {
                if (party.openingBalance != 0L) Text("Opening balance ${Fmt.money(party.openingBalance)}", style = MaterialTheme.typography.bodySmall)
                if (lines.isEmpty()) Text("Nothing recorded yet.")
                lines.takeLast(30).forEach {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(it.text, style = MaterialTheme.typography.bodyMedium)
                            Text(Fmt.date(it.at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            (if (it.debit > 0) "+" else "-") + Fmt.money(if (it.debit > 0) it.debit else it.credit) + "\n= " + Fmt.money(it.balance),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = if (reminder != null) {
            {
                Row {
                    TextButton(onClick = { reminder(Reminder.Language.ROMAN_URDU) }) { Text("WhatsApp (Urdu)") }
                    TextButton(onClick = { reminder(Reminder.Language.ENGLISH) }) { Text("WhatsApp (English)") }
                }
            }
        } else null
    )
}

/** Opens WhatsApp with the reminder typed in. The shopkeeper presses Send; the app never sends anything itself. */
private fun sendReminder(context: android.content.Context, shop: String, party: Party, owed: Long, language: Reminder.Language) {
    val number = Reminder.whatsappNumber(party.phone)
    if (number == null) {
        android.widget.Toast.makeText(context, "This customer has no valid phone number.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    val link = Reminder.link(number, Reminder.message(shop, party.name, owed, language))
    try {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(link)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "No app can open WhatsApp links on this phone.", android.widget.Toast.LENGTH_LONG).show()
    }
}

/** Create a cash/bank account, or (name locked) set what an account already held when the app started being used. */
@Composable
private fun AccountDialog(
    title: String, initialName: String, initialBank: Boolean, initialOpening: String, nameEditable: Boolean,
    onSave: (name: String, bank: Boolean, opening: Long, fail: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bank by remember { mutableStateOf(initialBank) }
    var opening by remember { mutableStateOf(initialOpening) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (nameEditable) {
                    com.mobileshop.manager.ui.components.AppTextField(name, { name = it; error = null }, "Account name (e.g. Meezan Bank, JazzCash)", error = error)
                    ChipRow(listOf(false, true), bank, { if (it) "Bank / wallet" else "Cash" }, { bank = it })
                }
                com.mobileshop.manager.ui.components.MoneyField(
                    opening, { opening = it; if (!nameEditable) error = null }, "Opening balance (money already in it)",
                    error = if (nameEditable) null else error,
                    hint = "Only for money that was there before you started using the app"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = opening.filter { it.isDigit() }.ifEmpty { "0" }.toLongOrNull()
                if (amount == null || amount > 100_000_000L) error = "Enter a smaller amount"
                else onSave(name, bank, amount) { msg -> error = msg }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

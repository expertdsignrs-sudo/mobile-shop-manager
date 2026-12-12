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
import com.mobileshop.manager.domain.DayClose
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.viewmodel.AccountsViewModel
import com.mobileshop.manager.util.Fmt

/** End-of-day summary for any day, plus a cash-in-drawer check for today. Reads existing records only. */
@Composable
fun DayCloseScreen(vm: AccountsViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val today = remember { DayClose.dayBounds(System.currentTimeMillis()).first }
    var dayStart by rememberSaveable { mutableStateOf(today) }
    var counted by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        AppTopBar("Day close", onBack = onBack)
        val s = state
        if (s == null) {
            CenteredProgress()
            return@Column
        }
        val (start, end) = DayClose.dayBounds(dayStart)
        val sum = DayClose.summarize(start, end, s.accounts, s.sales, s.purchases, s.payments, s.expenses)
        val isToday = start == today

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { dayStart = DayClose.dayBounds(start - 1).first }) { Text("< Earlier") }
                    Text(
                        (if (isToday) "Today, " else "") + Fmt.date(start),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    TextButton(onClick = { dayStart = DayClose.dayBounds(end).first }, enabled = !isToday) { Text("Later >") }
                }
            }
            item {
                StatCard("Sold", Fmt.money(sum.salesValue), highlight = true, caption = "${sum.salesCount} sale(s), ${sum.unitsSold} unit(s)")
            }
            item { StatCard("Profit on today's sales", Fmt.money(sum.salesProfit), caption = "selling price minus cost, before expenses") }
            item { StatCard("Bought", Fmt.money(sum.purchasesValue), caption = "${sum.purchasesCount} purchase(s)") }
            item { StatCard("Expenses", Fmt.money(sum.expensesTotal)) }
            item { SectionTitle("Money in and out") }
            items(sum.moves, key = { it.account.id }) { m ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(m.account.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("In ${Fmt.money(m.moneyIn)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Out ${Fmt.money(m.moneyOut)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Net ${Fmt.money(m.net)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            item { StatCard("Net money for the day", Fmt.money(sum.netCash), caption = "all accounts: in minus out") }

            if (isToday) {
                val cashAccounts = s.accountBalances.filter { it.account.type == "CASH" }
                val expected = cashAccounts.sumOf { it.balance }
                item { SectionTitle("Count the cash drawer") }
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("The books say the cash accounts hold ${Fmt.money(expected)}.", style = MaterialTheme.typography.bodyMedium)
                            MoneyField(counted, { counted = it }, "Cash you counted")
                            val c = counted.toLongOrNull()
                            if (c != null) {
                                val diff = DayClose.difference(c, expected)
                                Text(
                                    when {
                                        diff == 0L -> "Matches the books."
                                        diff > 0 -> "You have ${Fmt.money(diff)} MORE than the books. Check for a sale or payment that was not entered."
                                        else -> "You have ${Fmt.money(-diff)} LESS than the books. Check for an expense or payout that was not entered."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (diff == 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

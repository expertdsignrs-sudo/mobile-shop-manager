package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.DateField
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.NumberField
import com.mobileshop.manager.ui.components.PickerDialog
import com.mobileshop.manager.ui.components.PrimaryButton
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.components.SelectorField
import com.mobileshop.manager.ui.components.StatCard
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.viewmodel.SaleFormViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun SaleFormScreen(vm: SaleFormViewModel, onBack: () -> Unit) {
    val products by vm.products.collectAsState()
    val partners by vm.partners.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    val input = vm.input
    val errors = vm.errors
    val selected = vm.selected
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { AppTopBar("Sell phone", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (vm.cart.isNotEmpty()) {
                SectionTitle("On this invoice")
                vm.cart.forEachIndexed { i, line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                            androidx.compose.material3.Text(line.label, style = MaterialTheme.typography.bodyMedium)
                            androidx.compose.material3.Text(
                                "${line.data.quantity} x ${Fmt.money(line.data.unitPrice)} = ${Fmt.money(line.data.unitPrice * line.data.quantity)}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        androidx.compose.material3.TextButton(onClick = { vm.removeFromCart(i) }) {
                            androidx.compose.material3.Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                StatCard("Invoice so far", Fmt.money(vm.cartTotal), highlight = true)
            }
            SectionTitle(if (vm.cart.isEmpty()) "Phone" else "Next item")
            SelectorField(
                label = "Phone being sold",
                value = selected?.let { Labels.product(it.brand, it.model, it.ramGb, it.storageGb, it.colour) },
                placeholder = "Tap to choose an unsold phone",
                onClick = { picking = true },
                error = errors[Field.PRODUCT]
            )
            if (selected != null) {
                if (selected.imei1 != null) {
                    androidx.compose.material3.Text(
                        "IMEI " + listOfNotNull(selected.imei1, selected.imei2).joinToString(" / ") +
                            "  (recorded automatically)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val scanImei = com.mobileshop.manager.ui.components.rememberImeiScanner { v -> vm.edit(Field.IMEI1) { it.copy(imei = v) } }
                    NumberField(
                        input.imei, { v -> vm.edit(Field.IMEI1) { it.copy(imei = v) } },
                        "IMEI of the unit sold (optional)", error = errors[Field.IMEI1], maxLength = 15,
                        trailing = { com.mobileshop.manager.ui.components.ScanButton(scanImei) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(
                        input.quantity, { v -> vm.edit(Field.QUANTITY) { it.copy(quantity = v) } }, "Quantity",
                        Modifier.weight(1f), error = errors[Field.QUANTITY], maxLength = 5,
                        hint = "${selected.quantity} unsold"
                    )
                    MoneyField(
                        input.unitPrice, { v -> vm.edit(Field.UNIT_PRICE) { it.copy(unitPrice = v) } },
                        "Sale price (each)", Modifier.weight(1f), error = errors[Field.UNIT_PRICE]
                    )
                }
                val total = vm.total
                val profit = vm.profit
                if (total != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("Total", Fmt.money(total), Modifier.weight(1f), highlight = true)
                        if (profit != null) {
                            StatCard(
                                "Profit", Fmt.money(profit), Modifier.weight(1f),
                                valueColor = if (profit >= 0) Success else Danger,
                                caption = "Sale price - purchase price"
                            )
                        }
                    }
                    val cut = vm.partnerShareAmount
                    if (cut != null && profit != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatCard("Partner share", Fmt.money(cut), Modifier.weight(1f))
                            StatCard("Your share", Fmt.money(profit - cut), Modifier.weight(1f), highlight = true)
                        }
                    }
                }

                PartnerSection(
                    enabled = vm.partnerOn,
                    onToggle = vm::switchPartner,
                    name = input.partnerName, capital = input.partnerCapital, share = input.partnerShare,
                    errors = errors,
                    onName = { v -> vm.edit(Field.PARTNER_NAME) { it.copy(partnerName = v) } },
                    onCapital = { v -> vm.edit(Field.PARTNER_CAPITAL) { it.copy(partnerCapital = v) } },
                    onShare = { v -> vm.edit(Field.PARTNER_SHARE) { it.copy(partnerShare = v) } },
                    knownNames = partners.map { it.name }
                )
            }

            if (selected != null) {
                androidx.compose.material3.OutlinedButton(onClick = { vm.addToCart() }, modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.Text("Add to invoice and sell another item")
                }
            }

            SectionTitle("Buyer (optional)")
            AppTextField(
                input.customerName, { v -> vm.edit(Field.CUSTOMER_NAME) { it.copy(customerName = v) } }, "Customer name (optional)",
                error = errors[Field.CUSTOMER_NAME], capitalization = KeyboardCapitalization.Words
            )
            AppTextField(
                input.customerPhone, { v -> vm.edit(Field.CUSTOMER_PHONE) { it.copy(customerPhone = v) } }, "Customer phone (optional)",
                error = errors[Field.CUSTOMER_PHONE], keyboardType = KeyboardType.Phone
            )

            SectionTitle("Payment")
            ChipRow(
                PaymentStatus.values().toList(), input.paymentStatus, { it.label },
                { s -> vm.edit(Field.AMOUNT_PAID) { it.copy(paymentStatus = s) } }
            )
            if (input.paymentStatus == PaymentStatus.PARTIAL) {
                MoneyField(
                    input.amountPaid, { v -> vm.edit(Field.AMOUNT_PAID) { it.copy(amountPaid = v) } },
                    "Amount received so far", error = errors[Field.AMOUNT_PAID]
                )
            }
            val accountList by vm.accounts.collectAsState()
            if (accountList.size > 1) {
                Text("Money received into", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.mobileshop.manager.ui.components.AccountPicker(accountList, input.accountId) { id -> vm.edit(Field.AMOUNT_PAID) { it.copy(accountId = id) } }
            }
            DateField("Sale date", input.soldAt, { m -> vm.edit(Field.DATE) { it.copy(soldAt = m) } }, error = errors[Field.DATE])
            AppTextField(
                input.note, { v -> vm.edit(Field.NOTE) { it.copy(note = v) } }, "Note (optional)",
                error = errors[Field.NOTE], imeAction = ImeAction.Done
            )

            Spacer(Modifier.height(8.dp))
            PrimaryButton(if (vm.cart.isEmpty()) "Mark as sold" else "Record invoice", onClick = { vm.save(onBack) }, busy = vm.saving, writes = true)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (picking) {
        PickerDialog(
            title = "Choose phone",
            items = products.orEmpty(),
            primaryText = { Labels.name(it.brand, it.model) },
            secondaryText = {
                listOfNotNull(
                    Labels.product("", "", it.ramGb, it.storageGb, it.colour).ifEmpty { null },
                    "Cost ${Fmt.money(it.purchasePrice)}",
                    "${it.quantity} unsold",
                    it.imei1?.let { i -> "IMEI $i" }
                ).joinToString(" · ")
            },
            searchText = { listOfNotNull(it.brand, it.model, it.colour, it.imei1, it.imei2).joinToString(" ") },
            onPick = { vm.select(it); picking = false },
            onDismiss = { picking = false },
            emptyMessage = "No unsold phones. Record a purchase first."
        )
    }
}

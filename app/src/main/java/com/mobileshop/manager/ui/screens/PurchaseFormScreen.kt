package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.Labels
import com.mobileshop.manager.domain.PurchaseMode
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
import com.mobileshop.manager.ui.viewmodel.PurchaseFormViewModel
import com.mobileshop.manager.util.Fmt

@Composable
fun PurchaseFormScreen(vm: PurchaseFormViewModel, onBack: () -> Unit) {
    val bulk by vm.bulkProducts.collectAsState()
    val partners by vm.partners.collectAsState()
    var picking by rememberSaveable { mutableStateOf(false) }
    val input = vm.input
    val errors = vm.errors
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { AppTopBar("New purchase", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChipRow(
                PurchaseMode.values().toList(), input.mode,
                { if (it == PurchaseMode.NEW_PHONE) "New phone" else "Restock" },
                vm::setMode
            )

            if (input.mode == PurchaseMode.NEW_PHONE) {
                ProductFields(
                    input.product, errors, vm::editProduct,
                    quantityLabel = "Quantity purchased",
                    partnerNames = partners.map { it.name }
                )
                Text(
                    "Saved as Unsold. Sell it later from the Stock tab in one tap.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                SectionTitle("Item to restock")
                val target = vm.restockTarget
                SelectorField(
                    label = "Item",
                    value = target?.let { Labels.product(it.brand, it.model, it.ramGb, it.storageGb, it.colour) },
                    placeholder = "Tap to choose an item",
                    onClick = { picking = true },
                    error = errors[Field.PRODUCT]
                )
                Text(
                    "Only items without an IMEI can be restocked. A phone with an IMEI is a new purchase.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (target != null) {
                    Text(
                        "Currently ${target.quantity} in stock at ${Fmt.money(target.purchasePrice)} each",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField(
                        input.restockQuantity, { v -> vm.edit(Field.QUANTITY) { it.copy(restockQuantity = v) } },
                        "Quantity", Modifier.weight(1f), error = errors[Field.QUANTITY], maxLength = 6
                    )
                    MoneyField(
                        input.restockCost, { v -> vm.edit(Field.PURCHASE_PRICE) { it.copy(restockCost = v) } },
                        "Price (each)", Modifier.weight(1f), error = errors[Field.PURCHASE_PRICE]
                    )
                }
            }

            SectionTitle("Supplier (optional)")
            AppTextField(
                input.supplierName, { v -> vm.edit(Field.SUPPLIER_NAME) { it.copy(supplierName = v) } }, "Supplier name (optional)",
                error = errors[Field.SUPPLIER_NAME], capitalization = KeyboardCapitalization.Words
            )
            AppTextField(
                input.supplierPhone, { v -> vm.edit(Field.SUPPLIER_PHONE) { it.copy(supplierPhone = v) } },
                "Supplier phone (optional)", error = errors[Field.SUPPLIER_PHONE], keyboardType = KeyboardType.Phone
            )
            SectionTitle("Payment to supplier")
            ChipRow(
                PaymentStatus.values().toList(), input.paymentStatus, { it.label },
                { s -> vm.edit(Field.AMOUNT_PAID) { it.copy(paymentStatus = s) } }
            )
            if (input.paymentStatus == PaymentStatus.PARTIAL) {
                MoneyField(
                    input.amountPaid, { v -> vm.edit(Field.AMOUNT_PAID) { it.copy(amountPaid = v) } },
                    "Amount paid so far", error = errors[Field.AMOUNT_PAID]
                )
            }
            val accountList by vm.accounts.collectAsState()
            if (accountList.size > 1) {
                Text("Paid from", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.mobileshop.manager.ui.components.AccountPicker(accountList, input.accountId) { id -> vm.edit(Field.AMOUNT_PAID) { it.copy(accountId = id) } }
            }
            DateField("Purchase date", input.purchasedAt, { m -> vm.edit(Field.DATE) { it.copy(purchasedAt = m) } }, error = errors[Field.DATE])
            AppTextField(
                input.note, { v -> vm.edit(Field.NOTE) { it.copy(note = v) } }, "Note (optional)",
                error = errors[Field.NOTE], imeAction = ImeAction.Done
            )

            Spacer(Modifier.height(8.dp))
            PrimaryButton("Record purchase", onClick = { vm.save(onBack) }, busy = vm.saving, writes = true)
            Spacer(Modifier.height(24.dp))
        }
    }

    if (picking) {
        PickerDialog(
            title = "Choose item",
            items = bulk.orEmpty(),
            primaryText = { Labels.name(it.brand, it.model) },
            secondaryText = { "${it.quantity} unsold" },
            searchText = { listOfNotNull(it.brand, it.model, it.colour).joinToString(" ") },
            onPick = { vm.selectRestock(it); picking = false },
            onDismiss = { picking = false },
            emptyMessage = "No bulk items yet. Add an item without an IMEI first."
        )
    }
}

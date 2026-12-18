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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Imei
import com.mobileshop.manager.domain.ProductInput
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.CenteredProgress
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.EmptyState
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.NumberField
import com.mobileshop.manager.ui.components.PrimaryButton
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.viewmodel.ProductFormViewModel

/**
 * The fields shared by "add / edit phone" and "new phone purchase".
 *
 * Quick buy: only the model / name and the purchase price are required. Everything else sits
 * under "More details" and the optional partner deal is a single switch.
 */
@Composable
fun ProductFields(
    input: ProductInput,
    errors: Map<Field, String>,
    onEdit: (Field, (ProductInput) -> ProductInput) -> Unit,
    quantityLabel: String = "Quantity",
    partnerNames: List<String> = emptyList(),
    startExpanded: Boolean = false,
    alwaysShowQuantity: Boolean = false
) {
    val detailFields = setOf(Field.BRAND, Field.RAM, Field.STORAGE, Field.COLOUR, Field.IMEI2, Field.SELLING_PRICE)
    var more by rememberSaveable { mutableStateOf(startExpanded) }
    val showMore = more || errors.keys.any { it in detailFields }
    var partnerOn by rememberSaveable { mutableStateOf(input.partnerName.isNotBlank()) }
    val imeiTyped = input.imei1.isNotBlank() || input.imei2.isNotBlank()

    // A phone with an IMEI is always one unit.
    LaunchedEffect(imeiTyped) {
        if (imeiTyped && input.quantity != "0" && input.quantity != "1") {
            onEdit(Field.QUANTITY) { it.copy(quantity = "1") }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Phone")
        AppTextField(
            input.model, { v -> onEdit(Field.MODEL) { it.copy(model = v) } }, "Model / name",
            error = errors[Field.MODEL], capitalization = KeyboardCapitalization.Words
        )
        ImeiField(input.imei1, { v -> onEdit(Field.IMEI1) { it.copy(imei1 = v) } }, "IMEI 1 (optional)", errors[Field.IMEI1])
        MoneyField(
            input.purchasePrice, { v -> onEdit(Field.PURCHASE_PRICE) { it.copy(purchasePrice = v) } },
            "Purchase price", error = errors[Field.PURCHASE_PRICE]
        )
        if (!imeiTyped || alwaysShowQuantity) {
            NumberField(
                input.quantity, { v -> onEdit(Field.QUANTITY) { it.copy(quantity = v) } }, quantityLabel,
                error = errors[Field.QUANTITY], maxLength = 6,
                hint = if (imeiTyped) "A phone with an IMEI is one unit (0 or 1)" else null,
                imeAction = ImeAction.Done
            )
        } else if (Field.QUANTITY in errors) {
            Text(errors.getValue(Field.QUANTITY), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        TextButton(onClick = { more = !showMore }) {
            Text(if (showMore) "Hide extra details" else "More details: brand, RAM, storage, colour, IMEI 2, selling price")
        }
        if (showMore) {
            AppTextField(
                input.brand, { v -> onEdit(Field.BRAND) { it.copy(brand = v) } }, "Brand (optional)",
                error = errors[Field.BRAND], capitalization = KeyboardCapitalization.Words
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(
                    input.ram, { v -> onEdit(Field.RAM) { it.copy(ram = v) } }, "RAM (GB)",
                    Modifier.weight(1f), error = errors[Field.RAM], maxLength = 2
                )
                NumberField(
                    input.storage, { v -> onEdit(Field.STORAGE) { it.copy(storage = v) } }, "Storage (GB)",
                    Modifier.weight(1f), error = errors[Field.STORAGE], maxLength = 4
                )
            }
            AppTextField(
                input.colour, { v -> onEdit(Field.COLOUR) { it.copy(colour = v) } }, "Colour (optional)",
                error = errors[Field.COLOUR], capitalization = KeyboardCapitalization.Words
            )
            ImeiField(input.imei2, { v -> onEdit(Field.IMEI2) { it.copy(imei2 = v) } }, "IMEI 2 (dual SIM)", errors[Field.IMEI2])
            MoneyField(
                input.sellingPrice, { v -> onEdit(Field.SELLING_PRICE) { it.copy(sellingPrice = v) } },
                "Selling price (optional)", error = errors[Field.SELLING_PRICE],
                hint = "Leave empty to set the price when you sell"
            )
        }

        PartnerSection(
            enabled = partnerOn,
            onToggle = { on ->
                partnerOn = on
                if (!on) onEdit(Field.PARTNER_NAME) { it.copy(partnerName = "", partnerCapital = "", partnerShare = "") }
            },
            name = input.partnerName, capital = input.partnerCapital, share = input.partnerShare,
            errors = errors,
            onName = { v -> onEdit(Field.PARTNER_NAME) { it.copy(partnerName = v) } },
            onCapital = { v -> onEdit(Field.PARTNER_CAPITAL) { it.copy(partnerCapital = v) } },
            onShare = { v -> onEdit(Field.PARTNER_SHARE) { it.copy(partnerShare = v) } },
            knownNames = partnerNames
        )
    }
}

/** IMEI input with a live digit counter and a soft check-digit warning (never blocks saving). */
@Composable
fun ImeiField(value: String, onValueChange: (String) -> Unit, label: String, error: String?) {
    val digits = Imei.normalize(value)
    val hint = when {
        value.isBlank() -> null
        digits.length < Imei.LENGTH -> "${digits.length}/15 digits"
        else -> Imei.checksumWarning(digits)
    }
    val scan = com.mobileshop.manager.ui.components.rememberImeiScanner { imei -> onValueChange(imei) }
    AppTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { c -> c in '0'..'9' }.take(Imei.LENGTH)) },
        label = label, error = error, hint = hint,
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
        trailing = { com.mobileshop.manager.ui.components.ScanButton(scan) }
    )
}

@Composable
fun ProductFormScreen(vm: ProductFormViewModel, onBack: () -> Unit, onSell: (Long) -> Unit) {
    val partners by vm.partners.collectAsState()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            AppTopBar(if (vm.isEditing) "Edit phone" else "Add phone", onBack) {
                if (vm.isEditing && !vm.loading && !vm.notFound) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete phone")
                    }
                }
            }
        }
    ) { padding ->
        when {
            vm.loading -> CenteredProgress(Modifier.padding(padding))
            vm.notFound -> EmptyState("Item not found", "It may have been deleted.", Modifier.padding(padding))
            else -> Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProductFields(
                    vm.input, vm.errors, vm::edit,
                    quantityLabel = "Stock quantity",
                    partnerNames = partners.map { it.name },
                    startExpanded = vm.isEditing,
                    alwaysShowQuantity = vm.isEditing
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(if (vm.isEditing) "Save changes" else "Add phone", onClick = { vm.save(onBack) }, busy = vm.saving, writes = true)
                if (vm.isEditing && (vm.input.quantity.toIntOrNull() ?: 0) > 0) {
                    OutlinedButton(
                        onClick = { onSell(vm.productId) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Sell this phone") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this phone?",
            text = "It will be removed from inventory. Past sales and purchases stay in your history.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { confirmDelete = false; vm.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}

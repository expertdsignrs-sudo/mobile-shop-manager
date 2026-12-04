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

/** The fields shared by "add / edit phone" and "new phone purchase". */
@Composable
fun ProductFields(
    input: ProductInput,
    errors: Map<Field, String>,
    onEdit: (Field, (ProductInput) -> ProductInput) -> Unit,
    quantityLabel: String = "Stock quantity"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle("Phone details")
        AppTextField(
            input.brand, { v -> onEdit(Field.BRAND) { it.copy(brand = v) } }, "Brand",
            error = errors[Field.BRAND], capitalization = KeyboardCapitalization.Words
        )
        AppTextField(
            input.model, { v -> onEdit(Field.MODEL) { it.copy(model = v) } }, "Model",
            error = errors[Field.MODEL], capitalization = KeyboardCapitalization.Words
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
            input.colour, { v -> onEdit(Field.COLOUR) { it.copy(colour = v) } }, "Colour",
            error = errors[Field.COLOUR], capitalization = KeyboardCapitalization.Words
        )

        SectionTitle("IMEI (optional for accessories or bulk stock)")
        ImeiField(input.imei1, { v -> onEdit(Field.IMEI1) { it.copy(imei1 = v) } }, "IMEI 1", errors[Field.IMEI1])
        ImeiField(input.imei2, { v -> onEdit(Field.IMEI2) { it.copy(imei2 = v) } }, "IMEI 2 (dual SIM)", errors[Field.IMEI2])

        SectionTitle("Pricing and stock")
        MoneyField(
            input.purchasePrice, { v -> onEdit(Field.PURCHASE_PRICE) { it.copy(purchasePrice = v) } },
            "Purchase price", error = errors[Field.PURCHASE_PRICE]
        )
        MoneyField(
            input.sellingPrice, { v -> onEdit(Field.SELLING_PRICE) { it.copy(sellingPrice = v) } },
            "Selling price", error = errors[Field.SELLING_PRICE]
        )
        NumberField(
            input.quantity, { v -> onEdit(Field.QUANTITY) { it.copy(quantity = v) } }, quantityLabel,
            error = errors[Field.QUANTITY], maxLength = 6,
            hint = if (input.imei1.isNotBlank()) "A phone with an IMEI is one unit" else null,
            imeAction = ImeAction.Done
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
    AppTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { c -> c in '0'..'9' }.take(Imei.LENGTH)) },
        label = label, error = error, hint = hint,
        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
    )
}

@Composable
fun ProductFormScreen(vm: ProductFormViewModel, onBack: () -> Unit) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    MessageEffect(vm.message, vm::consumeMessage)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                ProductFields(vm.input, vm.errors, vm::edit)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(if (vm.isEditing) "Save changes" else "Add phone", onClick = { vm.save(onBack) }, busy = vm.saving)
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

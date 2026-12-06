package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.util.Fmt

/** Asks for one payment amount (1 .. [outstanding]); used to receive from a customer or pay a supplier. */
@Composable
fun AmountDialog(
    key: Long,
    title: String,
    info: String,
    label: String,
    outstanding: Long,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var amount by rememberSaveable(key) { mutableStateOf(outstanding.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(info, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                MoneyField(amount, { amount = it; error = null }, label, error = error, imeAction = ImeAction.Done)
                Text(
                    "Still due: ${Fmt.money(outstanding)}",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (val v = Validators.validatePaymentAmount(amount, outstanding)) {
                    is Validated.Valid -> if (v.value <= 0L) error = "Enter an amount above 0" else onSave(v.value)
                    is Validated.Invalid -> error = v.errors[Field.AMOUNT_PAID]
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

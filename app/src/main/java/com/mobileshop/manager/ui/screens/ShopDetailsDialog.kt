package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.ui.components.AppTextField

/** Edits the shop details printed on every invoice. */
@Composable
fun ShopDetailsDialog(current: ShopProfile?, onSave: (ShopProfile) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(current?.name.orEmpty()) }
    var owner by rememberSaveable { mutableStateOf(current?.owner.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(current?.address.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(current?.phone.orEmpty()) }
    var whatsapp by rememberSaveable { mutableStateOf(current?.whatsapp.orEmpty()) }
    var ntn by rememberSaveable { mutableStateOf(current?.ntn.orEmpty()) }
    var footer by rememberSaveable { mutableStateOf(current?.footer.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shop details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(name, { name = it }, "Shop name")
                AppTextField(owner, { owner = it }, "Owner / business name")
                AppTextField(address, { address = it }, "Address")
                AppTextField(phone, { phone = it }, "Contact number")
                AppTextField(whatsapp, { whatsapp = it }, "WhatsApp number")
                AppTextField(ntn, { ntn = it }, "NTN (optional)")
                AppTextField(footer, { footer = it }, "Invoice footer / terms")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(ShopProfile(1, name, owner, address, phone, whatsapp, ntn, footer, current?.logoFile))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

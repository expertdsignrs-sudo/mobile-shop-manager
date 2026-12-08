package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import java.io.File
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
    var logo by rememberSaveable { mutableStateOf(current?.logoFile) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && saveLogo(context, uri)) logo = LOGO_FILE
    }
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
                OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (logo != null) "Change logo (logo is set)" else "Choose logo")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(ShopProfile(1, name, owner, address, phone, whatsapp, ntn, footer, logo))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

const val LOGO_FILE = "shop_logo.png"

/** Shrinks the picked picture to at most ~400 px and keeps a private copy used on invoices. */
private fun saveLogo(context: Context, uri: Uri): Boolean = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > 800 || bounds.outHeight / sample > 800) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    if (bmp == null) false else {
        File(context.filesDir, LOGO_FILE).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        true
    }
} catch (e: Exception) {
    false
}

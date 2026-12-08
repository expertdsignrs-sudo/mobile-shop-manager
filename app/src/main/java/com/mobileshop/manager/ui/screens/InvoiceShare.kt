package com.mobileshop.manager.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.domain.Invoice
import com.mobileshop.manager.pdf.PdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Makes the invoice PDF in the app's cache and opens the share sheet (WhatsApp, print, save...). Returns false on failure. */
suspend fun shareInvoicePdf(context: Context, invoice: Invoice, shop: ShopProfile?): Boolean {
    val uri = withContext(Dispatchers.IO) {
        try {
            val logo = shop?.logoFile?.let { name -> File(context.filesDir, name).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }
            val dir = File(context.cacheDir, "exports").also { it.mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, invoice.number + ".pdf")
            file.writeBytes(PdfWriter.invoicePdf(shop, invoice, logo))
            FileProvider.getUriForFile(context, context.packageName + ".files", file)
        } catch (e: Exception) {
            null
        }
    } ?: return false
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, invoice.number)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Send invoice").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}

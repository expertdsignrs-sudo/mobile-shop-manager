package com.mobileshop.manager.ui.components

import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.mobileshop.manager.domain.ImeiScan

/**
 * Returns a function that opens Google's barcode scanner screen (part of Google Play services, so the app needs no camera
 * permission) and passes back the IMEI read from the box. If the scanner cannot be used the person is told to type it.
 */
@Composable
fun rememberImeiScanner(onImei: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    return remember(context, onImei) {
        {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39, Barcode.FORMAT_QR_CODE, Barcode.FORMAT_EAN_13)
                .enableAutoZoom()
                .build()
            val scanner = GmsBarcodeScanning.getClient(context, options)
            scanner.startScan()
                .addOnSuccessListener { barcode ->
                    val imei = ImeiScan.extract(barcode.rawValue)
                    if (imei != null) onImei(imei)
                    else Toast.makeText(context, "That barcode is not an IMEI. Scan the 15-digit IMEI barcode.", Toast.LENGTH_LONG).show()
                }
                .addOnFailureListener {
                    Toast.makeText(
                        context,
                        "The scanner is not available on this phone yet (it needs Google Play services and internet once). Type the IMEI instead.",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }
}

/** Small "Scan" button for the end of a text field. */
@Composable
fun ScanButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text("Scan") }
}

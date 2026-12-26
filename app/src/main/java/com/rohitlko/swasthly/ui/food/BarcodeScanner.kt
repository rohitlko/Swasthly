package com.rohitlko.swasthly.ui.food

import android.content.Context
import android.util.Log
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.rohitlko.swasthly.R
import com.rohitlko.swasthly.domain.expandShortAmericanBarcode
import com.rohitlko.swasthly.domain.productBarcode

/**
 * Opens Google's scanner, which is part of Google Play services, so the app needs no camera
 * permission. Closing the scanner calls neither function.
 */
fun scanBarcode(context: Context, onScanned: (barcode: String) -> Unit, onError: (message: Int) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_UPC_E,
        )
        .enableAutoZoom()
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { code ->
            val text = code.rawValue.orEmpty()
            val barcode = when (code.format) {
                Barcode.FORMAT_UPC_E -> expandShortAmericanBarcode(text)
                else -> productBarcode(text)
            }
            if (barcode != null) onScanned(barcode) else onError(R.string.product_scan_error)
        }
        .addOnFailureListener { e ->
            Log.w("BarcodeScanner", "Couldn't scan", e)
            // The first time, Google Play services still has to download the scanner.
            val isDownloading = (e as? MlKitException)?.errorCode == MlKitException.UNAVAILABLE
            onError(if (isDownloading) R.string.product_scan_downloading else R.string.product_scan_error)
        }
}

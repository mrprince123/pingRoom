package com.example.pingroom.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeHelper {

    /**
     * Generates a high-resolution QR code bitmap for a given text payload.
     */
    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bitmap
    }

    /**
     * Normalizes scanned QR string to clean Friend Code.
     * Supports "pingroom://invite/PR-XXXXXX", "pingroom://friend/PR-XXXXXX", or raw "PR-XXXXXX".
     */
    fun extractFriendCode(scannedText: String): String? {
        val trimmed = scannedText.trim()
        val code = when {
            trimmed.startsWith("pingroom://invite/", ignoreCase = true) -> {
                trimmed.substringAfter("pingroom://invite/")
            }
            trimmed.startsWith("pingroom://friend/", ignoreCase = true) -> {
                trimmed.substringAfter("pingroom://friend/")
            }
            trimmed.startsWith("PR-", ignoreCase = true) -> {
                trimmed
            }
            else -> {
                // If contains PR-
                val match = Regex("PR-[A-Z0-9]{4,8}", RegexOption.IGNORE_CASE).find(trimmed)
                match?.value
            }
        }
        return code?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    }
}

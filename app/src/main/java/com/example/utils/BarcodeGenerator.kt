package com.example.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

/** Generates crisp Code 128 barcodes and QR codes offline using ZXing. */
object BarcodeGenerator {
    fun createBarcodeBitmap(value: String, width: Int = 640, height: Int = 180): Bitmap? {
        if (value.isBlank()) return null
        return try {
            val matrix: BitMatrix = MultiFormatWriter().encode(
                value.trim(),
                BarcodeFormat.CODE_128,
                width,
                height,
                mapOf(EncodeHintType.MARGIN to 4)
            )
            bitMatrixToBitmap(matrix)
        } catch (_: Exception) {
            null
        }
    }

    fun createQrBitmap(value: String, size: Int = 420): Bitmap? {
        if (value.isBlank()) return null
        return try {
            val matrix: BitMatrix = MultiFormatWriter().encode(
                value.trim(),
                BarcodeFormat.QR_CODE,
                size,
                size,
                mapOf(EncodeHintType.MARGIN to 2)
            )
            bitMatrixToBitmap(matrix)
        } catch (_: Exception) {
            null
        }
    }

    private fun bitMatrixToBitmap(matrix: BitMatrix): Bitmap {
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val offset = y * w
            for (x in 0 until w) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}

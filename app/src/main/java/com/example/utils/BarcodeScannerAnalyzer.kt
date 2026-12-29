package com.example.utils

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * CameraX ImageAnalysis.Analyzer backed by ZXing MultiFormatReader.
 * Supports QR, Code 128, Code 39, EAN-13, EAN-8, UPC-A with duplicate-scan cooldown.
 */
class BarcodeScannerAnalyzer(
    private val onCodeDetected: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39,
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A
                ),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    private var lastValue: String = ""
    private var lastTimestamp: Long = 0L

    override fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val source = PlanarYUVLuminanceSource(
                data,
                image.width,
                image.height,
                0,
                0,
                image.width,
                image.height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(binaryBitmap)
            val text = result.text.orEmpty().trim()
            val now = System.currentTimeMillis()
            if (text.isNotEmpty() && (text != lastValue || now - lastTimestamp > 2200L)) {
                lastValue = text
                lastTimestamp = now
                onCodeDetected(text)
            }
        } catch (_: Exception) {
            // Frame had no readable barcode; silently continue
        } finally {
            reader.reset()
            image.close()
        }
    }
}

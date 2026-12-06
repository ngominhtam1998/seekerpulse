package com.seekerpulse.hardware

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import java.util.EnumMap

/**
 * Pure ZXing QR encoder (for Tap & Pay checkout QR) and CameraX YUV luminance QR decoder
 * (works on Seeker, standard Android phones, and emulators without Google Play Services).
 */
object QrTools {

    private val qrReader: MultiFormatReader by lazy {
        MultiFormatReader().apply {
            val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java)
            hints[DecodeHintType.POSSIBLE_FORMATS] = listOf(BarcodeFormat.QR_CODE)
            hints[DecodeHintType.TRY_HARDER] = true
            setHints(hints)
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 600): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
            hints[EncodeHintType.MARGIN] = 1
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val fg = Color.parseColor("#0B101B")
            val bg = Color.WHITE
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) fg else bg
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeQrFromYuv(
        yPlane: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int,
    ): String? {
        if (width <= 0 || height <= 0 || yPlane.isEmpty()) return null
        val compactY = if (rowStride == width && yPlane.size >= width * height) {
            yPlane
        } else {
            val out = ByteArray(width * height)
            for (row in 0 until height) {
                val srcOffset = row * rowStride
                if (srcOffset + width <= yPlane.size) {
                    System.arraycopy(yPlane, srcOffset, out, row * width, width)
                }
            }
            out
        }

        val source = PlanarYUVLuminanceSource(
            compactY,
            width,
            height,
            0,
            0,
            width,
            height,
            false,
        )
        return try {
            val result = qrReader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
            result.text
        } catch (_: Exception) {
            null
        } finally {
            qrReader.reset()
        }
    }
}

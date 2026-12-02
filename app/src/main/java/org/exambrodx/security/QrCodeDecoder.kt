package org.exambrodx.security

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * Decodes one QR code from a bounded ARGB pixel buffer.
 *
 * This class is platform-independent; callers own image decoding and must
 * obtain pixels only from a user-selected, readable image source.
 */
object QrCodeDecoder {
    fun decodePixels(width: Int, height: Int, pixels: IntArray): String? {
        if (
            width <= 0 || height <= 0 ||
            width.toLong() * height.toLong() > 4_194_304L ||
            pixels.size != width * height
        ) return null

        return try {
            val source = RGBLuminanceSource(width, height, pixels)
            QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            null
        }
    }
}

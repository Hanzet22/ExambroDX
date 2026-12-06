package org.exambrodx.security

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodeDecoderTest {
    @Test
    fun decodesAnHttpsExamUrlFromPixels() {
        val expected = "https://exam.example/session/42"
        val matrix = QRCodeWriter().encode(expected, BarcodeFormat.QR_CODE, 256, 256)
        val pixels = IntArray(matrix.width * matrix.height)

        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] =
                    if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }

        assertEquals(expected, QrCodeDecoder.decodePixels(matrix.width, matrix.height, pixels))
    }

    @Test
    fun rejectsInvalidPixelBuffers() {
        assertNull(QrCodeDecoder.decodePixels(0, 10, intArrayOf()))
        assertNull(QrCodeDecoder.decodePixels(2, 2, intArrayOf(0xFFFFFFFF.toInt())))
    }
}

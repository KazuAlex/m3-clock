// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import com.google.zxing.BarcodeFormat
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodeReaderTest {
    private fun image(size: Int, isBlack: (x: Int, y: Int) -> Boolean) = RGBLuminanceSource(
        size,
        size,
        IntArray(size * size) { if (isBlack(it % size, it / size)) 0 else 0xFFFFFF }
    )

    @Test
    fun aCode_isReadInAnyDirection() {
        val code = QRCodeWriter().encode("https://example.com/soap", BarcodeFormat.QR_CODE, 200, 200)
        assertEquals("https://example.com/soap", readQrCode(image(200) { x, y -> code[x, y] }))
        assertEquals("https://example.com/soap", readQrCode(image(200) { x, y -> code[y, 199 - x] }))
    }

    @Test
    fun anImageWithoutCode_givesNothing() = assertNull(readQrCode(image(200) { x, y -> (x / 20 + y / 20) % 2 == 0 }))
}

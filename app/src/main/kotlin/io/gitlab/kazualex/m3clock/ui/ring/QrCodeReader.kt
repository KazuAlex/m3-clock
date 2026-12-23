// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3clock.ui.ring

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** Looks for a QR code in the images of the camera. */
class QrCodeAnalyzer(private val onCode: (String) -> Unit) : ImageAnalysis.Analyzer {
    override fun analyze(image: ImageProxy) {
        image.use {
            // The first plane is the brightness of each pixel: all a QR code needs.
            val plane = it.planes[0]
            val pixels = ByteArray(plane.buffer.remaining()).also(plane.buffer::get)
            val width = minOf(it.width, plane.rowStride)
            val rows = minOf(it.height, pixels.size / plane.rowStride)
            val source = PlanarYUVLuminanceSource(pixels, plane.rowStride, rows, 0, 0, width, rows, false)
            readQrCode(source)?.let(onCode)
        }
    }
}

/** The content of the QR code in the image, whatever its direction. Null when there is none. */
internal fun readQrCode(image: LuminanceSource): String? = try {
    QRCodeReader()
        .decode(BinaryBitmap(HybridBinarizer(image)), mapOf(DecodeHintType.TRY_HARDER to true))
        .text
} catch (_: ReaderException) {
    null
}

package org.mz.mzdkplayer.tool

import androidx.compose.ui.graphics.asAndroidBitmap
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteInputQrCodeTest {
    @Test
    fun generatedCodesDecodeToTheServerUrlEvenForUnalignedRows() {
        val url = "http://192.168.1.123:9382"
        for (size in listOf(257, 512)) {
            val bitmap = checkNotNull(Tools.generateQRCode(url, size)).asAndroidBitmap()
            val pixels = IntArray(size * size)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            val source = RGBLuminanceSource(size, size, pixels)
            val result = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)))
            assertEquals(url, result.text)
        }
    }
}

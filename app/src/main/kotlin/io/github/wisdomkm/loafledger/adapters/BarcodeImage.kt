package io.github.wisdomkm.loafledger.adapters

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

object BarcodeImage {
    fun read(path: String): String {
        val fast = PhotoBitmap.decode(path, FAST_EDGE, Bitmap.Config.RGB_565)
        if (fast != null) {
            val turned = turnOrNull(fast, path)
            if (turned != null) {
                try {
                    val text = decode(turned, harder = false)
                    if (text.isNotEmpty()) return text
                } finally {
                    if (!turned.isRecycled) turned.recycle()
                }
            }
        }
        val slow = PhotoBitmap.decode(path, SLOW_EDGE, Bitmap.Config.ARGB_8888) ?: return ""
        val turned = turnOrNull(slow, path) ?: return ""
        return try {
            decode(turned, harder = true)
        } finally {
            if (!turned.isRecycled) turned.recycle()
        }
    }

    private fun turnOrNull(source: Bitmap, path: String): Bitmap? {
        return try {
            PhotoBitmap.turn(source, path)
        } catch (_: RuntimeException) {
            if (!source.isRecycled) source.recycle()
            null
        }
    }

    private fun decode(bitmap: Bitmap, harder: Boolean): String {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        val reader = MultiFormatReader()
        val hints = HashMap<DecodeHintType, Any>()
        hints[DecodeHintType.POSSIBLE_FORMATS] = FORMATS
        if (harder) hints[DecodeHintType.TRY_HARDER] = true
        reader.setHints(hints)
        val hybrid = try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: NotFoundException) {
            ""
        }
        if (hybrid.isNotEmpty() || !harder) {
            reader.reset()
            return hybrid.orEmpty()
        }
        reader.reset()
        return try {
            reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(source))).text.orEmpty()
        } catch (_: NotFoundException) {
            ""
        } finally {
            reader.reset()
        }
    }

    private val FORMATS = listOf(
        BarcodeFormat.EAN_13,
        BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.ITF,
        BarcodeFormat.QR_CODE,
    )

    private const val FAST_EDGE = 960
    private const val SLOW_EDGE = 1600
}

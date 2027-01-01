package io.github.wisdomkm.loafledger.adapters

import android.graphics.Bitmap
import android.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

class PhotoFiles(private val root: File) {
    fun keep(cachePath: String): String {
        val source = File(cachePath)
        if (!source.isFile) throw IOException("missing photo")
        val decoded = PhotoBitmap.decode(cachePath, MAX_EDGE, Bitmap.Config.ARGB_8888) ?: throw IOException("unreadable photo")
        val upright = try {
            PhotoBitmap.turn(decoded, cachePath)
        } catch (error: RuntimeException) {
            if (!decoded.isRecycled) decoded.recycle()
            throw IOException("unreadable photo")
        }
        try {
            val dir = File(root, "photos").apply { mkdirs() }
            val dest = File(dir, "${UUID.randomUUID()}.jpg")
            dest.outputStream().use { out ->
                if (!upright.compress(Bitmap.CompressFormat.JPEG, KEEP_QUALITY, out)) {
                    throw IOException("compress failed")
                }
            }
            writeThumb(upright, dest.name)
            if (source.absolutePath != dest.absolutePath) source.delete()
            return dest.absolutePath
        } finally {
            if (!upright.isRecycled) upright.recycle()
        }
    }

    fun jpegBytes(path: String): ByteArray {
        val file = File(path)
        val bounds = BitmapFactoryBounds(path)
        if (bounds.width <= 0 || bounds.height <= 0) throw IOException("unreadable photo")
        val longEdge = maxOf(bounds.width, bounds.height)
        if (alreadyUpright(path) && longEdge <= SEND_EDGE && file.length() in 1..SEND_BYTES) return file.readBytes()
        val decoded = PhotoBitmap.decode(path, SEND_EDGE, Bitmap.Config.ARGB_8888) ?: throw IOException("unreadable photo")
        val upright = PhotoBitmap.turn(decoded, path)
        return try {
            ByteArrayOutputStream().use { out ->
                if (!upright.compress(Bitmap.CompressFormat.JPEG, SEND_QUALITY, out)) throw IOException("compress failed")
                out.toByteArray()
            }
        } finally {
            if (!upright.isRecycled) upright.recycle()
        }
    }

    /** Stale camera and restore temps only. photos/ and thumbs/ are never removed here. */
    fun sweep(cacheDir: File) {
        val now = System.currentTimeMillis()
        cacheDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (now - file.lastModified() <= STALE_MS) return@forEach
            val name = file.name
            val temp = name == "ledger-export.zip" || name == "ledger-export.loaf" ||
                (name.startsWith("ledger-preview") && name.endsWith(".db")) ||
                (name.startsWith("ledger-snap") && name.endsWith(".db")) ||
                (name.startsWith("restore-") && name.endsWith(".bin")) ||
                (name.endsWith(".jpg") && (name.startsWith("capture-") || name.startsWith("pick-")))
            if (temp) file.delete()
        }
    }

    private fun writeThumb(upright: Bitmap, fileName: String) {
        runCatching {
            val thumb = scaled(upright, THUMB_EDGE)
            try {
                val dir = File(root, "thumbs").apply { mkdirs() }
                File(dir, fileName).outputStream().use { out ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, THUMB_QUALITY, out)
                }
            } finally {
                if (thumb !== upright && !thumb.isRecycled) thumb.recycle()
            }
        }
    }

    private fun scaled(source: Bitmap, edge: Int): Bitmap {
        val long = maxOf(source.width, source.height)
        if (long <= edge) return source
        val scale = edge.toFloat() / long.toFloat()
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    private fun alreadyUpright(path: String): Boolean {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)
        }.getOrDefault(ExifInterface.ORIENTATION_UNDEFINED)
        return orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED
    }

    private fun BitmapFactoryBounds(path: String): PairBox {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, bounds)
        return PairBox(bounds.outWidth, bounds.outHeight)
    }

    private data class PairBox(val width: Int, val height: Int)

    private companion object {
        const val MAX_EDGE = 1600
        const val KEEP_QUALITY = 82
        const val SEND_EDGE = 1280
        const val SEND_QUALITY = 78
        const val SEND_BYTES = 400_000L
        const val THUMB_EDGE = 256
        const val THUMB_QUALITY = 75
        const val STALE_MS = 30 * 60_000L
    }
}

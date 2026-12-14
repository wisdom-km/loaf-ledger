package io.github.wisdomkm.loafledger.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

class PhotoFiles(private val root: File) {
    fun keep(cachePath: String): String {
        val source = File(cachePath)
        if (!source.isFile) throw IOException("missing photo")
        val dir = File(root, "photos").apply { mkdirs() }
        val dest = File(dir, "${UUID.randomUUID()}.jpg")
        source.copyTo(dest, overwrite = false)
        return dest.absolutePath
    }

    fun jpegBytes(path: String): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("unreadable photo")
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: throw IOException("unreadable photo")
        return try {
            ByteArrayOutputStream().use { out ->
                val wrote = bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
                if (!wrote) throw IOException("compress failed")
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }
}

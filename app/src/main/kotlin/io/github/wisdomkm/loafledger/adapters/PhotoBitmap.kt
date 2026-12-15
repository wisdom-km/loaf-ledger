package io.github.wisdomkm.loafledger.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File

/** This phone's photo directory. Set once at startup. Disk checks stay off the main thread. */
internal object PhotoPlaces {
    @Volatile var photosDir: File? = null

    fun resolve(path: String): File? {
        if (path.isBlank()) return null
        val direct = File(path)
        if (direct.isFile) return direct
        val name = path.substringAfterLast('/').substringAfterLast('\\')
        if (name.isBlank()) return null
        val dir = photosDir ?: return null
        val fallback = File(dir, name)
        return if (fallback.isFile) fallback else null
    }

    fun thumbOf(photo: File): File? {
        val root = photo.parentFile?.parentFile ?: return null
        return File(root, "thumbs/${photo.name}")
    }
}

internal object PhotoBitmap {
    fun decode(path: String, maxEdge: Int, config: Bitmap.Config): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxEdge || bounds.outHeight / sample > maxEdge) sample *= 2
        return BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = config
            },
        )
    }

    fun turn(bitmap: Bitmap, path: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (turned != bitmap) bitmap.recycle()
        return turned
    }
}

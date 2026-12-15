package io.github.wisdomkm.loafledger.core.kernel

import java.io.File

/** Point a stored photo path at this phone's photos directory. */
object PhotoPathRebase {
    fun rebase(storedPath: String, currentPhotosDir: String): String {
        if (storedPath.isBlank()) return storedPath
        val fileName = storedPath.substringAfterLast('/').substringAfterLast('\\')
        if (fileName.isBlank()) return storedPath
        val slash = storedPath.replace('\\', '/')
        val target = currentPhotosDir.trimEnd('/', '\\') + "/" + fileName
        if (slash.contains("/photos/") || File(currentPhotosDir, fileName).isFile) return target
        return storedPath
    }
}

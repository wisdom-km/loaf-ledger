package io.github.wisdomkm.loafledger.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArchitectureTest {
    @Test
    fun coreDoesNotImportAndroidHttpOrTheApp() {
        val root = sourceRoot()
        val core = File(root, "core/src/main/kotlin")
        val hits = scan(core) { line ->
            line.contains("import android.") ||
                line.contains("okhttp") ||
                line.contains("io.github.wisdomkm.loafledger.ui") ||
                line.contains("io.github.wisdomkm.loafledger.adapters")
        }
        assertTrue(hits.joinToString("\n"), hits.isEmpty())
    }

    @Test
    fun uiDoesNotOpenTheDatabaseOrTheNetwork() {
        val ui = File(sourceRoot(), "app/src/main/kotlin")
        val hits = scan(ui) { line ->
            val inUi = true
            inUi && (
                line.contains("android.database") ||
                    line.contains("okhttp3") ||
                    line.contains("org.json")
                ) && fileIsUi
        }
        assertTrue(hits.joinToString("\n"), hits.isEmpty())
    }

    private var fileIsUi: Boolean = false

    private fun scan(root: File, bad: (String) -> Boolean): List<String> {
        if (!root.isDirectory) return listOf("missing ${root.path}")
        return root.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            val path = file.path.replace('\\', '/')
            if (path.contains("/utils/") || path.contains("/helpers/")) {
                return@flatMap listOf(path)
            }
            fileIsUi = path.contains("/ui/")
            file.readLines().mapIndexedNotNull { index, line ->
                if (bad(line)) "$path:${index + 1}" else null
            }
        }.toList()
    }

    private fun sourceRoot(): File {
        val here = File(".").canonicalFile
        if (File(here, "core/src/main/kotlin").isDirectory) return here
        val parent = here.parentFile
        if (parent != null && File(parent, "core/src/main/kotlin").isDirectory) return parent
        return here
    }
}

package io.github.wisdomkm.loafledger.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArchitectureTest {
    @Test
    fun coreDoesNotImportAndroidHttpOrTheApp() {
        val root = sourceRoot()
        val core = File(root, "core/src/main/kotlin")
        val hits = scan(core) { _, line ->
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
        val hits = scan(ui) { path, line ->
            path.contains("/ui/") && (
                line.contains("android.database") ||
                    line.contains("okhttp3") ||
                    line.contains("org.json")
                )
        }
        assertTrue(hits.joinToString("\n"), hits.isEmpty())
    }

    @Test
    fun kotlinFilesStayUnder400Lines() {
        val root = sourceRoot()
        val long = ArrayList<String>()
        root.walkTopDown().onEnter { dir ->
            dir.name != "build" && dir.name != ".gradle" && dir.name != ".git"
        }.filter { it.extension == "kt" }.forEach { file ->
            val count = file.readLines().size
            if (count > 400) long += "${file.path.replace('\\', '/')} ($count)"
        }
        assertTrue(long.joinToString("\n"), long.isEmpty())
    }

    private fun scan(root: File, bad: (path: String, line: String) -> Boolean): List<String> {
        if (!root.isDirectory) return listOf("missing ${root.path}")
        return root.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
            val path = file.path.replace('\\', '/')
            if (path.contains("/utils/") || path.contains("/helpers/")) {
                return@flatMap listOf(path)
            }
            file.readLines().mapIndexedNotNull { index, line ->
                if (bad(path, line)) "$path:${index + 1}" else null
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

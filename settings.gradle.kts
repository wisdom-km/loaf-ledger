pluginManagement {
    repositories {
        val prefetch = File(System.getProperty("user.home"), ".gradle/prefetch-m2")
        if (prefetch.isDirectory) {
            maven { url = uri(prefetch) }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val prefetch = File(System.getProperty("user.home"), ".gradle/prefetch-m2")
        if (prefetch.isDirectory) {
            maven { url = uri(prefetch) }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "loaf-ledger"
include(":core")
include(":app")

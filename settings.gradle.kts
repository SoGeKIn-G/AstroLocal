pluginManagement {
    repositories {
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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "AstroLocal"

// --- Layer 1: deterministic calculation (pure JVM, no Android deps) ---
include(":core:model")
include(":core:ephemeris")
include(":core:vedic")
include(":core:western")

// --- Layer 2 + platform (Android) ---
include(":core:data")
include(":core:llm")
include(":app")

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
        // JitPack — hosts jeziellago/compose-markdown (release-notes renderer).
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "Pixel Installer"
include(":app")
include(":core")
include(":updater")

pluginManagement {
    repositories {
        google()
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

rootProject.name = "KriKasPlayer"
include(":app")
include(":mpv-android-lib")
project(":mpv-android-lib").projectDir = file("third_party/mpv-android-lib/app")
includeBuild("core/stremio-core-kotlin")

pluginManagement {
    includeBuild("gradle/mt-sdks")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("codez.mt-sdks")
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// SDK nội bộ lấy từ git theo tag, xem README mục "SDK nội bộ".
mtSdks {
    if (providers.gradleProperty("mtMonetization").orNull != "off") {
        val tag = "1.1.5"
        val core = "coreBuild" to file(".sdks/AdKit-Admob-$tag/vendor/AdKit-Core")
        sdk("git@github.com:Matech-Android2/FlowKit.git", "1.0.7")
        sdk("git@github.com:Matech-Android2/AdKit-Admob.git", tag, core)
        sdk("git@github.com:Matech-Android2/AdKit-AppLovin.git", tag, core)
    }
}

rootProject.name = "GameEmuAndroid"
include(":app", ":benchmark", ":core:model", ":emulator")

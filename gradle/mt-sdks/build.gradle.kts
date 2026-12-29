plugins { `kotlin-dsl` }

repositories { gradlePluginPortal() }

gradlePlugin {
    plugins.register("mtSdks") {
        id = "codez.mt-sdks"
        implementationClass = "MtSdksPlugin"
    }
}

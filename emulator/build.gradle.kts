plugins {
    alias(libs.plugins.android.library)
}

dependencies {
    api(project(":core:model"))
}

android {
    namespace = "com.vutheanh.gameemuandroid.emulator"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    ndkVersion = "27.2.12479018"
    defaultConfig {
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        consumerProguardFiles("consumer-rules.pro")
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Package only the cartridge databases, never ROMs or platform-specific resources.
abstract class CoreDatabases : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val databases: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copyDatabases() {
        val directory = output.get().asFile
        directory.mkdirs()
        databases.forEach { it.copyTo(directory.resolve(it.name), overwrite = true) }
    }
}

androidComponents.onVariants { variant ->
    val copy = tasks.register<CoreDatabases>("${variant.name}CoreDatabases") {
        databases.from(
            "../cores/NESMTCore/nestopia/NstDatabase.xml",
            "../cores/N64MTCore/Mupen64Plus/mupen64plus-core/data/mupen64plus.ini"
        )
    }
    variant.sources.assets?.addGeneratedSourceDirectory(copy, CoreDatabases::output)
}

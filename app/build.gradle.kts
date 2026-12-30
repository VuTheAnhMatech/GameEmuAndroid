plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
}

// Debug dùng Firebase Dev, release dùng Firebase Prod. Đã có một file thì phải có đủ cả hai.
val googleServicesFiles = listOf("debug", "release").map { file("src/$it/google-services.json") }.filter { it.isFile }
check(!file("google-services.json").exists()) {
    "Chuyển app/google-services.json vào app/src/debug (Firebase Dev) và app/src/release (Firebase Prod)."
}

if (googleServicesFiles.isNotEmpty()) {
    check(googleServicesFiles.size == 2) {
        "Cần đủ app/src/debug/google-services.json và app/src/release/google-services.json."
    }
    val projectIds = googleServicesFiles.map {
        ((groovy.json.JsonSlurper().parse(it) as Map<*, *>)["project_info"] as Map<*, *>)["project_id"]
    }
    check(projectIds.distinct().size == projectIds.size) {
        "Debug và release đang dùng cùng Firebase project."
    }
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
}

// Debug uses Google test ads and an in-memory store. Release requires an explicit Play profile.
val monetization = providers.gradleProperty("mtMonetization").orElse("sandbox").get()
require(monetization in setOf("sandbox", "play", "off"))
val sdkBuildTypes = when (monetization) {
    "play" -> setOf("debug", "release")
    "sandbox" -> setOf("debug")
    else -> emptySet()
}

android {
    ndkVersion = "27.2.12479018"
    namespace = "com.vutheanh.gameemuandroid"
    compileSdk { version = release(37) { minorApiLevel = 1 } } // FlowKit, AdKit dùng Compose 1.13, cần 37.1

    defaultConfig {
        applicationId = "com.vutheanh.gameemuandroid"
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        targetSdk = 37
        val apiUrl = providers.gradleProperty("apiBaseUrl").orElse("https://api.invalid/").get()
        buildConfigField("String", "API_BASE_URL", groovy.json.JsonOutput.toJson(apiUrl))
        versionCode = 1
        versionName = "1.0"
    }

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            applicationIdSuffix = ".dev"
        }
        create("staging") {
            dimension = "environment"
            applicationIdSuffix = ".staging"
        }
        create("prod") { dimension = "environment" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    for (variant in listOf("debug", "release")) {
        val sources = sourceSets.getByName(variant)
        if (variant !in sdkBuildTypes) {
            sources.kotlin.directories.add("src/offline/java")
            continue
        }
        val debug = variant == "debug"
        val profile = if (debug) "sandbox" else "play"
        val assets = if (debug) file("src/sandbox/assets") else file("monetization")
        val adapter = assets.resolve("adkit_adapter_info.json")
        check(adapter.isFile) { "Missing adkit_adapter_info.json for $profile" }
        val config = groovy.json.JsonSlurper().parse(adapter) as Map<*, *>
        val admob = config["admob"] as Map<*, *>
        val appId = admob["app_id"] as String
        if (!debug) {
            check(!adapter.readText().contains("ca-app-pub-3940256099942544") && "test_device_ids" !in admob)
            check(appId.matches(Regex("ca-app-pub-[0-9]{16}~[0-9]{10}"))) { "Invalid AdMob application ID" }
            val required = setOf("billing.json", "adkit_adapter_info.json", "screens/config_iap_01.json", "screens/config_iap_02.json")
            check(assets.walkTopDown().filter { it.isFile }.map { it.relativeTo(assets).invariantSeparatorsPath }.toSet() == required) {
                "Only the four documented monetization assets may be packaged"
            }
            fun readObject(path: String) = groovy.json.JsonSlurper().parse(assets.resolve(path)) as Map<*, *>
            val billing = readObject("billing.json")
            check(!(billing["playPublicKey"] as? String).isNullOrBlank()) { "Missing Play verification key" }
            val products = billing["products"] as Map<*, *>
            check(products.isNotEmpty() && products.all { (id, type) ->
                id is String && id.isNotBlank() && !id.startsWith("demo.") &&
                    (type == "AUTO_RENEWABLE" || type == "NON_CONSUMABLE")
            }) { "Invalid Play catalog" }
            for (number in listOf("01", "02")) {
                val screen = readObject("screens/config_iap_$number.json")
                check(screen["iap_id"] == "IAP$number")
                val prices = (screen["data"] as Map<*, *>)["bundle_price"] as Map<*, *>
                val ids = prices["id"] as List<*>
                check(ids.isNotEmpty() && ids.all { it in products }) { "Unknown product in IAP$number" }
            }
        }
        buildTypes.getByName(variant).manifestPlaceholders["admobAppId"] = appId
        sources.manifest.srcFile("src/monetization/AndroidManifest.xml")
        sources.res.directories.add("src/monetization/res")
        sources.kotlin.directories.addAll(listOf("src/monetization/java", "src/$profile/java"))
        sources.assets.directories.addAll(listOf("src/monetization/assets", assets.path))
        if (debug) sourceSets.getByName("testDebug").kotlin.directories.add("src/testMonetization/java")
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    // Liệt kê ngôn ngữ của app (values-*) cho mục ngôn ngữ riêng của app trong cài đặt hệ thống, Android 13+.
    androidResources {
        generateLocaleConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

val performanceTypes = setOf("benchmarkRelease", "nonMinifiedRelease")
val performanceGoogleTasks = performanceTypes.map { "processDev${it.replaceFirstChar(Char::uppercase)}GoogleServices" }
tasks.matching { it.name in performanceGoogleTasks }.configureEach { enabled = false }

androidComponents {
    finalizeDsl { extension ->
        extension.buildTypes.filter { it.name in performanceTypes }.forEach { type ->
            type.applicationIdSuffix = ".perf"
            val sources = extension.sourceSets.getByName(type.name)
            sources.kotlin.directories.add("src/performance/java")
            sources.manifest.srcFile("src/performance/AndroidManifest.xml")
        }
    }
    beforeVariants { variant ->
        if (variant.buildType in performanceTypes && variant.flavorName != "dev") variant.enable = false
    }
}

baselineProfile {
    mergeIntoMain = true
    automaticGenerationDuringBuild = false
    warnings { disabledVariants = false }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    baselineProfile(project(":benchmark"))
    implementation(libs.androidx.profileinstaller)
    for (variant in sdkBuildTypes) {
        add("${variant}Implementation", "com.codez:flowkit")
        add("${variant}Implementation", "com.codez.adkit:adkit-admob")
        add("${variant}Implementation", "com.codez.adkit:adkit-applovin")
    }
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.moshi)
    implementation(libs.okhttp)
    implementation(libs.moshi)
    ksp(libs.moshi.kotlin.codegen)
    implementation(project(":core:model"))
    implementation(project(":emulator"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.core)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)
    implementation(libs.firebase.crashlytics)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.room.runtime)
    add("kspTest", libs.androidx.room.compiler)
    testImplementation(libs.mockwebserver)
    testImplementation(platform(libs.koin.bom))
    testImplementation(libs.koin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

// TECH-10: the store build is signed from these, never from source. Without all four the release variant falls back to
// the debug key, so the emulator can still install it; the store artifact must be rebuilt with the real key.
val releaseKey = listOf("GAIA_KEYSTORE_PATH", "GAIA_KEYSTORE_PASSWORD", "GAIA_KEY_ALIAS", "GAIA_KEY_PASSWORD")
    .associateWith { providers.environmentVariable(it).orNull?.takeIf(String::isNotBlank) }
val missingKeyVars = releaseKey.filterValues { it == null }.keys

android {
    namespace = "com.uaybalam.gaia"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.uaybalam.gaia"
        minSdk = 35
        targetSdk = 35
        versionCode = 2
        versionName = "1.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters.add("arm64-v8a") }
    }

    signingConfigs {
        if (missingKeyVars.isEmpty()) {
            create("release") {
                storeFile = file(releaseKey.getValue("GAIA_KEYSTORE_PATH")!!)
                storePassword = releaseKey.getValue("GAIA_KEYSTORE_PASSWORD")
                keyAlias = releaseKey.getValue("GAIA_KEY_ALIAS")
                keyPassword = releaseKey.getValue("GAIA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 stays off: neither the template nor the 6.1 knowledge base documents keep rules for the PICO Spatial
            // SDK (Phase 8), and the APK is well inside PERF-11's 60 MB without it.
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        // The languages the app has words in, so the libraries' other ones don't win over them in a multi-language system list.
        localeFilters += listOf("en", "es", "b+es+419", "zh")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)
    // Debug only (Phase 8): the template's implementation scope put Compose's exported PreviewActivity in the release.
    debugImplementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.tooling.preview)
}

if (missingKeyVars.isNotEmpty() && gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }) {
    logger.warn(
        "Warning: Gaia's release build is signed with the debug key; not set: ${missingKeyVars.joinToString()} " +
            "(TECH-10). Rebuild with the real key before uploading to the PICO Developer Platform."
    )
}

configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}

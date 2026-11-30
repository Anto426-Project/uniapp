plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "com.anto426.uniapp.android"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.anto426.uniapp"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Keep the existing workflow counter; the offset exceeds all previously published codes.
        val base = providers.gradleProperty("uniapp.versionCodeBase").get().toLong()
        val run = providers.environmentVariable("GITHUB_RUN_NUMBER").orElse("0").get().toLong()
        val code = providers.environmentVariable("VERSION_CODE").orNull?.toLong() ?: (base + run)
        require(run >= 0 && code in 1..2_100_000_000L) { "Invalid Android build versionCode" }
        versionCode = code.toInt()
        versionName = "2.2.2"
        manifestPlaceholders["appLabel"] = "UniApp"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            manifestPlaceholders["appLabel"] = "UniApp"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            manifestPlaceholders["appLabel"] = "UniApp Dev"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            matchingFallbacks += listOf("release")
        }
    }

    val signingValues = listOf("RELEASE_STORE_FILE", "RELEASE_STORE_PASSWORD", "RELEASE_KEY_ALIAS", "RELEASE_KEY_PASSWORD")
        .associateWith { key -> providers.gradleProperty(key).orElse(providers.environmentVariable(key)).orNull }
    if (signingValues.values.any { !it.isNullOrBlank() }) {
        require(signingValues.values.all { !it.isNullOrBlank() }) { "Incomplete release signing configuration." }
        val releaseSigning = signingConfigs.create("release") {
            storeFile = rootProject.file(signingValues.getValue("RELEASE_STORE_FILE")!!)
            storePassword = signingValues.getValue("RELEASE_STORE_PASSWORD")
            keyAlias = signingValues.getValue("RELEASE_KEY_ALIAS")
            keyPassword = signingValues.getValue("RELEASE_KEY_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = releaseSigning
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    // UniApp ships direct APKs: compress native libs and DEX to halve the download size.
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        dex {
            useLegacyPackaging = true
        }
        resources {
            excludes += listOf(
                "DebugProbesKt.bin",
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/*.version",
            )
        }
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.liquid.monet.sdk)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.graphics)
    implementation(libs.androidx.compose.foundation)
    // Use the SDK's Material3 publication so Android controls share the same ABI.
    implementation(libs.compose.material3)
    implementation(libs.androidx.compose.preview)
}

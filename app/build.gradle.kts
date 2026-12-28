plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rafi.teledrivenext"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    buildToolsVersion = "36.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.rafi.teledrivenext"
        minSdk = 26
        targetSdk = 37
        versionCode = 50
        versionName = "1.2.7"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("teledrive") {
            storeFile = file(System.getenv("TGDRIVE_KEYSTORE") ?: "release.keystore")
            storePassword = System.getenv("TGDRIVE_KEY_PASSWORD") ?: ""
            keyAlias = "teledrive"
            keyPassword = System.getenv("TGDRIVE_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        debug {
            // Public clones have no owner keystore. Use it only when present,
            // so a debug build can still install over a release build.
            val ownerKeystore = System.getenv("TGDRIVE_KEYSTORE")
            if (!ownerKeystore.isNullOrBlank() || file("release.keystore").exists()) {
                signingConfig = signingConfigs.getByName("teledrive")
            }
        }
        release {
            signingConfig = signingConfigs.getByName("teledrive")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:telegram"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}

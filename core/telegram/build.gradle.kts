plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.rafi.teledrivenext.core.telegram"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    buildToolsVersion = "36.0.0"
    ndkVersion = "28.2.13676358"

    defaultConfig {
        minSdk = 26

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.directories.add("src/main/jniLibs")
        }
    }
}

val tdlibAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

tasks.register("checkTdlibNativeLibs") {
    group = "verification"
    description = "Warn when TDLib libtdjni.so files are missing from jniLibs."
    doLast {
        val missing = tdlibAbis.filter { abi ->
            !file("src/main/jniLibs/$abi/libtdjni.so").isFile
        }
        if (missing.isNotEmpty()) {
            logger.warn(
                "TDLib native libraries missing for ${missing.joinToString()}. " +
                    "Run scripts/build-tdlib-android.sh or download the CI artifact. " +
                    "See core/telegram/TDLIB_PROVENANCE.md.",
            )
        }
    }
}

tasks.named("preBuild").configure { dependsOn("checkTdlibNativeLibs") }

dependencies {
    api(project(":core:model"))
    api(libs.androidx.annotation)
    api(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}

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
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    implementation(libs.kotlinx.coroutines.android)
    // Official TDLib 1.8.72 JNI + Java bindings, prebuilt for Android ABIs.
    api("io.github.tdlib-android:core:0.1.6")
    testImplementation(libs.junit)
}

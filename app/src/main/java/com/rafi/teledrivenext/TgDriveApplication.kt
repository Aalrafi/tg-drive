package com.rafi.teledrivenext

import android.app.Application
import com.rafi.teledrivenext.security.CrashCapture

/** Earliest crash capture (0.9.8): installed before any Activity/Service. */
class TgDriveApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching { CrashCapture.install(this, BuildConfig.VERSION_NAME) }
    }
}

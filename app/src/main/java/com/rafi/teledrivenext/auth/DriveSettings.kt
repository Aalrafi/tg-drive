package com.rafi.teledrivenext.auth

import com.rafi.teledrivenext.drive.AppearanceSettings
import com.rafi.teledrivenext.drive.DriveSort
import com.rafi.teledrivenext.drive.decodeAppearance
import com.rafi.teledrivenext.drive.encodeAppearance

import android.content.Context

enum class DriveTextSize(val scale: Float) {
    Small(0.9f),
    Medium(1.0f),
    Large(1.15f),
}

enum class DriveLanguage { English, Bangla }

/** Small persisted UI settings, inspired by common TeleDrive customization ideas. */
class DriveSettings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("teledrive_ui", Context.MODE_PRIVATE)

    fun loadTextSize(): DriveTextSize =
        runCatching { DriveTextSize.valueOf(prefs.getString("text_size", null) ?: "") }
            .getOrDefault(DriveTextSize.Medium)

    fun saveTextSize(size: DriveTextSize) {
        prefs.edit().putString("text_size", size.name).apply()
    }

    fun loadLanguage(): DriveLanguage =
        runCatching { DriveLanguage.valueOf(prefs.getString("language", null) ?: "") }
            .getOrDefault(DriveLanguage.English)

    fun saveLanguage(language: DriveLanguage) {
        prefs.edit().putString("language", language.name).apply()
    }

    fun loadSort(): DriveSort =
        runCatching { DriveSort.valueOf(prefs.getString("sort", null) ?: "") }
            .getOrDefault(DriveSort.DateNewest)

    fun saveSort(sort: DriveSort) {
        prefs.edit().putString("sort", sort.name).apply()
    }

    fun loadGridView(): Boolean = prefs.getBoolean("grid_view", false)

    fun saveGridView(grid: Boolean) {
        prefs.edit().putBoolean("grid_view", grid).apply()
    }

    fun loadAppearance(): AppearanceSettings =
        decodeAppearance(prefs.getString("appearance", null))

    fun saveAppearance(settings: AppearanceSettings) {
        prefs.edit().putString("appearance", encodeAppearance(settings)).apply()
    }
}

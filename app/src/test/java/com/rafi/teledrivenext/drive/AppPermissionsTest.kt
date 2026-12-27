package com.rafi.teledrivenext.drive

import com.rafi.teledrivenext.security.formatCrashReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPermissionsTest {

    @Test
    fun modernAndroidGetsGranularMediaAndNotifications() {
        val permissions = appPermissionsForSdk(35).map { it.permission }
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.ACCESS_MEDIA_LOCATION",
                "android.permission.READ_MEDIA_AUDIO",
                "android.permission.POST_NOTIFICATIONS",
            ),
            permissions,
        )
    }

    @Test
    fun oldAndroidGetsLegacyStorageAndNoNotificationPermission() {
        val permissions = appPermissionsForSdk(32).map { it.permission }
        assertEquals(listOf("android.permission.READ_EXTERNAL_STORAGE"), permissions)
    }

    @Test
    fun neverRequestsAllFilesAccess() {
        for (sdk in listOf(26, 30, 32, 33, 35, 37)) {
            assertFalse(
                appPermissionsForSdk(sdk).any {
                    it.permission.contains("MANAGE_EXTERNAL_STORAGE")
                },
            )
        }
    }

    @Test
    fun missingPermissionsFiltersGranted() {
        val infos = appPermissionsForSdk(35)
        val missing = missingPermissions(infos) {
            it == "android.permission.READ_MEDIA_IMAGES"
        }
        assertEquals(4, missing.size)
        assertFalse(missing.contains("android.permission.READ_MEDIA_IMAGES"))
    }

    @Test
    fun crashReportContainsVersionAndStackTrace() {
        val report = formatCrashReport(
            appVersion = "0.6.2",
            sdkInt = 35,
            device = "Test Phone",
            threadName = "main",
            timeMillis = 0L,
            error = IllegalStateException("boom"),
        )
        assertTrue(report.contains("App version: 0.6.2"))
        assertTrue(report.contains("IllegalStateException"))
        assertTrue(report.contains("boom"))
        assertTrue(report.contains("crashReportContainsVersionAndStackTrace"))
    }
}

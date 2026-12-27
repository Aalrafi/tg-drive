package com.rafi.teledrivenext.drive

import android.content.Context
import android.location.Geocoder
import android.media.ExifInterface
import java.io.File
import java.util.Locale

/**
 * EXIF taken-date + GPS for gallery backup/upload (0.10.0).
 * Uses built-in android.media.ExifInterface (no new dependency).
 * Android redacts GPS from media unless ACCESS_MEDIA_LOCATION is granted;
 * without it lat/long is simply absent — backup still works (deny-safe).
 * Metadata is stored only in the caption inside Rafi's private channel.
 */
data class PhotoMeta(
    val takenMillis: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val place: String? = null,
)

/** Best-effort EXIF read from a staged local copy; never throws. */
fun readPhotoMeta(file: File): PhotoMeta = runCatching {
    val exif = ExifInterface(file.absolutePath)
    val latLon = FloatArray(2)
    val hasGps = exif.getLatLong(latLon)
    val taken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
        ?.let { parseExifDateTime(it) }
    PhotoMeta(
        takenMillis = taken,
        latitude = if (hasGps) latLon[0].toDouble() else null,
        longitude = if (hasGps) latLon[1].toDouble() else null,
    )
}.getOrDefault(PhotoMeta())

/** "2024:12:12 10:30:00" (EXIF) -> epoch millis, local zone. */
fun parseExifDateTime(text: String): Long? = runCatching {
    java.time.LocalDateTime.parse(
        text.trim(),
        java.time.format.DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss"),
    ).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
}.getOrNull()

/**
 * Reverse-geocode to a place name ("Chattogram, Bangladesh"), cached by
 * ~1 km grid in [cache]. Best-effort: offline/no backend returns null and
 * the caption keeps raw coordinates only.
 */
fun placeNameFor(
    context: Context,
    latitude: Double,
    longitude: Double,
    cache: MutableMap<String, String?>,
): String? {
    val key = "%.2f,%.2f".format(Locale.US, latitude, longitude)
    if (cache.containsKey(key)) return cache[key]
    val place = runCatching {
        @Suppress("DEPRECATION")
        val addresses = Geocoder(context, Locale.ENGLISH)
            .getFromLocation(latitude, longitude, 1)
        val a = addresses?.firstOrNull() ?: return@runCatching null
        val city = a.locality ?: a.subAdminArea ?: a.adminArea
        val country = a.countryName
        listOfNotNull(city, country).distinct()
            .joinToString(", ").takeIf { it.isNotBlank() }
    }.getOrNull()
    cache[key] = place
    return place
}

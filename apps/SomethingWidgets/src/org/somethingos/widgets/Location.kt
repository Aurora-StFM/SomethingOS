/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager

/** Where the sun and weather widgets are for. */
data class Place(
    val latitude: Double,
    val longitude: Double,
    val name: String,
    /** The place's time zone (IANA id), from the place search; empty when not known. */
    val timeZone: String = "",
)

/**
 * The location for the sun and weather widgets: the device's own location when it has one
 * (and the user allowed it), otherwise a place the user searched for in the widget settings
 * ([WidgetSettingsActivity]). Without Google services a Wi-Fi tablet often has no location (no
 * network location, and GPS rarely gets a fix indoors), hence the search.
 */
object LocationStore {
    private const val PREFS = "location"
    private const val KEY_USE_DEVICE = "use_device"
    private const val KEY_LAT = "lat"
    private const val KEY_LON = "lon"
    private const val KEY_NAME = "name"
    private const val KEY_DEVICE_LAT = "device_lat"
    private const val KEY_DEVICE_LON = "device_lon"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Whether to use the device's location (true unless the user picked a place). */
    fun usesDevice(context: Context) = prefs(context).getBoolean(KEY_USE_DEVICE, true)

    fun hasLocationPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** The place to use, or null if none is known yet. */
    fun current(context: Context): Place? {
        val prefs = prefs(context)
        if (usesDevice(context)) {
            deviceLocation(context)?.let { return it }
            // The last device location we saw, if the device has none right now
            if (prefs.contains(KEY_DEVICE_LAT)) {
                return Place(
                    prefs.getFloat(KEY_DEVICE_LAT, 0f).toDouble(),
                    prefs.getFloat(KEY_DEVICE_LON, 0f).toDouble(),
                    "",
                )
            }
        }
        if (!prefs.contains(KEY_LAT)) return null
        return Place(
            prefs.getFloat(KEY_LAT, 0f).toDouble(),
            prefs.getFloat(KEY_LON, 0f).toDouble(),
            prefs.getString(KEY_NAME, "").orEmpty(),
        )
    }

    /** The newest location any provider has, if allowed. */
    private fun deviceLocation(context: Context): Place? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val newest =
            try {
                manager
                    .getProviders(true)
                    .mapNotNull { provider -> manager.getLastKnownLocation(provider) }
                    .maxByOrNull { it.time }
            } catch (e: SecurityException) {
                null
            } ?: return null
        prefs(context)
            .edit()
            .putFloat(KEY_DEVICE_LAT, newest.latitude.toFloat())
            .putFloat(KEY_DEVICE_LON, newest.longitude.toFloat())
            .apply()
        return Place(newest.latitude, newest.longitude, "")
    }

    fun useDevice(context: Context) {
        prefs(context).edit().putBoolean(KEY_USE_DEVICE, true).apply()
    }

    fun usePlace(context: Context, place: Place) {
        prefs(context)
            .edit()
            .putBoolean(KEY_USE_DEVICE, false)
            .putFloat(KEY_LAT, place.latitude.toFloat())
            .putFloat(KEY_LON, place.longitude.toFloat())
            .putString(KEY_NAME, place.name)
            .apply()
    }

    /** The searched place's name, if one is used. */
    fun placeName(context: Context): String? =
        if (usesDevice(context)) null else prefs(context).getString(KEY_NAME, null)
}

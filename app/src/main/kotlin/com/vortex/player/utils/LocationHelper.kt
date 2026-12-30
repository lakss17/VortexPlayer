package com.vortex.player.utils

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class DetectedLocation(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun detectCityLocation(context: Context): DetectedLocation? = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext null

        val location = findBestLastKnownLocation(manager)
            ?: requestSingleNetworkLocation(context, manager)
            ?: return@withContext null

        val cityLabel = reverseGeocodeCity(context, location.latitude, location.longitude)
            ?: String.format(Locale.US, "%.3f, %.3f", location.latitude, location.longitude)

        DetectedLocation(
            label = cityLabel,
            latitude = location.latitude,
            longitude = location.longitude
        )
    }

    @SuppressLint("MissingPermission")
    private fun findBestLastKnownLocation(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val candidate = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || candidate.time > best.time) {
                best = candidate
            }
        }
        return best
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleNetworkLocation(
        context: Context,
        manager: LocationManager
    ): Location? {
        val provider = when {
            runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            else -> return null
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            withTimeoutOrNull(6000L) {
                suspendCancellableCoroutine { cont ->
                    val cancellation = android.os.CancellationSignal()
                    cont.invokeOnCancellation { cancellation.cancel() }
                    runCatching {
                        manager.getCurrentLocation(provider, cancellation, context.mainExecutor) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            null
        }
    }

    private suspend fun reverseGeocodeCity(
        context: Context,
        lat: Double,
        lon: Double
    ): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(4500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lon, 1) { addresses ->
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
        }

        if (address == null) return null
        val parts = listOfNotNull(
            address.subAdminArea?.takeIf { it.isNotBlank() } ?: address.locality?.takeIf { it.isNotBlank() },
            address.adminArea?.takeIf { it.isNotBlank() }
        ).distinct()

        return parts.joinToString(", ").ifBlank { address.countryName }
    }
}

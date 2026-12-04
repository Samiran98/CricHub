package com.crichub.app.core.common

import android.Manifest
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume

data class DeviceLocationInfo(
    val latitude: Double,
    val longitude: Double,
    val regionName: String
)

object LocationHelper {
    fun isLocationEnabled(context: Context): Boolean {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                    locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        } catch (e: Exception) {
            false
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        return try {
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PermissionChecker.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PermissionChecker.PERMISSION_GRANTED
            fine || coarse
        } catch (e: Exception) {
            false
        }
    }

    suspend fun fetchCurrentLocation(context: Context): Result<DeviceLocationInfo> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) {
            return@withContext Result.failure(SecurityException("Location permission not granted"))
        }
        if (!isLocationEnabled(context)) {
            return@withContext Result.failure(IllegalStateException("GPS / Location services are disabled."))
        }

        try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return@withContext Result.failure(IllegalStateException("Location service unavailable"))

            val location: Location? = getLocationFromManager(context, locationManager)

            if (location == null) {
                return@withContext Result.failure(IllegalStateException("Unable to obtain location from GPS or Network."))
            }

            val lat = location.latitude
            val lon = location.longitude
            val regionName = resolveRegionFromCoordinates(context, lat, lon)

            Result.success(DeviceLocationInfo(lat, lon, regionName))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun getLocationFromManager(context: Context, locationManager: LocationManager): Location? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val locationApi30 = suspendCancellableCoroutine<Location?> { continuation ->
                val cancellationSignal = CancellationSignal()
                continuation.invokeOnCancellation { cancellationSignal.cancel() }
                try {
                    val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        LocationManager.GPS_PROVIDER
                    } else {
                        LocationManager.NETWORK_PROVIDER
                    }
                    locationManager.getCurrentLocation(
                        provider,
                        cancellationSignal,
                        Executors.newSingleThreadExecutor()
                    ) { loc ->
                        if (continuation.isActive) continuation.resume(loc)
                    }
                } catch (e: SecurityException) {
                    if (continuation.isActive) continuation.resume(null)
                } catch (e: Exception) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
            if (locationApi30 != null) return locationApi30
        }

        var bestLastLocation: Location? = null
        try {
            val gpsLoc = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            } else null
            val netLoc = if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } else null

            bestLastLocation = when {
                gpsLoc != null && netLoc != null -> if (gpsLoc.time > netLoc.time) gpsLoc else netLoc
                gpsLoc != null -> gpsLoc
                else -> netLoc
            }
        } catch (e: SecurityException) {
            // ignore
        }

        if (bestLastLocation != null) return bestLastLocation

        return suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                    try {
                        locationManager.removeUpdates(this)
                    } catch (e: SecurityException) {
                        // ignore
                    }
                    if (continuation.isActive) continuation.resume(loc)
                }
                @Deprecated("Deprecated in API 29")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }

            try {
                val provider = if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    LocationManager.GPS_PROVIDER
                } else {
                    LocationManager.NETWORK_PROVIDER
                }
                locationManager.requestSingleUpdate(provider, listener, null)
                continuation.invokeOnCancellation {
                    try {
                        locationManager.removeUpdates(listener)
                    } catch (e: SecurityException) {
                        // ignore
                    }
                }
            } catch (e: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            } catch (e: Exception) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun resolveRegionFromCoordinates(context: Context, lat: Double, lon: Double): String {
        return try {
            if (Geocoder.isPresent()) {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    val city = address.locality ?: address.subAdminArea ?: address.adminArea ?: ""
                    val state = address.adminArea ?: ""
                    if (city.isNotBlank()) {
                        if (state.isNotBlank() && city.lowercase() != state.lowercase()) {
                            val stateAbbr = getStateAbbreviation(state)
                            "$city, $stateAbbr"
                        } else {
                            city
                        }
                    } else {
                        "Lat: %.2f, Lng: %.2f".format(lat, lon)
                    }
                } else {
                    "Lat: %.2f, Lng: %.2f".format(lat, lon)
                }
            } else {
                "Lat: %.2f, Lng: %.2f".format(lat, lon)
            }
        } catch (e: IOException) {
            "Lat: %.2f, Lng: %.2f".format(lat, lon)
        } catch (e: Exception) {
            "Lat: %.2f, Lng: %.2f".format(lat, lon)
        }
    }

    private fun getStateAbbreviation(stateName: String): String {
        return when (stateName.lowercase().trim()) {
            "west bengal" -> "WB"
            "maharashtra" -> "MH"
            "delhi" -> "DL"
            "karnataka" -> "KA"
            "tamil nadu" -> "TN"
            "uttar pradesh" -> "UP"
            "bihar" -> "BR"
            "rajasthan" -> "RJ"
            "gujarat" -> "GJ"
            "punjab" -> "PB"
            "haryana" -> "HR"
            "telangana" -> "TS"
            "kerala" -> "KL"
            "madhya pradesh" -> "MP"
            "andhra pradesh" -> "AP"
            else -> stateName.take(3).uppercase()
        }
    }
}

object TournamentDistanceHelper {
    private val knownCityCoordinates: Map<String, Pair<Double, Double>> = mapOf(
        "tamluk" to (22.2995 to 87.9212),
        "purba medinipur" to (22.2995 to 87.9212),
        "haldia" to (22.0667 to 88.0698),
        "medinipur" to (22.4257 to 87.3199),
        "kharagpur" to (22.3460 to 87.2320),
        "kolkata" to (22.5726 to 88.3639),
        "howrah" to (22.5958 to 88.2636),
        "durgapur" to (23.5204 to 87.3119),
        "asansol" to (23.6889 to 86.9661),
        "siliguri" to (26.7271 to 88.3953),
        "pune" to (18.5204 to 73.8567),
        "mumbai" to (19.0760 to 72.8777),
        "bengaluru" to (12.9716 to 77.5946),
        "bangalore" to (12.9716 to 77.5946),
        "jaipur" to (26.9124 to 75.7873),
        "kochi" to (9.9312 to 76.2673),
        "delhi" to (28.7041 to 77.1025),
        "new delhi" to (28.6139 to 77.2090),
        "chennai" to (13.0827 to 80.2707),
        "hyderabad" to (17.3850 to 78.4867),
        "ahmedabad" to (23.0225 to 72.5714),
        "lucknow" to (26.8467 to 80.9462),
        "patna" to (25.5941 to 85.1376),
        "bhubaneswar" to (20.2961 to 85.8245),
        "cuttack" to (20.4625 to 85.8830),
        "ranchi" to (23.3441 to 85.3096),
        "guwahati" to (26.1445 to 91.7362),
        "nagpur" to (21.1458 to 79.0882),
        "indore" to (22.7196 to 75.8577),
        "surat" to (21.1702 to 72.8311),
        "chandigarh" to (30.7333 to 76.7794),
    )

    fun knownCoordinatesForPlace(placeLabel: String?): Pair<Double, Double>? {
        val clean = placeLabel?.lowercase()?.trim().orEmpty()
        if (clean.isBlank()) return null
        val tokens = clean.split(",", "·", "-", "/").map { it.trim() }.filter { it.isNotBlank() }
        for (token in tokens) {
            knownCityCoordinates[token]?.let { return it }
        }
        return knownCityCoordinates.entries.firstOrNull { (city, _) -> clean.contains(city) }?.value
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun formatDistanceKm(km: Double): String {
        return when {
            km < 1.0 -> "< 1 km"
            km < 10.0 -> "${"%.1f".format(Locale.US, km)} km"
            else -> "${kotlin.math.round(km).toInt()} km"
        }
    }
}


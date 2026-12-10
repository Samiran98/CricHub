package com.crichub.app.core.common

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

data class DeviceLocationInfo(
    val latitude: Double,
    val longitude: Double,
    val localityName: String,
    val districtAndState: String,
    val regionName: String = buildRegionName(localityName, districtAndState),
    val isReverseGeocoded: Boolean = true,
) {
    companion object {
        fun buildRegionName(localityName: String, districtAndState: String): String {
            val loc = localityName.trim()
            val sec = districtAndState.trim()
            return when {
                loc.isNotBlank() && sec.isNotBlank() -> "$loc, $sec"
                loc.isNotBlank() -> loc
                sec.isNotBlank() -> sec
                else -> ""
            }
        }
    }
}

sealed class LocationFailureException(message: String) : Exception(message) {
    class PermissionDenied : LocationFailureException("Location permission is required to detect your area.")
    class ServicesDisabled : LocationFailureException("Location services are turned off.")
    class Unavailable : LocationFailureException("Unable to detect your current location right now.")
}

object LocationHelper {

    fun isLocationEnabled(context: Context): Boolean {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager)
        } catch (_: Exception) {
            false
        }
    }

    fun hasFineLocationPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PermissionChecker.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun hasCoarseLocationPermission(context: Context): Boolean {
        return try {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PermissionChecker.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
    }

    fun hasLocationPermission(context: Context): Boolean =
        hasFineLocationPermission(context) || hasCoarseLocationPermission(context)

    suspend fun checkLocationSettingsResolution(context: Context): ResolvableApiException? =
        withContext(Dispatchers.IO) {
            try {
                val priority = if (hasFineLocationPermission(context)) {
                    Priority.PRIORITY_HIGH_ACCURACY
                } else {
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY
                }
                val locationRequest = LocationRequest.Builder(priority, 10_000L).build()
                val settingsRequest = LocationSettingsRequest.Builder()
                    .addLocationRequest(locationRequest)
                    .setAlwaysShow(true)
                    .build()
                suspendCancellableCoroutine { cont ->
                    LocationServices.getSettingsClient(context)
                        .checkLocationSettings(settingsRequest)
                        .addOnSuccessListener {
                            if (cont.isActive) cont.resume(null)
                        }
                        .addOnFailureListener { exception ->
                            if (cont.isActive) {
                                cont.resume(exception as? ResolvableApiException)
                            }
                        }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): Result<DeviceLocationInfo> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) {
            return@withContext Result.failure(LocationFailureException.PermissionDenied())
        }
        if (!isLocationEnabled(context)) {
            return@withContext Result.failure(LocationFailureException.ServicesDisabled())
        }

        try {
            val hasFine = hasFineLocationPermission(context)
            val priority = if (hasFine) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

            var location: Location? = null

            // Primary: Fused Location Provider (combines GPS, Wi-Fi, and mobile network positioning)
            try {
                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                val currentRequest = CurrentLocationRequest.Builder()
                    .setPriority(priority)
                    .setDurationMillis(8_000L)
                    .setMaxUpdateAgeMillis(120_000L)
                    .build()

                val cts = CancellationTokenSource()
                location = withTimeoutOrNull(9_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        cont.invokeOnCancellation { cts.cancel() }
                        fusedLocationClient.getCurrentLocation(currentRequest, cts.token)
                            .addOnSuccessListener { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                            .addOnCanceledListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    }
                }
                if (location == null) {
                    cts.cancel()
                    location = fusedLocationClient.lastLocation.awaitResult()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Fall back to last known LocationManager fix only if Play Services fails
            }

            if (location == null) {
                location = getBestLastKnownFromManager(context)
            }

            if (location == null) {
                return@withContext Result.failure(LocationFailureException.Unavailable())
            }

            val lat = location.latitude
            val lon = location.longitude
            val geocoded = reverseGeocode(context, lat, lon)

            Result.success(
                DeviceLocationInfo(
                    latitude = lat,
                    longitude = lon,
                    localityName = geocoded?.first.orEmpty(),
                    districtAndState = geocoded?.second.orEmpty(),
                    regionName = geocoded?.third.orEmpty(),
                    isReverseGeocoded = geocoded != null,
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            Result.failure(LocationFailureException.Unavailable())
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener {
            if (cont.isActive) cont.resume(null)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownFromManager(context: Context): Location? {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return null
            val gpsLoc = if (hasFineLocationPermission(context) && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            } else null
            val netLoc = if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            } else null
            when {
                gpsLoc != null && netLoc != null -> if (gpsLoc.time >= netLoc.time) gpsLoc else netLoc
                gpsLoc != null -> gpsLoc
                else -> netLoc
            }
        } catch (_: Exception) {
            null
        }
    }

    internal suspend fun reverseGeocode(
        context: Context,
        lat: Double,
        lon: Double,
    ): Triple<String, String, String>? = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext null
            val geocoder = Geocoder(context, Locale.getDefault())
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(5_000L) {
                    suspendCancellableCoroutine<Address?> { cont ->
                        geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            } ?: return@withContext null

            extractPlaceNames(address)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    internal fun extractPlaceNames(address: Address): Triple<String, String, String>? {
        val subLocality = address.subLocality?.trim()?.takeIf(::isMeaningfulPlaceName)
        val locality = address.locality?.trim()?.takeIf(::isMeaningfulPlaceName)
        val subAdmin = address.subAdminArea?.trim()?.takeIf(::isMeaningfulPlaceName)
        val admin = address.adminArea?.trim()?.takeIf(::isMeaningfulPlaceName)
        val country = address.countryName?.trim()?.takeIf(::isMeaningfulPlaceName)

        // Village, locality, sublocality, town or city
        val detectedLocality = subLocality ?: locality ?: subAdmin ?: admin ?: return null

        // District and State as secondary text
        val secondaryParts = mutableListOf<String>()
        val districtCandidate = when {
            subAdmin != null && !subAdmin.equals(detectedLocality, ignoreCase = true) -> subAdmin
            locality != null && !locality.equals(detectedLocality, ignoreCase = true) -> locality
            else -> null
        }
        if (districtCandidate != null) {
            secondaryParts.add(districtCandidate)
        }
        if (admin != null &&
            !admin.equals(detectedLocality, ignoreCase = true) &&
            secondaryParts.none { it.equals(admin, ignoreCase = true) }
        ) {
            secondaryParts.add(admin)
        }
        if (secondaryParts.isEmpty() && country != null && !country.equals(detectedLocality, ignoreCase = true)) {
            secondaryParts.add(country)
        }

        val districtStateText = secondaryParts.joinToString(", ")
        val fullRegion = DeviceLocationInfo.buildRegionName(detectedLocality, districtStateText)
        return Triple(detectedLocality, districtStateText, fullRegion)
    }

    private fun isMeaningfulPlaceName(value: String): Boolean {
        if (value.isBlank()) return false
        // Ignore Plus Codes (e.g. "7Q2G+5X") or pure numeric codes (e.g. postal/house numbers)
        if (value.contains("+") && value.length <= 12) return false
        if (value.all { it.isDigit() || it == '-' || it == ' ' }) return false
        return true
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

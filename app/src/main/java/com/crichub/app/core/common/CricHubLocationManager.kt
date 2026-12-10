package com.crichub.app.core.common

import android.content.Context
import com.crichub.app.core.sync.CricHubRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppLocationState(
    val localityName: String = "",
    val districtAndState: String = "",
    val regionName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lastUpdatedMillis: Long = 0L,
    val isDetecting: Boolean = false,
    val hasPermission: Boolean = false,
    val hasFinePermission: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasLocation: Boolean
        get() = localityName.isNotBlank() || regionName.isNotBlank()

    val headerLabel: String
        get() = localityName.ifBlank { regionName.substringBefore(',').trim() }
}

private data class RuntimeLocationStatus(
    val isDetecting: Boolean = false,
    val hasPermission: Boolean = false,
    val hasFinePermission: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val errorMessage: String? = null,
)

class CricHubLocationManager(
    context: Context,
    private val preferences: AppPreferencesRepository,
    private val repository: CricHubRepository,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val runtimeStatus = MutableStateFlow(
        RuntimeLocationStatus(
            hasPermission = LocationHelper.hasLocationPermission(appContext),
            hasFinePermission = LocationHelper.hasFineLocationPermission(appContext),
            isLocationEnabled = LocationHelper.isLocationEnabled(appContext),
        )
    )

    @Volatile
    private var startupDetectionAttempted = false

    val locationState: StateFlow<AppLocationState> = combine(
        preferences.preferencesFlow,
        runtimeStatus,
    ) { prefs, runtime ->
        AppLocationState(
            localityName = prefs.localityName,
            districtAndState = prefs.districtState,
            regionName = prefs.region,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            lastUpdatedMillis = prefs.locationUpdatedAtMillis,
            isDetecting = runtime.isDetecting,
            hasPermission = runtime.hasPermission,
            hasFinePermission = runtime.hasFinePermission,
            isLocationEnabled = runtime.isLocationEnabled,
            errorMessage = runtime.errorMessage,
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AppLocationState(
            hasPermission = LocationHelper.hasLocationPermission(appContext),
            hasFinePermission = LocationHelper.hasFineLocationPermission(appContext),
            isLocationEnabled = LocationHelper.isLocationEnabled(appContext),
        ),
    )

    fun refreshSystemStatus() {
        val hasPerm = LocationHelper.hasLocationPermission(appContext)
        val hasFine = LocationHelper.hasFineLocationPermission(appContext)
        val isEnabled = LocationHelper.isLocationEnabled(appContext)
        runtimeStatus.update { current ->
            val clearError = (hasPerm && isEnabled && current.errorMessage != null)
            current.copy(
                hasPermission = hasPerm,
                hasFinePermission = hasFine,
                isLocationEnabled = isEnabled,
                errorMessage = if (clearError) null else current.errorMessage,
            )
        }
    }

    fun detectOnAppOpenIfPermitted() {
        if (startupDetectionAttempted) return
        startupDetectionAttempted = true
        scope.launch {
            refreshSystemStatus()
            val status = runtimeStatus.value
            if (!status.hasPermission || !status.isLocationEnabled) return@launch

            val cachedPrefs = preferences.preferencesFlow.first()
            val ageMillis = System.currentTimeMillis() - cachedPrefs.locationUpdatedAtMillis
            val isFreshCache = cachedPrefs.hasCachedLocation &&
                cachedPrefs.locationUpdatedAtMillis > 0L &&
                ageMillis in 0L..SESSION_CACHE_FRESH_MILLIS
            if (!isFreshCache) {
                detectLocationInternal(showErrorOnFailure = false)
            }
        }
    }

    fun updateLocationNow(onSuccess: ((DeviceLocationInfo) -> Unit)? = null) {
        scope.launch {
            detectLocationInternal(showErrorOnFailure = true, onSuccess = onSuccess)
        }
    }

    fun onPermissionResult(granted: Boolean, onSuccess: ((DeviceLocationInfo) -> Unit)? = null) {
        refreshSystemStatus()
        if (granted) {
            if (runtimeStatus.value.isLocationEnabled) {
                updateLocationNow(onSuccess = onSuccess)
            }
        } else {
            runtimeStatus.update {
                it.copy(
                    isDetecting = false,
                    errorMessage = "Location permission denied. You can still use CricHub without it.",
                )
            }
        }
    }

    fun onLocationServicesEnabled(onSuccess: ((DeviceLocationInfo) -> Unit)? = null) {
        refreshSystemStatus()
        if (runtimeStatus.value.hasPermission && runtimeStatus.value.isLocationEnabled) {
            updateLocationNow(onSuccess = onSuccess)
        }
    }

    fun clearError() {
        runtimeStatus.update { it.copy(errorMessage = null) }
    }

    fun setManualLocation(
        state: String,
        district: String,
        block: String,
        latitude: Double? = null,
        longitude: Double? = null,
        onSuccess: (() -> Unit)? = null,
    ) {
        val cleanState = state.trim().ifBlank { IndianAdministrativeLocations.DEFAULT_STATE_NAME }
        val cleanDistrict = district.trim()
        val cleanBlock = block.trim().ifBlank { cleanDistrict }
        if (cleanBlock.isBlank()) return
        val districtState = listOf(cleanDistrict, cleanState).filter { it.isNotBlank() }.joinToString(", ")
        val fullRegion = listOf(cleanBlock, cleanDistrict, cleanState).filter { it.isNotBlank() }.joinToString(", ")
        val resolvedCoords = if (latitude != null && longitude != null) {
            latitude to longitude
        } else {
            TournamentDistanceHelper.knownCoordinatesForPlace(cleanBlock)
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(cleanDistrict)
                ?: TournamentDistanceHelper.knownCoordinatesForPlace(cleanState)
        }
        scope.launch {
            preferences.setDetectedLocation(
                locality = cleanBlock,
                districtState = districtState,
                region = fullRegion,
                latitude = resolvedCoords?.first,
                longitude = resolvedCoords?.second,
            )
            runtimeStatus.update { it.copy(isDetecting = false, errorMessage = null) }
            syncManualLocationToUserProfileIfSignedIn(
                regionName = fullRegion,
                latitude = resolvedCoords?.first,
                longitude = resolvedCoords?.second,
            )
            onSuccess?.invoke()
        }
    }

    private suspend fun syncManualLocationToUserProfileIfSignedIn(
        regionName: String,
        latitude: Double?,
        longitude: Double?,
    ) {
        val currentUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        } ?: return
        val prefs = preferences.preferencesFlow.first()
        val displayName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "CricHub Player"
        runCatching {
            repository.syncUserProfile(
                displayName = displayName,
                region = regionName,
                preferredLanguage = prefs.language.code,
                photoUrl = currentUser.photoUrl?.toString(),
                latitude = latitude,
                longitude = longitude,
            )
        }
    }

    private suspend fun detectLocationInternal(
        showErrorOnFailure: Boolean,
        onSuccess: ((DeviceLocationInfo) -> Unit)? = null,
    ) {
        refreshSystemStatus()
        val currentStatus = runtimeStatus.value
        if (currentStatus.isDetecting) return

        if (!currentStatus.hasPermission) {
            if (showErrorOnFailure) {
                runtimeStatus.update {
                    it.copy(errorMessage = "Location permission is required to detect your area.")
                }
            }
            return
        }
        if (!currentStatus.isLocationEnabled) {
            if (showErrorOnFailure) {
                runtimeStatus.update {
                    it.copy(errorMessage = "Location services are turned off.")
                }
            }
            return
        }

        runtimeStatus.update { it.copy(isDetecting = true, errorMessage = null) }

        try {
            val result = LocationHelper.fetchCurrentLocation(appContext)
            result.fold(
                onSuccess = { rawInfo ->
                    val resolvedInfo = resolveWithCachedFallback(rawInfo)
                    preferences.setDetectedLocation(
                        locality = resolvedInfo.localityName,
                        districtState = resolvedInfo.districtAndState,
                        region = resolvedInfo.regionName,
                        latitude = resolvedInfo.latitude,
                        longitude = resolvedInfo.longitude,
                    )
                    runtimeStatus.update { it.copy(isDetecting = false, errorMessage = null) }
                    syncToUserProfileIfSignedIn(resolvedInfo)
                    onSuccess?.invoke(resolvedInfo)
                },
                onFailure = { err ->
                    runtimeStatus.update {
                        it.copy(
                            isDetecting = false,
                            errorMessage = if (showErrorOnFailure) {
                                err.localizedMessage ?: "Unable to detect location. Try again."
                            } else {
                                null
                            },
                        )
                    }
                },
            )
        } catch (ce: CancellationException) {
            runtimeStatus.update { it.copy(isDetecting = false) }
            throw ce
        } catch (e: Exception) {
            runtimeStatus.update {
                it.copy(
                    isDetecting = false,
                    errorMessage = if (showErrorOnFailure) {
                        e.localizedMessage ?: "Unable to detect location. Try again."
                    } else {
                        null
                    },
                )
            }
        }
    }

    private suspend fun resolveWithCachedFallback(info: DeviceLocationInfo): DeviceLocationInfo {
        if (info.isReverseGeocoded && info.localityName.isNotBlank()) {
            return info
        }
        val cached = preferences.preferencesFlow.first()
        val cachedLat = cached.latitude
        val cachedLon = cached.longitude
        val isNearCached = if (cachedLat != null && cachedLon != null) {
            TournamentDistanceHelper.distanceKm(cachedLat, cachedLon, info.latitude, info.longitude) <= 15.0
        } else {
            false
        }
        return if (isNearCached && cached.localityName.isNotBlank()) {
            info.copy(
                localityName = cached.localityName,
                districtAndState = cached.districtState,
                regionName = cached.region,
            )
        } else {
            info.copy(
                localityName = "Current area",
                districtAndState = "",
                regionName = "Current area",
            )
        }
    }

    private suspend fun syncToUserProfileIfSignedIn(info: DeviceLocationInfo) {
        val currentUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        } ?: return
        val prefs = preferences.preferencesFlow.first()
        val displayName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "CricHub Player"
        runCatching {
            repository.syncUserProfile(
                displayName = displayName,
                region = info.regionName,
                preferredLanguage = prefs.language.code,
                photoUrl = currentUser.photoUrl?.toString(),
                latitude = info.latitude,
                longitude = info.longitude,
            )
        }
    }

    private companion object {
        const val SESSION_CACHE_FRESH_MILLIS = 5 * 60 * 1000L // 5 minutes
    }
}

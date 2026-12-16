package com.crichub.app.core.common

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val STALE_LIVE_MATCH_DEFAULT_HOURS = 6

fun isStaleLiveMatch(
    status: MatchStatus,
    lastActivityAtMillis: Long,
    thresholdHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean {
    if (status != MatchStatus.LIVE &&
        status != MatchStatus.INNINGS_BREAK &&
        status != MatchStatus.INTERRUPTED
    ) {
        return false
    }
    if (lastActivityAtMillis <= 0L) return false
    val thresholdMillis = thresholdHours.coerceAtLeast(1) * 3_600_000L
    return (nowMillis - lastActivityAtMillis) >= thresholdMillis
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "crichub_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AppLanguage(val code: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "বাংলা"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class UserPreferences(
    val languageSelected: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val isGuestMode: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val staleLiveMatchHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
    val region: String = "",
    val localityName: String = "",
    val districtState: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationUpdatedAtMillis: Long = 0L,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val reducedMotion: Boolean = false,
    val activeUnfinishedMatchId: String? = null,
    val recentTeamIds: List<String> = emptyList(),
    val quickMatchDraftJson: String? = null,
    val standardMatchDraftJson: String? = null,
    val tournamentDraftJson: String? = null,
    val savedTournamentIds: Set<String> = emptySet(),
    val savedMatchIds: Set<String> = emptySet(),
    val savedTeamIds: Set<String> = emptySet(),
    val lastPlayingFormat: PlayingFormat? = null,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val lastFcmToken: String? = null,
    val customDisplayName: String = "",
    val teamDescriptions: Map<String, String> = emptyMap(),
) {
    val hasCachedLocation: Boolean
        get() = localityName.isNotBlank() || region.isNotBlank() || (latitude != null && longitude != null)
}

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE_SELECTED = booleanPreferencesKey("language_selected")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val STALE_LIVE_MATCH_HOURS = intPreferencesKey("stale_live_match_hours")
        val REGION = stringPreferencesKey("region")
        val LOCALITY_NAME = stringPreferencesKey("locality_name")
        val DISTRICT_STATE = stringPreferencesKey("district_state")
        val REGION_LAT = doublePreferencesKey("region_lat")
        val REGION_LON = doublePreferencesKey("region_lon")
        val LOCATION_UPDATED_AT = androidx.datastore.preferences.core.longPreferencesKey("location_updated_at")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val ACTIVE_MATCH_ID = stringPreferencesKey("active_match_id")
        val RECENT_TEAM_IDS = stringPreferencesKey("recent_team_ids")
        val QUICK_MATCH_DRAFT_JSON = stringPreferencesKey("quick_match_draft_json")
        val STANDARD_MATCH_DRAFT_JSON = stringPreferencesKey("standard_match_draft_json")
        val TOURNAMENT_DRAFT_JSON = stringPreferencesKey("tournament_draft_json")
        val SAVED_TOURNAMENT_IDS = stringPreferencesKey("saved_tournament_ids")
        val SAVED_MATCH_IDS = stringPreferencesKey("saved_match_ids")
        val SAVED_TEAM_IDS = stringPreferencesKey("saved_team_ids")
        val LAST_PLAYING_FORMAT = stringPreferencesKey("last_playing_format")
        val NOTIFICATION_PREFS_JSON = stringPreferencesKey("notification_prefs_json")
        val LAST_FCM_TOKEN = stringPreferencesKey("last_fcm_token")
        val CUSTOM_DISPLAY_NAME = stringPreferencesKey("custom_display_name")
        val TEAM_DESCRIPTIONS_JSON = stringPreferencesKey("team_descriptions_json")
    }

    private val prefsJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val rawRecent = prefs[Keys.RECENT_TEAM_IDS].orEmpty()
        val recentIds = rawRecent.split("|").map { it.trim() }.filter { it.isNotBlank() }
        val savedIds = prefs[Keys.SAVED_TOURNAMENT_IDS].orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val savedMatchIds = prefs[Keys.SAVED_MATCH_IDS].orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val savedTeamIds = prefs[Keys.SAVED_TEAM_IDS].orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val storedRegion = prefs[Keys.REGION]?.trim().orEmpty()
        val derivedLocality = prefs[Keys.LOCALITY_NAME]?.trim().orEmpty()
            .ifBlank { storedRegion.substringBefore(',').trim() }
        val derivedDistrictState = prefs[Keys.DISTRICT_STATE]?.trim().orEmpty()
            .ifBlank { storedRegion.substringAfter(',', "").trim() }

        val onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        UserPreferences(
            languageSelected = prefs[Keys.LANGUAGE_SELECTED] ?: onboardingCompleted,
            onboardingCompleted = onboardingCompleted,
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE] ?: "en"),
            staleLiveMatchHours = (prefs[Keys.STALE_LIVE_MATCH_HOURS] ?: STALE_LIVE_MATCH_DEFAULT_HOURS).coerceAtLeast(1),
            region = storedRegion,
            localityName = derivedLocality,
            districtState = derivedDistrictState,
            latitude = prefs[Keys.REGION_LAT],
            longitude = prefs[Keys.REGION_LON],
            locationUpdatedAtMillis = prefs[Keys.LOCATION_UPDATED_AT] ?: 0L,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.LIGHT,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            activeUnfinishedMatchId = prefs[Keys.ACTIVE_MATCH_ID]?.takeIf { it.isNotBlank() },
            recentTeamIds = recentIds,
            quickMatchDraftJson = prefs[Keys.QUICK_MATCH_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            standardMatchDraftJson = prefs[Keys.STANDARD_MATCH_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            tournamentDraftJson = prefs[Keys.TOURNAMENT_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            savedTournamentIds = savedIds,
            savedMatchIds = savedMatchIds,
            savedTeamIds = savedTeamIds,
            lastPlayingFormat = prefs[Keys.LAST_PLAYING_FORMAT]
                ?.let { PlayingFormat.fromCode(it) }
                ?.takeIf { it != PlayingFormat.NOT_SPECIFIED },
            notificationPreferences = prefs[Keys.NOTIFICATION_PREFS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { raw ->
                    runCatching { prefsJson.decodeFromString(NotificationPreferences.serializer(), raw) }.getOrNull()
                } ?: NotificationPreferences(),
            lastFcmToken = prefs[Keys.LAST_FCM_TOKEN]?.takeIf { it.isNotBlank() },
            customDisplayName = prefs[Keys.CUSTOM_DISPLAY_NAME]?.trim().orEmpty(),
            teamDescriptions = prefs[Keys.TEAM_DESCRIPTIONS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { raw ->
                    runCatching { prefsJson.decodeFromString<Map<String, String>>(raw) }.getOrNull()
                } ?: emptyMap(),
        )
    }

    suspend fun setLanguageSelected(selected: Boolean) {
        context.dataStore.edit { it[Keys.LANGUAGE_SELECTED] = selected }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_GUEST_MODE] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit {
            it[Keys.LANGUAGE_CODE] = language.code
            it[Keys.LANGUAGE_SELECTED] = true
        }
    }

    suspend fun setStaleLiveMatchHours(hours: Int) {
        context.dataStore.edit { it[Keys.STALE_LIVE_MATCH_HOURS] = hours.coerceAtLeast(1) }
    }

    suspend fun setDetectedLocation(
        locality: String,
        districtState: String,
        region: String,
        latitude: Double?,
        longitude: Double?,
        updatedAtMillis: Long = System.currentTimeMillis(),
    ) {
        val cleanLocality = locality.trim().ifBlank { region.substringBefore(',').trim() }
        val cleanDistrictState = districtState.trim().ifBlank { region.substringAfter(',', "").trim() }
        val cleanRegion = region.trim().ifBlank {
            if (cleanDistrictState.isNotBlank() && cleanLocality.isNotBlank()) {
                "$cleanLocality, $cleanDistrictState"
            } else {
                cleanLocality
            }
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.REGION] = cleanRegion
            prefs[Keys.LOCALITY_NAME] = cleanLocality
            prefs[Keys.DISTRICT_STATE] = cleanDistrictState
            prefs[Keys.LOCATION_UPDATED_AT] = updatedAtMillis
            if (latitude != null && longitude != null) {
                prefs[Keys.REGION_LAT] = latitude
                prefs[Keys.REGION_LON] = longitude
            }
        }
    }

    suspend fun setRegionWithCoordinates(region: String, latitude: Double?, longitude: Double?) {
        val clean = region.trim()
        if (clean.isBlank() && (latitude == null || longitude == null)) return
        val loc = clean.substringBefore(',').trim()
        val distState = clean.substringAfter(',', "").trim()
        setDetectedLocation(
            locality = loc,
            districtState = distState,
            region = clean,
            latitude = latitude,
            longitude = longitude,
        )
    }

    suspend fun setRegion(region: String) {
        val clean = region.trim()
        if (clean.isBlank()) return
        val known = TournamentDistanceHelper.knownCoordinatesForPlace(clean)
        setRegionWithCoordinates(clean, known?.first, known?.second)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setActiveUnfinishedMatchId(matchId: String?) {
        context.dataStore.edit { prefs ->
            if (matchId.isNullOrBlank()) prefs.remove(Keys.ACTIVE_MATCH_ID)
            else prefs[Keys.ACTIVE_MATCH_ID] = matchId
        }
    }

    suspend fun recordRecentTeamIds(vararg teamIds: String) {
        val incoming = teamIds.map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("tmp_team_") }
        if (incoming.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TEAM_IDS].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val merged = (incoming.reversed() + current).distinct().take(6)
            prefs[Keys.RECENT_TEAM_IDS] = merged.joinToString("|")
        }
    }

    suspend fun setQuickMatchDraftJson(json: String?) {
        context.dataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.QUICK_MATCH_DRAFT_JSON)
            else prefs[Keys.QUICK_MATCH_DRAFT_JSON] = json
        }
    }

    suspend fun setStandardMatchDraftJson(json: String?) {
        context.dataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.STANDARD_MATCH_DRAFT_JSON)
            else prefs[Keys.STANDARD_MATCH_DRAFT_JSON] = json
        }
    }

    suspend fun setTournamentDraftJson(json: String?) {
        context.dataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.TOURNAMENT_DRAFT_JSON)
            else prefs[Keys.TOURNAMENT_DRAFT_JSON] = json
        }
    }

    suspend fun toggleSavedTournamentId(tournamentId: String) {
        val clean = tournamentId.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_TOURNAMENT_IDS].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (!current.add(clean)) current.remove(clean)
            prefs[Keys.SAVED_TOURNAMENT_IDS] = current.joinToString("|")
        }
    }

    suspend fun toggleSavedMatchId(matchId: String) {
        val clean = matchId.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_MATCH_IDS].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (!current.add(clean)) current.remove(clean)
            prefs[Keys.SAVED_MATCH_IDS] = current.joinToString("|")
        }
    }

    suspend fun toggleSavedTeamId(teamId: String) {
        val clean = teamId.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_TEAM_IDS].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (!current.add(clean)) current.remove(clean)
            prefs[Keys.SAVED_TEAM_IDS] = current.joinToString("|")
        }
    }

    suspend fun removeSavedTeamId(teamId: String) {
        val clean = teamId.trim()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_TEAM_IDS].orEmpty()
                .split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() && it != clean }
            prefs[Keys.SAVED_TEAM_IDS] = current.joinToString("|")
        }
    }

    suspend fun setLastPlayingFormat(format: PlayingFormat) {
        if (format == PlayingFormat.NOT_SPECIFIED) return
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_PLAYING_FORMAT] = format.code
        }
    }

    suspend fun setNotificationPreferences(notificationPreferences: NotificationPreferences) {
        val sanitizedDistance = if (notificationPreferences.nearbyDistanceKm in NotificationPreferences.SUPPORTED_DISTANCES_KM) {
            notificationPreferences.nearbyDistanceKm
        } else {
            25
        }
        val normalized = notificationPreferences.copy(nearbyDistanceKm = sanitizedDistance)
        val encoded = prefsJson.encodeToString(NotificationPreferences.serializer(), normalized)
        context.dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PREFS_JSON] = encoded
        }
    }

    suspend fun updateNotificationPreferences(transform: (NotificationPreferences) -> NotificationPreferences) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.NOTIFICATION_PREFS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { raw ->
                    runCatching { prefsJson.decodeFromString(NotificationPreferences.serializer(), raw) }.getOrNull()
                } ?: NotificationPreferences()
            val updated = transform(current)
            val sanitizedDistance = if (updated.nearbyDistanceKm in NotificationPreferences.SUPPORTED_DISTANCES_KM) {
                updated.nearbyDistanceKm
            } else {
                25
            }
            prefs[Keys.NOTIFICATION_PREFS_JSON] = prefsJson.encodeToString(
                NotificationPreferences.serializer(),
                updated.copy(nearbyDistanceKm = sanitizedDistance),
            )
        }
    }

    suspend fun setLastFcmToken(token: String?) {
        context.dataStore.edit { prefs ->
            if (token.isNullOrBlank()) prefs.remove(Keys.LAST_FCM_TOKEN)
            else prefs[Keys.LAST_FCM_TOKEN] = token.trim()
        }
    }

    suspend fun setCustomDisplayName(displayName: String) {
        context.dataStore.edit { prefs ->
            val clean = displayName.trim()
            if (clean.isBlank()) prefs.remove(Keys.CUSTOM_DISPLAY_NAME)
            else prefs[Keys.CUSTOM_DISPLAY_NAME] = clean
        }
    }

    suspend fun setTeamDescription(teamId: String, description: String) {
        val cleanId = teamId.trim()
        if (cleanId.isBlank()) return
        val cleanDesc = description.trim()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.TEAM_DESCRIPTIONS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { raw -> runCatching { prefsJson.decodeFromString<Map<String, String>>(raw) }.getOrNull() }
                ?.toMutableMap()
                ?: mutableMapOf()
            if (cleanDesc.isBlank()) current.remove(cleanId) else current[cleanId] = cleanDesc
            prefs[Keys.TEAM_DESCRIPTIONS_JSON] = prefsJson.encodeToString<Map<String, String>>(current)
        }
    }

    suspend fun clearUserSessionData() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.IS_GUEST_MODE)
            prefs.remove(Keys.ACTIVE_MATCH_ID)
            prefs.remove(Keys.RECENT_TEAM_IDS)
            prefs.remove(Keys.QUICK_MATCH_DRAFT_JSON)
            prefs.remove(Keys.STANDARD_MATCH_DRAFT_JSON)
            prefs.remove(Keys.TOURNAMENT_DRAFT_JSON)
            prefs.remove(Keys.SAVED_TOURNAMENT_IDS)
            prefs.remove(Keys.SAVED_MATCH_IDS)
            prefs.remove(Keys.SAVED_TEAM_IDS)
            prefs.remove(Keys.LAST_PLAYING_FORMAT)
            prefs.remove(Keys.NOTIFICATION_PREFS_JSON)
            prefs.remove(Keys.LAST_FCM_TOKEN)
            prefs.remove(Keys.CUSTOM_DISPLAY_NAME)
            prefs.remove(Keys.TEAM_DESCRIPTIONS_JSON)
        }
    }
}



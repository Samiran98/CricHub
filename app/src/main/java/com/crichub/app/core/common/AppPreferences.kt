package com.crichub.app.core.common

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.crichub.app.domain.scoring.PlayingFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
    val onboardingCompleted: Boolean = false,
    val isGuestMode: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val region: String = "Kolkata, WB",
    val localityName: String = "Kolkata",
    val districtState: String = "West Bengal",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val reducedMotion: Boolean = false,
    val activeUnfinishedMatchId: String? = null,
    val recentTeamIds: List<String> = emptyList(),
    val quickMatchDraftJson: String? = null,
    val standardMatchDraftJson: String? = null,
    val tournamentDraftJson: String? = null,
    val savedTournamentIds: Set<String> = emptySet(),
    val lastPlayingFormat: PlayingFormat? = null,
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val REGION = stringPreferencesKey("region")
        val LOCALITY_NAME = stringPreferencesKey("locality_name")
        val DISTRICT_STATE = stringPreferencesKey("district_state")
        val REGION_LAT = doublePreferencesKey("region_lat")
        val REGION_LON = doublePreferencesKey("region_lon")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val ACTIVE_MATCH_ID = stringPreferencesKey("active_match_id")
        val RECENT_TEAM_IDS = stringPreferencesKey("recent_team_ids")
        val QUICK_MATCH_DRAFT_JSON = stringPreferencesKey("quick_match_draft_json")
        val STANDARD_MATCH_DRAFT_JSON = stringPreferencesKey("standard_match_draft_json")
        val TOURNAMENT_DRAFT_JSON = stringPreferencesKey("tournament_draft_json")
        val SAVED_TOURNAMENT_IDS = stringPreferencesKey("saved_tournament_ids")
        val LAST_PLAYING_FORMAT = stringPreferencesKey("last_playing_format")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val rawRecent = prefs[Keys.RECENT_TEAM_IDS].orEmpty()
        val recentIds = rawRecent.split("|").map { it.trim() }.filter { it.isNotBlank() }
        val savedIds = prefs[Keys.SAVED_TOURNAMENT_IDS].orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val storedRegion = prefs[Keys.REGION] ?: "Kolkata, WB"
        val derivedLocality = prefs[Keys.LOCALITY_NAME]
            ?: storedRegion.substringBefore(',').trim().ifBlank { "Kolkata" }
        val derivedDistrictState = prefs[Keys.DISTRICT_STATE]
            ?: storedRegion.substringAfter(',', "").trim().ifBlank { "West Bengal" }

        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE] ?: "en"),
            region = storedRegion,
            localityName = derivedLocality,
            districtState = derivedDistrictState,
            latitude = prefs[Keys.REGION_LAT],
            longitude = prefs[Keys.REGION_LON],
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            activeUnfinishedMatchId = prefs[Keys.ACTIVE_MATCH_ID]?.takeIf { it.isNotBlank() },
            recentTeamIds = recentIds,
            quickMatchDraftJson = prefs[Keys.QUICK_MATCH_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            standardMatchDraftJson = prefs[Keys.STANDARD_MATCH_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            tournamentDraftJson = prefs[Keys.TOURNAMENT_DRAFT_JSON]?.takeIf { it.isNotBlank() },
            savedTournamentIds = savedIds,
            lastPlayingFormat = prefs[Keys.LAST_PLAYING_FORMAT]
                ?.let { PlayingFormat.fromCode(it) }
                ?.takeIf { it != PlayingFormat.NOT_SPECIFIED },
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_GUEST_MODE] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE_CODE] = language.code }
    }

    suspend fun setDetectedLocation(
        locality: String,
        districtState: String,
        region: String,
        latitude: Double?,
        longitude: Double?,
    ) {
        val cleanRegion = region.trim().ifBlank { "Kolkata, WB" }
        val cleanLocality = locality.trim().ifBlank { cleanRegion.substringBefore(',').trim() }
        val cleanDistrictState = districtState.trim().ifBlank { cleanRegion.substringAfter(',', "").trim() }
        context.dataStore.edit { prefs ->
            prefs[Keys.REGION] = cleanRegion
            prefs[Keys.LOCALITY_NAME] = cleanLocality
            prefs[Keys.DISTRICT_STATE] = cleanDistrictState
            if (latitude != null && longitude != null) {
                prefs[Keys.REGION_LAT] = latitude
                prefs[Keys.REGION_LON] = longitude
            } else {
                prefs.remove(Keys.REGION_LAT)
                prefs.remove(Keys.REGION_LON)
            }
        }
    }

    suspend fun setRegionWithCoordinates(region: String, latitude: Double?, longitude: Double?) {
        val clean = region.trim().ifBlank { "Kolkata, WB" }
        val loc = clean.substringBefore(',').trim()
        val distState = clean.substringAfter(',', "").trim()
        setDetectedLocation(
            locality = loc,
            districtState = distState,
            region = clean,
            latitude = latitude,
            longitude = longitude
        )
    }

    suspend fun setRegion(region: String) {
        val clean = region.trim().ifBlank { "Kolkata, WB" }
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

    suspend fun setLastPlayingFormat(format: PlayingFormat) {
        if (format == PlayingFormat.NOT_SPECIFIED) return
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_PLAYING_FORMAT] = format.code
        }
    }
}


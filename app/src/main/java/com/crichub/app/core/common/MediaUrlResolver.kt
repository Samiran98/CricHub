package com.crichub.app.core.common

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Resolves, normalizes, and optimizes image URLs for banners, posters, and team logos
 * without ever mutating stored source URLs on read or transient load failures.
 */
object MediaUrlResolver {

    const val PRESET_SCHEME = "preset://"
    const val PRESET_VILLAGE_CRICKET = "preset://village_cricket"
    const val PRESET_CLUB_TOURNAMENT = "preset://club_tournament"
    const val PRESET_TURF_BOX = "preset://turf_box"
    const val PRESET_CORPORATE_CUP = "preset://corporate_cup"
    const val PRESET_CRICKET_PITCH = "preset://cricket_pitch"
    const val PRESET_TOURNAMENT_TROPHY = "preset://tournament_trophy"
    const val PRESET_SCORING_GROUND = "preset://scoring_ground"

    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            trimmed.startsWith(PRESET_SCHEME, ignoreCase = true) -> {
                val key = trimmed.drop(PRESET_SCHEME.length).trim().lowercase()
                if (key.isBlank()) null else "$PRESET_SCHEME$key"
            }
            trimmed.startsWith("http://res.cloudinary.com/", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("http://", ignoreCase = true) && trimmed.contains("cloudinary.com", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("http://")
            else -> trimmed
        }
    }

    fun isPresetBanner(raw: String?): Boolean {
        val norm = normalizeUrl(raw) ?: return false
        return norm.startsWith(PRESET_SCHEME, ignoreCase = true)
    }

    fun presetKeyOrNull(raw: String?): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (!norm.startsWith(PRESET_SCHEME, ignoreCase = true)) return null
        return norm.drop(PRESET_SCHEME.length).trim().lowercase().takeIf { it.isNotBlank() }
    }

    fun defaultTournamentPresetUri(
        category: com.crichub.app.domain.scoring.TournamentCategory = com.crichub.app.domain.scoring.TournamentCategory.VILLAGE,
        playingFormat: com.crichub.app.domain.scoring.PlayingFormat = com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED,
        ballType: com.crichub.app.domain.scoring.BallType? = null,
    ): String {
        when (playingFormat) {
            com.crichub.app.domain.scoring.PlayingFormat.BOX_CRICKET -> return PRESET_TURF_BOX
            com.crichub.app.domain.scoring.PlayingFormat.FULL_FAIR_ACTION -> return PRESET_CLUB_TOURNAMENT
            com.crichub.app.domain.scoring.PlayingFormat.SHORT_TO_LONG -> return PRESET_VILLAGE_CRICKET
            com.crichub.app.domain.scoring.PlayingFormat.CUSTOM,
            com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED -> Unit
        }
        if (ballType == com.crichub.app.domain.scoring.BallType.LEATHER) {
            return PRESET_CLUB_TOURNAMENT
        }
        return when (category) {
            com.crichub.app.domain.scoring.TournamentCategory.VILLAGE -> PRESET_VILLAGE_CRICKET
            com.crichub.app.domain.scoring.TournamentCategory.TURF -> PRESET_TURF_BOX
            com.crichub.app.domain.scoring.TournamentCategory.CLUB -> PRESET_CLUB_TOURNAMENT
            com.crichub.app.domain.scoring.TournamentCategory.CORPORATE -> PRESET_CORPORATE_CUP
            com.crichub.app.domain.scoring.TournamentCategory.SCHOOL_COLLEGE -> PRESET_CRICKET_PITCH
            com.crichub.app.domain.scoring.TournamentCategory.CUSTOM -> PRESET_TOURNAMENT_TROPHY
        }
    }

    fun defaultMatchPresetUri(
        playingFormat: com.crichub.app.domain.scoring.PlayingFormat = com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED,
        ballType: com.crichub.app.domain.scoring.BallType? = null,
    ): String {
        when (playingFormat) {
            com.crichub.app.domain.scoring.PlayingFormat.BOX_CRICKET -> return PRESET_TURF_BOX
            com.crichub.app.domain.scoring.PlayingFormat.FULL_FAIR_ACTION -> return PRESET_CLUB_TOURNAMENT
            com.crichub.app.domain.scoring.PlayingFormat.SHORT_TO_LONG -> return PRESET_VILLAGE_CRICKET
            com.crichub.app.domain.scoring.PlayingFormat.CUSTOM,
            com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED -> Unit
        }
        if (ballType == com.crichub.app.domain.scoring.BallType.LEATHER) {
            return PRESET_CLUB_TOURNAMENT
        }
        return PRESET_CRICKET_PITCH
    }

    fun resolveEffectiveMatchBanner(
        matchBannerUrl: String?,
        tournamentBannerUrl: String? = null,
    ): String? = normalizeUrl(matchBannerUrl) ?: normalizeUrl(tournamentBannerUrl)

    fun resolveEffectiveTournamentBanner(
        primaryBannerUrl: String?,
        snapshotBannerUrl: String? = null,
    ): String? = normalizeUrl(primaryBannerUrl) ?: normalizeUrl(snapshotBannerUrl)

    fun isLocalUri(raw: String?): Boolean {
        val norm = normalizeUrl(raw) ?: return false
        return norm.startsWith("file://", ignoreCase = true) ||
            norm.startsWith("content://", ignoreCase = true) ||
            norm.startsWith("/")
    }

    fun isCloudinaryUrl(raw: String?): Boolean {
        val norm = normalizeUrl(raw) ?: return false
        return norm.contains("res.cloudinary.com/", ignoreCase = true) &&
            norm.contains("/image/upload/", ignoreCase = true)
    }

    fun resolveBannerDisplayUrl(
        raw: String?,
        widthPx: Int = 900,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (isPresetBanner(norm)) return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "w_${widthPx.coerceIn(120, 1600)},c_fill,q_auto,f_auto",
        )
    }

    fun resolveLogoDisplayUrl(
        raw: String?,
        sizePx: Int = 200,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (isPresetBanner(norm)) return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "w_${sizePx.coerceIn(64, 512)},h_${sizePx.coerceIn(64, 512)},c_fill,q_auto,f_auto",
        )
    }

    fun resolveFullPreviewUrl(
        raw: String?,
        context: Context? = null,
    ): String? {
        val norm = normalizeUrl(raw) ?: return null
        if (isPresetBanner(norm)) return null
        if (!isRenderableLocalOrRemote(norm, context)) return null
        return applyCloudinaryTransform(
            normalizedUrl = norm,
            transform = "c_limit,w_1440,q_auto,f_auto",
        )
    }

    fun isRenderableLocalOrRemote(
        normalizedOrRaw: String?,
        context: Context? = null,
    ): Boolean {
        val norm = normalizeUrl(normalizedOrRaw) ?: return false
        return when {
            norm.startsWith("https://", ignoreCase = true) ||
                norm.startsWith("http://", ignoreCase = true) -> true
            norm.startsWith("file://", ignoreCase = true) -> {
                val path = runCatching { Uri.parse(norm).path }.getOrNull() ?: norm.removePrefix("file://")
                val file = File(path)
                file.exists() && file.length() > 0L
            }
            norm.startsWith("/") -> {
                val file = File(norm)
                file.exists() && file.length() > 0L
            }
            norm.startsWith("content://", ignoreCase = true) -> {
                if (context == null) return true
                runCatching {
                    context.contentResolver.openFileDescriptor(Uri.parse(norm), "r")?.use { true } ?: false
                }.getOrDefault(false)
            }
            else -> false
        }
    }

    private fun applyCloudinaryTransform(
        normalizedUrl: String,
        transform: String,
    ): String {
        val marker = "/image/upload/"
        val idx = normalizedUrl.indexOf(marker, ignoreCase = true)
        if (idx < 0) return normalizedUrl
        val prefix = normalizedUrl.substring(0, idx + marker.length)
        val suffix = normalizedUrl.substring(idx + marker.length).trimStart('/')
        if (suffix.isBlank()) return normalizedUrl

        val firstSeg = suffix.substringBefore('/')
        val alreadyHasTransform = firstSeg.contains(",") ||
            firstSeg.startsWith("w_") ||
            firstSeg.startsWith("h_") ||
            firstSeg.startsWith("c_") ||
            firstSeg.startsWith("q_") ||
            firstSeg.startsWith("f_")
        if (alreadyHasTransform) return normalizedUrl

        return "$prefix$transform/$suffix"
    }
}

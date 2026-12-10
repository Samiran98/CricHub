package com.crichub.app.core.notifications

import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.PlayingFormat

data class NearbyTournamentMatchCandidate(
    val tournamentId: String,
    val name: String,
    val cityRegion: String,
    val venue: String?,
    val latitude: Double?,
    val longitude: Double?,
    val ballType: BallType,
    val playingFormat: PlayingFormat,
    val status: String,
    val visibility: String,
    val registrationOpen: Boolean,
    val cancelled: Boolean,
    val archived: Boolean = false,
)

data class NearbyMatchEvaluation(
    val matched: Boolean,
    val distanceKm: Double? = null,
    val locationUnavailable: Boolean = false,
)

object NearbyTournamentMatcher {

    fun evaluate(
        candidate: NearbyTournamentMatchCandidate,
        preferences: NotificationPreferences,
        userLatitude: Double?,
        userLongitude: Double?,
    ): NearbyMatchEvaluation {
        if (!preferences.nearbyTournamentsEnabled) {
            return NearbyMatchEvaluation(matched = false)
        }
        if (candidate.visibility != "PUBLIC" ||
            candidate.status == "DRAFT" ||
            candidate.status == "COMPLETED" ||
            candidate.cancelled ||
            candidate.archived
        ) {
            return NearbyMatchEvaluation(matched = false)
        }

        // Distance-based matching requires a valid user location (last permitted fix).
        if (userLatitude == null || userLongitude == null) {
            return NearbyMatchEvaluation(matched = false, locationUnavailable = true)
        }

        val prefFormat = preferences.preferredFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
        if (prefFormat != null && candidate.playingFormat != prefFormat) {
            return NearbyMatchEvaluation(matched = false)
        }

        val prefBall = preferences.preferredBallType
        if (prefBall != null && candidate.ballType != prefBall) {
            return NearbyMatchEvaluation(matched = false)
        }

        val coords = resolveCandidateCoordinates(candidate) ?: return NearbyMatchEvaluation(matched = false)
        val distanceKm = TournamentDistanceHelper.distanceKm(
            lat1 = userLatitude,
            lon1 = userLongitude,
            lat2 = coords.first,
            lon2 = coords.second,
        )

        return if (distanceKm <= preferences.nearbyDistanceKm.toDouble()) {
            NearbyMatchEvaluation(matched = true, distanceKm = distanceKm)
        } else {
            NearbyMatchEvaluation(matched = false, distanceKm = distanceKm)
        }
    }

    private fun resolveCandidateCoordinates(candidate: NearbyTournamentMatchCandidate): Pair<Double, Double>? {
        val lat = candidate.latitude
        val lon = candidate.longitude
        if (lat != null && lon != null) return lat to lon
        return TournamentDistanceHelper.knownCoordinatesForPlace(candidate.cityRegion)
            ?: TournamentDistanceHelper.knownCoordinatesForPlace(candidate.venue)
    }
}

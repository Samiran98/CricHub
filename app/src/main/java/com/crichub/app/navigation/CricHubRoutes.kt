package com.crichub.app.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object LanguageSelectionRoute

@Serializable
data object OnboardingRoute

@Serializable
data object AuthRoute

@Serializable
data object MainTabsRoute

@Serializable
data object MatchTypePickerRoute

@Serializable
data object QuickMatchRoute

@Serializable
data object StandardMatchRoute

@Serializable
data object TeamsRoute

@Serializable
data class LiveScoringRoute(val matchId: String)

@Serializable
data class SpectatorMatchRoute(val matchId: String)

@Serializable
data class MatchResultRoute(val matchId: String)

@Serializable
data class CreateTournamentRoute(val editTournamentId: String? = null)

@Serializable
data class PublicTournamentDetailRoute(
    val tournamentId: String,
    val initialSection: String = "OVERVIEW",
)

@Serializable
data class TournamentDetailRoute(
    val tournamentId: String,
    val initialTab: String = "OVERVIEW",
    val justPublished: Boolean = false,
)

@Serializable
data class TournamentPosterStudioRoute(
    val tournamentId: String,
    val mode: String = "ANNOUNCEMENT",
)

@Serializable
data class TeamDetailRoute(
    val teamId: String,
    val initialTab: String = "OVERVIEW",
)

@Serializable
data class PlayerProfileRoute(val playerId: String)

@Serializable
data object NotificationsRoute

@Serializable
data object NotificationSettingsRoute

@Serializable
data object ProfileRoute


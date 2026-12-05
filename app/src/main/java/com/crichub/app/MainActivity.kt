package com.crichub.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.crichub.app.core.common.AppLanguage
import com.crichub.app.core.common.ThemeMode
import com.crichub.app.core.common.LocalizedContextWrapper
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.core.common.findActivity
import com.crichub.app.core.designsystem.CricHubBottomSheetHeader
import com.crichub.app.core.designsystem.CricHubIcons
import com.crichub.app.core.designsystem.CricHubOutlinedTextField
import com.crichub.app.core.designsystem.CricHubTopBar
import com.crichub.app.core.designsystem.DismissFocusContainer
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.network.PublicTournamentsFeedState
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.PlayerEditTarget
import com.crichub.app.domain.scoring.QuickMatchDraft
import com.crichub.app.domain.scoring.StandardMatchDraft
import com.crichub.app.feature.authentication.AuthScreen
import com.crichub.app.feature.authentication.GoogleAuthHelper
import com.crichub.app.feature.home.HomeScreen
import com.crichub.app.feature.matches.MatchTypePickerScreen
import com.crichub.app.feature.matches.MatchesListScreen
import com.crichub.app.feature.matches.QuickMatchScreen
import com.crichub.app.feature.matches.StandardMatchScreen
import com.crichub.app.feature.onboarding.OnboardingScreen
import com.crichub.app.feature.profile.ProfileSettingsScreen
import com.crichub.app.feature.scoring.LiveScoringScreen
import com.crichub.app.feature.scoring.MatchResultScreen
import com.crichub.app.feature.spectator.SpectatorMatchScreen
import com.crichub.app.feature.splash.SplashScreen
import com.crichub.app.feature.teams.TeamDetailScreen
import com.crichub.app.feature.teams.TeamsScreen
import com.crichub.app.feature.tournaments.CreateTournamentWizardScreen
import com.crichub.app.feature.tournaments.PublicTournamentDetailScreen
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.feature.tournaments.TournamentPosterStudioScreen
import com.crichub.app.feature.tournaments.TournamentsScreen
import com.crichub.app.navigation.AuthRoute
import com.crichub.app.navigation.CreateTournamentRoute
import com.crichub.app.navigation.LiveScoringRoute
import com.crichub.app.navigation.MainTabsRoute
import com.crichub.app.navigation.MatchResultRoute
import com.crichub.app.navigation.MatchTypePickerRoute
import com.crichub.app.navigation.OnboardingRoute
import com.crichub.app.navigation.PlayerProfileRoute
import com.crichub.app.navigation.PublicTournamentDetailRoute
import com.crichub.app.navigation.QuickMatchRoute
import com.crichub.app.navigation.SpectatorMatchRoute
import com.crichub.app.navigation.SplashRoute
import com.crichub.app.navigation.StandardMatchRoute
import com.crichub.app.navigation.TeamDetailRoute
import com.crichub.app.navigation.TeamsRoute
import com.crichub.app.navigation.TournamentDetailRoute
import com.crichub.app.navigation.TournamentPosterStudioRoute
import com.crichub.app.ui.theme.CricHubTheme
import com.crichub.app.ui.theme.CricHubThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as CricHubApplication).container

        setContent {
            val prefs by appContainer.preferences.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val authFlow = remember { authStateFlow() }
            val currentUser by authFlow.collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )

            val darkTheme = when (prefs?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val language = prefs?.language ?: AppLanguage.ENGLISH
            val localizedContext = rememberLocalizedContext(this, language)

            val activity = this@MainActivity
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalActivityResultRegistryOwner provides activity,
            ) {
                CricHubTheme(darkTheme = darkTheme) {
                    DismissFocusContainer(modifier = Modifier.fillMaxSize()) {
                        if (prefs == null) {
                            SplashScreen(
                                reducedMotion = false,
                                onAnimationFinished = {},
                            )
                        } else {
                            CricHubRootApp(
                                container = appContainer,
                                preferences = prefs!!,
                                currentUser = currentUser,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val auth = Firebase.auth
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    trySend(auth.currentUser)
    awaitClose { auth.removeAuthStateListener(listener) }
}

@Composable
private fun rememberLocalizedContext(baseContext: Context, language: AppLanguage): Context {
    return remember(baseContext, language) {
        val locale = Locale.forLanguageTag(language.code)
        Locale.setDefault(locale)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
        }
        val localized = baseContext.createConfigurationContext(config)
        LocalizedContextWrapper(activityContext = baseContext, localizedContext = localized)
    }
}

@Composable
private fun CricHubRootApp(
    container: com.crichub.app.core.common.AppContainer,
    preferences: UserPreferences,
    currentUser: FirebaseUser?,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    val authUid = currentUser?.uid
    val isGuest = currentUser == null
    val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Guest Scorer"

    val matchesFlow = remember(container.repository) { container.repository.observeAllMatchesWithScores() }
    val teamsFlow = remember(container.repository) { container.repository.observeAllTeams() }
    val tournamentsFlow = remember(container.repository) { container.repository.observeAllTournaments() }
    val connectivityFlow = remember(container.repository) { container.repository.observeConnectivity() }

    val matches by matchesFlow.collectAsStateWithLifecycle(emptyList())
    val teams by teamsFlow.collectAsStateWithLifecycle(emptyList())
    val tournaments by tournamentsFlow.collectAsStateWithLifecycle(emptyList())
    val pendingSyncCount by container.repository.pendingSyncCount.collectAsStateWithLifecycle(0)

    val isOnline by connectivityFlow.collectAsStateWithLifecycle(container.repository.isOnline())

    val publicLiveMatchesFlow = remember(container.repository, authUid) {
        container.repository.observePublicLiveMatches()
    }
    val publicLiveMatches by publicLiveMatchesFlow.collectAsStateWithLifecycle(emptyList<FirestoreMatch>())

    var publicPageLimit by rememberSaveable { mutableIntStateOf(20) }
    val publicTournamentsFeedFlow = remember(container.repository, authUid, publicPageLimit) {
        container.repository.observePublicTournamentsFeed(publicPageLimit)
    }
    val publicTournamentsFeed by publicTournamentsFeedFlow
        .collectAsStateWithLifecycle(PublicTournamentsFeedState(isLoading = authUid != null))

    val deletedTournamentIds by container.repository.deletedTournaments.collectAsStateWithLifecycle(emptySet())
    var cachedPublicTournaments by remember(authUid) { mutableStateOf<List<FirestoreTournament>>(emptyList()) }
    var refreshedPublicTournaments by remember(authUid) { mutableStateOf<List<FirestoreTournament>?>(null) }
    var refreshPublicError by remember(authUid) { mutableStateOf<String?>(null) }
    LaunchedEffect(publicTournamentsFeed) {
        if (!publicTournamentsFeed.isLoading) {
            cachedPublicTournaments = publicTournamentsFeed.items
            refreshedPublicTournaments = null
            refreshPublicError = null
        }
    }
    val rawPublicTournaments = refreshedPublicTournaments ?: if (publicTournamentsFeed.isLoading && cachedPublicTournaments.isNotEmpty()) {
        cachedPublicTournaments
    } else {
        publicTournamentsFeed.items
    }
    val publicTournaments = remember(rawPublicTournaments, deletedTournamentIds) {
        if (deletedTournamentIds.isEmpty()) rawPublicTournaments
        else rawPublicTournaments.filterNot { it.id in deletedTournamentIds }
    }

    // Silent auto sign-in attempt on launch when user isn't explicitly in Guest mode
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null && !preferences.isGuestMode) {
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    scope.launch {
                        val u = Firebase.auth.currentUser
                        if (u != null) {
                            container.preferences.setOnboardingCompleted(true)
                            container.preferences.setGuestMode(false)
                            container.repository.syncUserProfile(
                                displayName = u.displayName ?: "CricHub Player",
                                region = preferences.region,
                                preferredLanguage = preferences.language.code,
                                photoUrl = u.photoUrl?.toString(),
                            )
                            container.repository.triggerSyncNow()
                        }
                    }
                },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    // Redirect to AuthRoute if unauthenticated and guest mode is disabled
    LaunchedEffect(currentUser, preferences.isGuestMode) {
        if (currentUser == null && !preferences.isGuestMode && preferences.onboardingCompleted) {
            val currentRoute = navController.currentBackStackEntry?.destination?.route
            if (currentRoute != null &&
                !currentRoute.contains("AuthRoute") &&
                !currentRoute.contains("SplashRoute") &&
                !currentRoute.contains("OnboardingRoute")) {
                navController.navigate(AuthRoute) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = SplashRoute,
        enterTransition = {
            if (preferences.reducedMotion) {
                EnterTransition.None
            } else {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth },
                    animationSpec = tween(300)
                ) + fadeIn(animationSpec = tween(300))
            }
        },
        exitTransition = {
            if (preferences.reducedMotion) {
                ExitTransition.None
            } else {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> -fullWidth / 3 },
                    animationSpec = tween(300)
                ) + fadeOut(animationSpec = tween(300))
            }
        },
        popEnterTransition = {
            if (preferences.reducedMotion) {
                EnterTransition.None
            } else {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth / 3 },
                    animationSpec = tween(300)
                ) + fadeIn(animationSpec = tween(300))
            }
        },
        popExitTransition = {
            if (preferences.reducedMotion) {
                ExitTransition.None
            } else {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth },
                    animationSpec = tween(300)
                ) + fadeOut(animationSpec = tween(300))
            }
        },
    ) {
        composable<SplashRoute> {
            SplashScreen(
                reducedMotion = preferences.reducedMotion,
                onAnimationFinished = {
                    val dest: Any = when {
                        !preferences.onboardingCompleted -> OnboardingRoute
                        Firebase.auth.currentUser != null || preferences.isGuestMode -> MainTabsRoute
                        else -> AuthRoute
                    }
                    navController.navigate(dest) {
                        popUpTo(SplashRoute) { inclusive = true }
                    }
                },
            )
        }

        composable<OnboardingRoute> {
            OnboardingScreen(
                onFinished = {
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        val dest: Any = if (Firebase.auth.currentUser != null || preferences.isGuestMode) {
                            MainTabsRoute
                        } else {
                            AuthRoute
                        }
                        navController.navigate(dest) {
                            popUpTo(OnboardingRoute) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable<AuthRoute> {
            LaunchedEffect(Unit) {
                container.preferences.setOnboardingCompleted(true)
            }
            AuthScreen(
                selectedLanguage = preferences.language,
                onLanguageSelected = { lang ->
                    scope.launch { container.preferences.setLanguage(lang) }
                },
                onAuthSuccess = {
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        container.preferences.setGuestMode(false)
                        val u = Firebase.auth.currentUser
                        if (u != null) {
                            container.repository.syncUserProfile(
                                displayName = u.displayName ?: "CricHub Player",
                                region = preferences.region,
                                preferredLanguage = preferences.language.code,
                                photoUrl = u.photoUrl?.toString(),
                            )
                            container.repository.triggerSyncNow()
                        }
                        navController.navigate(MainTabsRoute) {
                            popUpTo(AuthRoute) { inclusive = true }
                        }
                    }
                },
                onContinueAsGuest = {
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        container.preferences.setGuestMode(true)
                        navController.navigate(MainTabsRoute) {
                            popUpTo(AuthRoute) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable<MainTabsRoute> {
            MainTabsShell(
                authUid = authUid,
                displayName = displayName,
                email = currentUser?.email,
                photoUrl = currentUser?.photoUrl?.toString(),
                isGuest = isGuest,
                preferences = preferences,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                teams = teams,
                tournaments = tournaments,
                publicLiveMatches = publicLiveMatches,
                isOnline = isOnline,
                publicTournaments = publicTournaments,
                isPublicTournamentsLoading = publicTournamentsFeed.isLoading,
                publicTournamentsError = refreshPublicError ?: publicTournamentsFeed.errorMessage,
                hasMorePublicTournaments = publicTournamentsFeed.hasMore,
                resolveSyncState = { stateName ->
                    container.repository.resolveSyncVisualState(stateName, pendingSyncCount)
                },
                onUpdateRegion = { region ->
                    scope.launch {
                        container.preferences.setRegion(region)
                        if (currentUser != null) {
                            container.repository.syncUserProfile(displayName, region, preferences.language.code, currentUser.photoUrl?.toString())
                        }
                    }
                },
                onUpdateLocation = { lat, lon, region ->
                    scope.launch {
                        container.preferences.setRegionWithCoordinates(region, lat, lon)
                        if (currentUser != null) {
                            container.repository.syncUserProfile(displayName, region, preferences.language.code, currentUser.photoUrl?.toString(), lat, lon)
                        }
                    }
                },
                onUpdateTournamentLocation = { region, lat, lon ->
                    scope.launch {
                        container.preferences.setRegionWithCoordinates(region, lat, lon)
                        if (currentUser != null) {
                            container.repository.syncUserProfile(displayName, region, preferences.language.code, currentUser.photoUrl?.toString(), lat, lon)
                        }
                    }
                },
                onRefreshPublicTournaments = {
                    val result = container.repository.refreshPublicTournaments(publicPageLimit)
                    result.fold(
                        onSuccess = { list ->
                            refreshedPublicTournaments = list
                            refreshPublicError = null
                        },
                        onFailure = { err ->
                            refreshPublicError = err.localizedMessage ?: "Unable to refresh tournaments"
                        },
                    )
                },
                onLoadMorePublicTournaments = {
                    publicPageLimit = (publicPageLimit + 15).coerceAtMost(100)
                },
                onUpdateLanguage = { lang ->
                    container.preferences.setLanguage(lang)
                    if (currentUser != null) {
                        container.repository.syncUserProfile(displayName, preferences.region, lang.code, currentUser.photoUrl?.toString())
                    }
                },
                onUpdateTheme = { mode -> container.preferences.setThemeMode(mode) },
                onUpdateReducedMotion = { enabled -> container.preferences.setReducedMotion(enabled) },
                onSyncNow = { container.repository.triggerSyncNow() },
                onStartMatchFlow = { navController.navigate(MatchTypePickerRoute) },
                onQuickMatch = { navController.navigate(QuickMatchRoute) },
                onStandardMatch = { navController.navigate(StandardMatchRoute) },
                onCreateTournament = { navController.navigate(CreateTournamentRoute()) },
                onContinueTournamentDraft = { navController.navigate(CreateTournamentRoute()) },
                onContinueSavedTournamentDraft = { tId -> navController.navigate(CreateTournamentRoute(editTournamentId = tId)) },
                onDiscardLocalTournamentDraft = {
                    scope.launch { container.preferences.setTournamentDraftJson(null) }
                },
                onOpenTeams = { navController.navigate(TeamsRoute) },
                onReplayWelcome = {
                    navController.navigate(OnboardingRoute)
                },
                onResumeScoring = { matchId -> navController.navigate(LiveScoringRoute(matchId)) },
                onOpenSpectator = { matchId -> navController.navigate(SpectatorMatchRoute(matchId)) },
                onOpenMatchResult = { matchId -> navController.navigate(MatchResultRoute(matchId)) },
                onOpenTournament = { tId ->
                    val localMatch = tournaments.firstOrNull { it.entity.id == tId }
                    val remoteMatch = publicTournaments.firstOrNull { it.id == tId }
                    val isOwner = when {
                        localMatch != null -> authUid == null ||
                            localMatch.entity.ownerUid == null ||
                            localMatch.entity.ownerUid == authUid ||
                            authUid in localMatch.config.organizer.coOrganizerUids
                        remoteMatch != null -> authUid != null && remoteMatch.userId == authUid
                        else -> false
                    }
                    if (isOwner) {
                        navController.navigate(TournamentDetailRoute(tId))
                    } else {
                        navController.navigate(PublicTournamentDetailRoute(tId))
                    }
                },
                onOpenOrganizerDashboard = { tId -> navController.navigate(TournamentDetailRoute(tId)) },
                onOpenOrganizerSection = { tId, initialTab ->
                    navController.navigate(TournamentDetailRoute(tournamentId = tId, initialTab = initialTab))
                },
                onToggleTournamentBookmark = { tId ->
                    scope.launch { container.preferences.toggleSavedTournamentId(tId) }
                },
                onOpenAuthUpgrade = { navController.navigate(AuthRoute) },
                onSignedInFromProfile = {
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        container.preferences.setGuestMode(false)
                        val u = Firebase.auth.currentUser
                        if (u != null) {
                            container.repository.syncUserProfile(
                                u.displayName ?: "CricHub Player",
                                preferences.region,
                                preferences.language.code,
                                u.photoUrl?.toString(),
                            )
                            container.repository.triggerSyncNow()
                        }
                    }
                },
                onSignedOut = {
                    scope.launch {
                        container.preferences.setOnboardingCompleted(true)
                        container.preferences.setGuestMode(false)
                        navController.navigate(AuthRoute) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                },
                onOpenPlayerProfile = { pid -> navController.navigate(PlayerProfileRoute(pid)) },
            )
        }

        composable<MatchTypePickerRoute> {
            MatchTypePickerScreen(
                onBack = { navController.popBackStack() },
                onQuickMatch = {
                    navController.navigate(QuickMatchRoute) {
                        popUpTo(MatchTypePickerRoute) { inclusive = true }
                    }
                },
                onStandardMatch = {
                    navController.navigate(StandardMatchRoute) {
                        popUpTo(MatchTypePickerRoute) { inclusive = true }
                    }
                },
            )
        }

        composable<QuickMatchRoute> {
            val initialDraft = remember {
                preferences.quickMatchDraftJson?.let { raw ->
                    runCatching { CricHubJson.json.decodeFromString(QuickMatchDraft.serializer(), raw) }.getOrNull()
                }
            }
            QuickMatchScreen(
                savedTeams = teams,
                recentTeamIds = preferences.recentTeamIds,
                isOffline = !container.repository.isOnline(),
                initialDraft = initialDraft,
                preferredPlayingFormat = preferences.lastPlayingFormat,
                onSaveDraft = { draft ->
                    scope.launch {
                        container.preferences.setQuickMatchDraftJson(
                            draft?.let { CricHubJson.json.encodeToString(QuickMatchDraft.serializer(), it) }
                        )
                    }
                },
                onRecordRecentTeam = { teamId ->
                    container.preferences.recordRecentTeamIds(teamId)
                },
                onSaveNewTeam = { slot, squad ->
                    container.repository.saveInlineTeamToLibrary(slot, squad, slot.city.ifBlank { preferences.region })
                },
                onBack = { navController.popBackStack() },
                onCreateAndScore = { title, teamA, teamB, teamAId, teamBId, squadA, squadB, teamAPlayers, teamBPlayers, overs, playersPerTeam, ballType, venue, tossWinner, tossDecision, battingFirst, rules, playingFormat, playingConditions, striker, nonStriker, bowler ->
                    val id = container.repository.createMatch(
                        title = title,
                        matchType = com.crichub.app.domain.scoring.MatchType.QUICK,
                        ballType = ballType,
                        overs = overs,
                        playersPerTeam = playersPerTeam,
                        venue = venue,
                        teamAName = teamA,
                        teamBName = teamB,
                        teamAId = teamAId,
                        teamBId = teamBId,
                        teamASquad = squadA,
                        teamBSquad = squadB,
                        teamAPlayers = teamAPlayers,
                        teamBPlayers = teamBPlayers,
                        tossWinner = tossWinner,
                        tossDecision = tossDecision,
                        battingFirstTeam = battingFirst,
                        startImmediately = true,
                        rules = rules,
                        initialStriker = striker,
                        initialNonStriker = nonStriker,
                        initialBowler = bowler,
                        allowTeamNameFallback = false,
                        playingFormat = playingFormat,
                        playingConditions = playingConditions,
                    )
                    container.preferences.setLastPlayingFormat(playingFormat)
                    container.preferences.recordRecentTeamIds(
                        *listOfNotNull(teamAId, teamBId).toTypedArray()
                    )
                    container.preferences.setActiveUnfinishedMatchId(id)
                    id
                },
                onNavigateToScoring = { matchId ->
                    navController.navigate(LiveScoringRoute(matchId)) {
                        popUpTo(QuickMatchRoute) { inclusive = true }
                    }
                },
            )
        }

        composable<StandardMatchRoute> {
            val initialDraft = remember {
                preferences.standardMatchDraftJson?.let { raw ->
                    runCatching { CricHubJson.json.decodeFromString(StandardMatchDraft.serializer(), raw) }.getOrNull()
                }
            }
            StandardMatchScreen(
                savedTeams = teams,
                cloudinaryMedia = container.cloudinaryMedia,
                recentTeamIds = preferences.recentTeamIds,
                isOffline = !container.repository.isOnline(),
                initialDraft = initialDraft,
                preferredPlayingFormat = preferences.lastPlayingFormat,
                onSaveDraft = { draft ->
                    scope.launch {
                        container.preferences.setStandardMatchDraftJson(
                            draft?.let { CricHubJson.json.encodeToString(StandardMatchDraft.serializer(), it) }
                        )
                    }
                },
                onRecordRecentTeam = { teamId ->
                    container.preferences.recordRecentTeamIds(teamId)
                },
                onSaveNewTeam = { slot, squad ->
                    container.repository.saveInlineTeamToLibrary(slot, squad, slot.city.ifBlank { preferences.region })
                },
                onBack = { navController.popBackStack() },
                onCreateStandardMatch = { title, matchType, ballType, overs, playersPerTeam, venue, scheduledTime, bannerUrl, teamA, teamB, teamAId, teamBId, squadA, squadB, teamAPlayers, teamBPlayers, tossWinner, tossDecision, battingFirst, startNow, rules, playingFormat, playingConditions, striker, nonStriker, bowler ->
                    val id = container.repository.createMatch(
                        title = title,
                        matchType = matchType,
                        ballType = ballType,
                        overs = overs,
                        playersPerTeam = playersPerTeam,
                        venue = venue,
                        scheduledTimeLabel = scheduledTime,
                        bannerUrl = bannerUrl,
                        teamAName = teamA,
                        teamBName = teamB,
                        teamAId = teamAId,
                        teamBId = teamBId,
                        teamASquad = squadA,
                        teamBSquad = squadB,
                        teamAPlayers = teamAPlayers,
                        teamBPlayers = teamBPlayers,
                        tossWinner = tossWinner,
                        tossDecision = tossDecision,
                        battingFirstTeam = battingFirst,
                        startImmediately = startNow,
                        rules = rules,
                        initialStriker = striker,
                        initialNonStriker = nonStriker,
                        initialBowler = bowler,
                        allowTeamNameFallback = false,
                        playingFormat = playingFormat,
                        playingConditions = playingConditions,
                    )
                    container.preferences.setLastPlayingFormat(playingFormat)
                    container.preferences.recordRecentTeamIds(
                        *listOfNotNull(teamAId, teamBId).toTypedArray()
                    )
                    if (startNow) container.preferences.setActiveUnfinishedMatchId(id)
                    id
                },
                onNavigateToScoring = { matchId ->
                    navController.navigate(LiveScoringRoute(matchId)) {
                        popUpTo(StandardMatchRoute) { inclusive = true }
                    }
                },
                onMatchScheduled = { navController.popBackStack() },
            )
        }

        composable<TeamsRoute> {
            TeamsScreen(
                defaultRegion = preferences.region,
                teams = teams,
                onBack = { navController.popBackStack() },
                onSaveTeam = { id, name, shortName, city, captain, logo, players ->
                    container.repository.saveTeam(id, name, shortName, city, captain, logo, players)
                },
                onOpenTeamDetail = { teamId -> navController.navigate(TeamDetailRoute(teamId)) },
            )
        }

        composable<LiveScoringRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<LiveScoringRoute>()
            val overview by container.repository.observeMatchScoreState(route.matchId)
                .collectAsStateWithLifecycle(null)
            val matchPlayers by container.repository.observeMatchPlayers(route.matchId)
                .collectAsStateWithLifecycle(emptyList())

            if (overview == null) {
                LoadingScaffold(title = "Loading Match", onBack = { navController.popBackStack() })
            } else {
                val item = overview!!
                val isOrganizer = item.entity.ownerUid == null || item.entity.ownerUid == authUid
                if (!isOrganizer) {
                    SpectatorMatchScreen(
                        overview = item,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    val syncVisual = container.repository.resolveSyncVisualState(item.entity.syncState, pendingSyncCount)
                    LiveScoringScreen(
                        overview = item,
                        syncVisualState = syncVisual,
                        pendingSyncCount = pendingSyncCount,
                        onBack = { navController.popBackStack() },
                        onRecordDelivery = { inn, bat, nonBat, bowl, runs, extraType, extraRuns, wk, dismissed, fielder, mBat, mNonBat, mBowl ->
                            container.repository.recordDelivery(
                                matchId = route.matchId,
                                inningsNumber = inn,
                                batterName = bat,
                                nonStrikerName = nonBat,
                                bowlerName = bowl,
                                runsOffBat = runs,
                                extraType = extraType,
                                extraRuns = extraRuns,
                                wicketKind = wk,
                                dismissedBatterName = dismissed,
                                fielderName = fielder,
                                manualStrikerAfter = mBat,
                                manualNonStrikerAfter = mNonBat,
                                manualBowlerAfter = mBowl,
                            )
                        },
                        onUndo = { container.repository.undoLastDelivery(route.matchId) },
                        onSwapStrike = { container.repository.swapStrike(route.matchId) },
                        onUpdateParticipants = { inn, s, ns, b, teamToAdd, playerToAdd ->
                            container.repository.updateMatchParticipants(route.matchId, inn, s, ns, b, teamToAdd, playerToAdd)
                        },
                        onRenamePlayer = { oldName, newName ->
                            container.repository.renamePlayer(route.matchId, oldName, newName)
                        },
                        onDeclareInnings = { innNo -> container.repository.declareOrEndInnings(route.matchId, innNo) },
                        onUpdateStatus = { newStatus -> container.repository.updateMatchStatus(route.matchId, newStatus) },
                        onToggleVisibility = { container.repository.toggleMatchVisibility(route.matchId) },
                        onOpenSpectator = { navController.navigate(SpectatorMatchRoute(route.matchId)) },
                        onOpenResult = {
                            navController.navigate(MatchResultRoute(route.matchId)) {
                                popUpTo(LiveScoringRoute(route.matchId)) { inclusive = true }
                            }
                        },
                        matchPlayers = matchPlayers,
                        onRenameMatchPlayer = { mpId, newName ->
                            container.repository.renameMatchPlayer(route.matchId, mpId, newName)
                        },
                        onLinkMatchPlayer = { mpId, profileId ->
                            val res = container.repository.linkMatchPlayerToPermanentProfile(route.matchId, mpId, profileId)
                            if (res.isFailure) {
                                android.widget.Toast.makeText(
                                    navController.context,
                                    res.exceptionOrNull()?.message ?: "Could not link player.",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onPromoteMatchPlayer = { mpId ->
                            container.repository.promoteMatchPlayerToPermanentProfile(route.matchId, mpId)
                        },
                        onSearchProfiles = { q -> container.repository.searchPlayerProfiles(q) },
                        onRecordDeliveryWithIds = { inn, bat, batMpId, nonBat, nonBatMpId, bowl, bowlMpId, runs, extraType, extraRuns, wk, dismissed, dismissedMpId, fielder, fielderMpId, mBat, mBatMpId, mNonBat, mNonBatMpId, mBowl, mBowlMpId ->
                            container.repository.recordDelivery(
                                matchId = route.matchId,
                                inningsNumber = inn,
                                batterName = bat,
                                nonStrikerName = nonBat,
                                bowlerName = bowl,
                                runsOffBat = runs,
                                extraType = extraType,
                                extraRuns = extraRuns,
                                wicketKind = wk,
                                dismissedBatterName = dismissed,
                                fielderName = fielder,
                                manualStrikerAfter = mBat,
                                manualNonStrikerAfter = mNonBat,
                                manualBowlerAfter = mBowl,
                                batterMatchPlayerId = batMpId,
                                nonStrikerMatchPlayerId = nonBatMpId,
                                bowlerMatchPlayerId = bowlMpId,
                                dismissedMatchPlayerId = dismissedMpId,
                                fielderMatchPlayerId = fielderMpId,
                                manualStrikerAfterMatchPlayerId = mBatMpId,
                                manualNonStrikerAfterMatchPlayerId = mNonBatMpId,
                                manualBowlerAfterMatchPlayerId = mBowlMpId,
                            )
                        },
                        onUpdateParticipantsWithIds = { inn, s, sMpId, ns, nsMpId, b, bMpId, teamToAdd, playerToAdd ->
                            container.repository.updateMatchParticipants(
                                matchId = route.matchId,
                                inningsNumber = inn,
                                striker = s,
                                nonStriker = ns,
                                bowler = b,
                                addPlayerToTeam = teamToAdd,
                                newPlayerName = playerToAdd,
                                strikerMatchPlayerId = sMpId,
                                nonStrikerMatchPlayerId = nsMpId,
                                bowlerMatchPlayerId = bMpId,
                            )
                        },
                        onUpdateMatchPlayerName = { mpId, newName ->
                            container.repository.updatePlayerName(
                                target = PlayerEditTarget.MatchParticipant(matchId = route.matchId, matchPlayerId = mpId),
                                newName = newName,
                            ).map { it.newDisplayName }
                        },
                        onReplaceMatchPlayer = { mpId, repName, role, teamPlayerId, permPlayerId, innNo ->
                            container.repository.replaceMatchPlayer(
                                matchId = route.matchId,
                                matchPlayerId = mpId,
                                replacementName = repName,
                                role = role,
                                replacementTeamPlayerId = teamPlayerId,
                                replacementPermanentPlayerId = permPlayerId,
                                inningsNumber = innNo,
                            ).map { Unit }
                        },
                        onLinkMatchPlayerResult = { mpId, profileId ->
                            container.repository.linkMatchPlayerToPermanentProfile(route.matchId, mpId, profileId)
                                .map { Unit }
                        },
                        onPromoteMatchPlayerResult = { mpId ->
                            container.repository.promoteMatchPlayerToPermanentProfile(route.matchId, mpId)
                                .map { Unit }
                        },
                    )
                }
            }
        }

        composable<SpectatorMatchRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SpectatorMatchRoute>()
            val overviewFlow = remember(container.repository, authUid, route.matchId) {
                container.repository.observeSpectatorMatch(route.matchId)
            }
            val overview by overviewFlow.collectAsStateWithLifecycle(null)

            if (overview == null) {
                LoadingScaffold(title = "Match Center", onBack = { navController.popBackStack() })
            } else {
                SpectatorMatchScreen(
                    overview = overview!!,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable<MatchResultRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<MatchResultRoute>()
            val overview by container.repository.observeMatchScoreState(route.matchId)
                .collectAsStateWithLifecycle(null)
            val matchPlayers by container.repository.observeMatchPlayers(route.matchId)
                .collectAsStateWithLifecycle(emptyList())

            if (overview == null) {
                LoadingScaffold(title = "Match Result", onBack = { navController.popBackStack() })
            } else {
                MatchResultScreen(
                    overview = overview!!,
                    onBack = { navController.popBackStack() },
                    onOverridePlayerOfMatch = { pom ->
                        container.repository.overridePlayerOfMatch(route.matchId, pom)
                    },
                    onOverridePlayerOfMatchWithIds = { pom, mpId, permId ->
                        container.repository.overridePlayerOfMatch(
                            matchId = route.matchId,
                            playerName = pom,
                            playerMatchPlayerId = mpId,
                            permanentPlayerId = permId,
                        )
                    },
                    matchPlayers = matchPlayers,
                    onUpdateMatchPlayerName = { mpId, newName ->
                        container.repository.updatePlayerName(
                            target = PlayerEditTarget.MatchParticipant(matchId = route.matchId, matchPlayerId = mpId),
                            newName = newName,
                        ).map { it.newDisplayName }
                    },
                    onLinkMatchPlayerResult = { mpId, profileId ->
                        container.repository.linkMatchPlayerToPermanentProfile(route.matchId, mpId, profileId)
                            .map { Unit }
                    },
                    onPromoteMatchPlayerResult = { mpId ->
                        container.repository.promoteMatchPlayerToPermanentProfile(route.matchId, mpId)
                            .map { Unit }
                    },
                    onSearchProfiles = { q -> container.repository.searchPlayerProfiles(q) },
                )
            }
        }

        composable<PlayerProfileRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<PlayerProfileRoute>()
            var selectedProfileIdOverride by remember(route.playerId) { mutableStateOf<String?>(null) }
            var selectedFormat by remember { mutableStateOf(com.crichub.app.domain.scoring.StatsFormatFilter.ALL) }
            var selectedTeamFilter by remember { mutableStateOf<String?>(null) }

            val profileFlow = remember(container.repository, route.playerId, authUid, selectedProfileIdOverride) {
                val overrideId = selectedProfileIdOverride
                when {
                    overrideId != null -> container.repository.observePlayerProfile(overrideId)
                    route.playerId == "self" -> container.repository.observePlayerProfileByUserUid(authUid ?: "guest")
                    else -> container.repository.observePlayerProfile(route.playerId)
                }
            }
            val profile by profileFlow.collectAsStateWithLifecycle(null)

            val statsFlow = remember(container.repository, profile?.id, selectedFormat, selectedTeamFilter) {
                val pid = profile?.id
                if (pid.isNullOrBlank()) {
                    kotlinx.coroutines.flow.flowOf(null)
                } else {
                    container.repository.observePlayerCareerStats(
                        playerId = pid,
                        formatFilter = selectedFormat,
                        teamFilter = selectedTeamFilter,
                    )
                }
            }
            val stats by statsFlow.collectAsStateWithLifecycle(null)

            com.crichub.app.feature.profile.PlayerProfileScreen(
                profile = profile,
                careerStats = stats,
                defaultUserName = displayName,
                selectedFormat = selectedFormat,
                selectedTeamFilter = selectedTeamFilter,
                onFilterChange = { fmt, team ->
                    selectedFormat = fmt
                    selectedTeamFilter = team
                },
                onBack = { navController.popBackStack() },
                onSaveProfile = { existingId, fullName, nick, city, role, batStyle, bowlArm, bowlStyle, format ->
                    val saved = container.repository.createOrUpdatePlayerProfile(
                        existingId = existingId,
                        userUid = authUid ?: "guest",
                        fullName = fullName,
                        nickname = nick,
                        city = city,
                        playingRole = role,
                        battingStyle = batStyle,
                        bowlingArm = bowlArm,
                        bowlingStyle = bowlStyle,
                        preferredFormat = format,
                    )
                    selectedProfileIdOverride = saved.id
                },
                onSearchProfiles = { q -> container.repository.searchPlayerProfiles(q) },
                onSelectExistingProfile = { chosen ->
                    selectedProfileIdOverride = chosen.id
                },
                onClaimProfile = { targetId, contact ->
                    val res = container.repository.submitPlayerClaim(targetId, contact)
                    res.onSuccess {
                        selectedProfileIdOverride = it.id
                    }
                    res
                },
                onMergeProfile = { dupPublicId ->
                    val cur = profile ?: return@PlayerProfileScreen Result.failure(IllegalStateException("Create or select a profile first."))
                    container.repository.submitPlayerMerge(cur.id, dupPublicId)
                },
                onOpenMatch = { matchId -> navController.navigate(LiveScoringRoute(matchId)) },
            )
        }

        composable<CreateTournamentRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<CreateTournamentRoute>()
            var workingTournamentId by rememberSaveable { mutableStateOf(route.editTournamentId) }
            val existingTournament by remember(workingTournamentId) {
                val idToObserve = workingTournamentId
                if (idToObserve != null) {
                    container.repository.observeTournament(idToObserve)
                } else {
                    kotlinx.coroutines.flow.flowOf(null)
                }
            }.collectAsStateWithLifecycle(null)

            if (route.editTournamentId != null && existingTournament == null) {
                LoadingScaffold(title = "Edit Tournament", onBack = { navController.popBackStack() })
            } else {
                CreateTournamentWizardScreen(
                    defaultRegion = preferences.region,
                    defaultOrganizerName = displayName,
                    savedTeams = teams,
                    recentTeamIds = preferences.recentTeamIds,
                    savedDraftJson = preferences.tournamentDraftJson,
                    existingTournament = existingTournament,
                    isInitialEditRoute = route.editTournamentId != null,
                    cloudinaryMedia = container.cloudinaryMedia,
                    onSaveDraftJson = { json -> container.preferences.setTournamentDraftJson(json) },
                    onPersistTournament = { existingId, draft, publishNow, initialTeams ->
                        val id = container.repository.createOrUpdateTournamentFromWizard(
                            existingTournamentId = existingId ?: workingTournamentId,
                            draft = draft,
                            publishImmediately = publishNow,
                            initialSelectedTeams = initialTeams,
                        )
                        if (publishNow) {
                            container.preferences.setTournamentDraftJson(null)
                        }
                        id
                    },
                    onOpenPosterStudio = { tId ->
                        workingTournamentId = tId
                        navController.navigate(TournamentPosterStudioRoute(tId))
                    },
                    onCompleted = { tId, published ->
                        if (published) {
                            val wasUnpublished = route.editTournamentId == null || existingTournament?.entity?.isDraft == true
                            navController.navigate(TournamentDetailRoute(tId, justPublished = wasUnpublished)) {
                                popUpTo(route) { inclusive = true }
                            }
                        } else {
                            navController.popBackStack()
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable<PublicTournamentDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<PublicTournamentDetailRoute>()
            val tournamentFlow = remember(container.repository, authUid, route.tournamentId) {
                container.repository.observePublicTournamentOverview(route.tournamentId)
            }
            val tournament by tournamentFlow.collectAsStateWithLifecycle(null)

            if (tournament == null) {
                LoadingScaffold(title = "Tournament", onBack = { navController.popBackStack() })
            } else {
                val overview = tournament!!
                val linkedMatches = remember(matches, route.tournamentId) {
                    matches.filter { it.entity.tournamentId == route.tournamentId }
                }
                val linkedMatchIds = remember(linkedMatches) {
                    linkedMatches.map { it.entity.id }.toSet()
                }
                val deliveriesByMatchFlow = remember(container.repository, linkedMatchIds) {
                    container.repository.observeDeliveriesByMatchForIds(linkedMatchIds)
                }
                val deliveriesByMatch by deliveriesByMatchFlow.collectAsStateWithLifecycle(emptyMap())
                val matchPlayersByMatchFlow = remember(container.repository, linkedMatchIds) {
                    container.repository.observeMatchPlayersByMatchForIds(linkedMatchIds)
                }
                val matchPlayersByMatch by matchPlayersByMatchFlow.collectAsStateWithLifecycle(emptyMap())

                PublicTournamentDetailScreen(
                    overview = overview,
                    linkedMatches = linkedMatches,
                    deliveriesByMatch = deliveriesByMatch,
                    savedTeams = teams,
                    recentTeamIds = preferences.recentTeamIds,
                    isBookmarked = overview.entity.id in preferences.savedTournamentIds,
                    initialSection = route.initialSection,
                    onToggleBookmark = {
                        scope.launch { container.preferences.toggleSavedTournamentId(overview.entity.id) }
                    },
                    onSubmitParticipationRequest = { teamSlot, teamName, captainName, captainMobile, playerCount, note ->
                        container.repository.submitParticipationRequest(
                            tournamentId = route.tournamentId,
                            teamSlot = teamSlot,
                            teamName = teamName,
                            captainName = captainName,
                            captainMobile = captainMobile,
                            playerCount = playerCount,
                            note = note,
                        )
                    },
                    onOpenSpectator = { matchId -> navController.navigate(SpectatorMatchRoute(matchId)) },
                    onOpenMatchResult = { matchId -> navController.navigate(MatchResultRoute(matchId)) },
                    onBack = { navController.popBackStack() },
                    matchPlayersByMatch = matchPlayersByMatch,
                )
            }
        }

        composable<TournamentDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TournamentDetailRoute>()
            val deletedTournamentIds by container.repository.deletedTournaments.collectAsStateWithLifecycle(emptySet())
            if (route.tournamentId in deletedTournamentIds) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }
            val tournamentFlow = remember(container.repository, route.tournamentId) {
                container.repository.observeTournament(route.tournamentId)
            }
            val tournament by tournamentFlow.collectAsStateWithLifecycle(null)
            val incomingRequestsFlow = remember(container.repository, authUid, route.tournamentId) {
                container.repository.observeTournamentRequests(route.tournamentId)
            }
            val incomingRequests by incomingRequestsFlow.collectAsStateWithLifecycle(emptyList())

            if (tournament == null) {
                LoadingScaffold(title = "Tournament Workspace", onBack = { navController.popBackStack() })
            } else {
                val overview = tournament!!
                val linkedMatches = remember(matches, route.tournamentId) {
                    matches.filter { it.entity.tournamentId == route.tournamentId }
                }
                val linkedMatchIds = remember(linkedMatches) {
                    linkedMatches.map { it.entity.id }.toSet()
                }
                val deliveriesByMatchFlow = remember(container.repository, linkedMatchIds) {
                    container.repository.observeDeliveriesByMatchForIds(linkedMatchIds)
                }
                val deliveriesByMatch by deliveriesByMatchFlow.collectAsStateWithLifecycle(emptyMap())
                val matchPlayersByMatchFlow = remember(container.repository, linkedMatchIds) {
                    container.repository.observeMatchPlayersByMatchForIds(linkedMatchIds)
                }
                val matchPlayersByMatch by matchPlayersByMatchFlow.collectAsStateWithLifecycle(emptyMap())

                TournamentOrganizerDashboardScreen(
                    overview = overview,
                    linkedMatches = linkedMatches,
                    deliveriesByMatch = deliveriesByMatch,
                    savedTeams = teams,
                    recentTeamIds = preferences.recentTeamIds,
                    incomingRequests = incomingRequests,
                    currentAuthUid = authUid,
                    initialTab = route.initialTab,
                    justPublished = route.justPublished,
                    onPublishDraft = { container.repository.publishDraftTournament(route.tournamentId) },
                    onOpenPublicPage = {
                        navController.navigate(PublicTournamentDetailRoute(route.tournamentId))
                    },
                    onEditDetails = {
                        navController.navigate(CreateTournamentRoute(editTournamentId = route.tournamentId))
                    },
                    onOpenPosterStudio = { mode ->
                        navController.navigate(TournamentPosterStudioRoute(route.tournamentId, mode))
                    },
                    onAddTeam = { slot, manualName, captainName, captainMobile, initialStatus, squadNames, saveNewTeamToLibrary ->
                        container.repository.addTeamToTournament(
                            tournamentId = route.tournamentId,
                            teamSlot = slot,
                            manualTeamName = manualName,
                            captainName = captainName,
                            captainMobile = captainMobile,
                            initialStatus = initialStatus,
                            squadNames = squadNames,
                            saveNewTeamToLibrary = saveNewTeamToLibrary,
                        )
                    },
                    onAddTeamWithAdvance = { slot, manualName, captainName, captainMobile, initialStatus, squadNames, saveNewTeamToLibrary, advanceAmountInr, advanceMethod, advanceNote ->
                        container.repository.addTeamToTournament(
                            tournamentId = route.tournamentId,
                            teamSlot = slot,
                            manualTeamName = manualName,
                            captainName = captainName,
                            captainMobile = captainMobile,
                            initialStatus = initialStatus,
                            squadNames = squadNames,
                            saveNewTeamToLibrary = saveNewTeamToLibrary,
                            advanceAmountInr = advanceAmountInr,
                            advanceMethod = advanceMethod,
                            advanceNote = advanceNote,
                        )
                    },
                    onUpdateRegistrationStatus = { regId, newStatus, overrideAdvanceCheck ->
                        container.repository.updateTeamRegistrationStatus(
                            tournamentId = route.tournamentId,
                            regId = regId,
                            newStatus = newStatus,
                            overrideAdvanceCheck = overrideAdvanceCheck,
                        )
                    },
                    onProcessRemoteRequest = { request, targetStatus, overrideAdvanceCheck ->
                        container.repository.processRemoteParticipationRequest(
                            tournamentId = route.tournamentId,
                            request = request,
                            targetStatus = targetStatus,
                            overrideAdvanceCheck = overrideAdvanceCheck,
                        )
                    },
                    onUpdateTeamSquad = { regId, squadNames ->
                        container.repository.updateTeamRegistrationSquad(route.tournamentId, regId, squadNames)
                    },
                    onRecordTransaction = { kind, amountInr, teamRegId, category, method, referenceNote, isPlanned ->
                        container.repository.recordTournamentTransaction(
                            tournamentId = route.tournamentId,
                            kind = kind,
                            amountInr = amountInr,
                            teamRegId = teamRegId,
                            category = category,
                            method = method,
                            referenceNote = referenceNote,
                            isPlanned = isPlanned,
                        )
                    },
                    onReverseTransaction = { originalTxId ->
                        container.repository.reverseTournamentTransaction(route.tournamentId, originalTxId)
                    },
                    onGenerateFixtures = { format, startDateLabel, firstTimeSlot, randomizeSeeding, publishImmediately ->
                        container.repository.generateAndSaveFixtures(
                            tournamentId = route.tournamentId,
                            format = format,
                            startDateLabel = startDateLabel,
                            firstTimeSlot = firstTimeSlot,
                            randomizeSeeding = randomizeSeeding,
                            publishImmediately = publishImmediately,
                        )
                    },
                    onSaveFixture = { fixture, publishIfRequested ->
                        container.repository.saveManualOrUpdatedFixture(route.tournamentId, fixture, publishIfRequested)
                    },
                    onSetFixturesPublished = { published ->
                        container.repository.setFixturesPublished(route.tournamentId, published)
                    },
                    onDeleteFixture = { fixtureId ->
                        container.repository.deleteTournamentFixture(route.tournamentId, fixtureId)
                    },
                    onStartFixtureMatch = { fixtureId ->
                        container.repository.startTournamentFixtureMatch(route.tournamentId, fixtureId)
                    },
                    onOpenLiveScoring = { matchId -> navController.navigate(LiveScoringRoute(matchId)) },
                    onOpenSpectator = { matchId -> navController.navigate(SpectatorMatchRoute(matchId)) },
                    onSaveAwardsAndComplete = { awards, prizesDistributed, markCompleted ->
                        container.repository.updateTournamentAwardsAndComplete(
                            tournamentId = route.tournamentId,
                            awards = awards,
                            prizesDistributed = prizesDistributed,
                            markCompleted = markCompleted,
                        )
                    },
                    onSaveAnnouncements = { announcements ->
                        container.repository.saveTournamentAnnouncements(route.tournamentId, announcements)
                    },
                    onSavePermissions = { coOrgs, scorers ->
                        container.repository.updateOrganizerPermissions(route.tournamentId, coOrgs, scorers)
                    },
                    onSaveSettings = { name, status, contactName, mobile, squadPolicy, regOpen, fixPub, showPhone, showWhatsapp, showName, coOrgs, playingFormat, playingConditions, formatChangeReason, allowAdminOverride ->
                        container.repository.updateTournamentSettings(
                            tournamentId = route.tournamentId,
                            name = name,
                            status = status,
                            organizerContactName = contactName,
                            organizerMobile = mobile,
                            squadPolicy = squadPolicy,
                            registrationOpen = regOpen,
                            fixturesPublished = fixPub,
                            publicShowPhone = showPhone,
                            publicShowWhatsapp = showWhatsapp,
                            publicShowName = showName,
                            coOrganizerUids = coOrgs,
                            playingFormat = playingFormat,
                            playingConditions = playingConditions,
                            formatChangeReason = formatChangeReason,
                            allowAdminOverrideAfterStart = allowAdminOverride,
                        )
                    },
                    onToggleArchive = { archived ->
                        container.repository.toggleTournamentArchive(route.tournamentId, archived)
                    },
                    onDeleteTournament = {
                        container.repository.deleteTournament(route.tournamentId)
                    },
                    onBack = { navController.popBackStack() },
                    matchPlayersByMatch = matchPlayersByMatch,
                    onUpdateTeamSquadOptions = { regId, squadPlayers ->
                        container.repository.updateTeamRegistrationSquadOptions(route.tournamentId, regId, squadPlayers)
                    },
                    onRenameTournamentPlayer = { regId, teamPlayerId, newName ->
                        container.repository.updatePlayerName(
                            target = PlayerEditTarget.TournamentSquadMember(
                                tournamentId = route.tournamentId,
                                regId = regId,
                                teamPlayerId = teamPlayerId,
                            ),
                            newName = newName,
                        )
                    },
                    cloudinaryMedia = container.cloudinaryMedia,
                    onUpdateBanner = { newBannerUrl ->
                        container.repository.updateTournamentBanner(
                            tournamentId = route.tournamentId,
                            bannerUrl = newBannerUrl,
                            allowClear = newBannerUrl == null,
                        )
                    },
                )
            }
        }

        composable<TournamentPosterStudioRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TournamentPosterStudioRoute>()
            val tournament by container.repository.observeTournament(route.tournamentId)
                .collectAsStateWithLifecycle(null)

            TournamentPosterStudioScreen(
                tournamentName = tournament?.entity?.name,
                onBack = { navController.popBackStack() },
            )
        }

        composable<TeamDetailRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TeamDetailRoute>()
            val team by container.repository.observeTeam(route.teamId)
                .collectAsStateWithLifecycle(null)
            val allMatchIds = remember(matches) { matches.map { it.entity.id }.toSet() }
            val matchPlayersByMatchFlow = remember(container.repository, allMatchIds) {
                container.repository.observeMatchPlayersByMatchForIds(allMatchIds)
            }
            val matchPlayersByMatch by matchPlayersByMatchFlow.collectAsStateWithLifecycle(emptyMap())

            if (team == null) {
                LoadingScaffold(title = "Team Squad", onBack = { navController.popBackStack() })
            } else {
                TeamDetailScreen(
                    team = team!!,
                    allMatches = matches,
                    cloudinaryMedia = container.cloudinaryMedia,
                    onBack = { navController.popBackStack() },
                    onSaveTeam = { id, name, shortName, city, captain, logo, players ->
                        container.repository.saveTeam(id, name, shortName, city, captain, logo, players)
                    },
                    onSearchPlayers = { q -> container.repository.searchPlayerProfiles(q) },
                    onOpenPlayerProfile = { pid -> navController.navigate(PlayerProfileRoute(pid)) },
                    matchPlayersByMatch = matchPlayersByMatch,
                    onRenameTeamPlayer = { tid, tpId, newName ->
                        container.repository.renameTeamPlayer(tid, tpId, newName)
                    },
                )
            }
        }
    }
}

private enum class MainBottomTab(
    val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, CricHubIcons.Home),
    MATCHES(R.string.nav_matches, CricHubIcons.Matches),
    TOURNAMENTS(R.string.nav_tournaments, CricHubIcons.Trophy),
    PROFILE(R.string.nav_profile, CricHubIcons.Teams),
}

@Composable
private fun MainTabsShell(
    authUid: String?,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isGuest: Boolean,
    preferences: UserPreferences,
    pendingSyncCount: Int,
    matches: List<com.crichub.app.core.sync.MatchOverview>,
    teams: List<com.crichub.app.core.database.TeamEntity>,
    tournaments: List<com.crichub.app.core.sync.TournamentOverview>,
    isOnline: Boolean,
    publicLiveMatches: List<FirestoreMatch>,
    publicTournaments: List<FirestoreTournament>,
    isPublicTournamentsLoading: Boolean,
    publicTournamentsError: String?,
    hasMorePublicTournaments: Boolean,
    resolveSyncState: (String) -> com.crichub.app.core.designsystem.SyncVisualState,
    onUpdateRegion: (String) -> Unit,
    onUpdateLocation: (Double, Double, String) -> Unit,
    onUpdateTournamentLocation: (String, Double?, Double?) -> Unit,
    onRefreshPublicTournaments: suspend () -> Unit,
    onLoadMorePublicTournaments: () -> Unit,
    onUpdateLanguage: suspend (AppLanguage) -> Unit,
    onUpdateTheme: suspend (ThemeMode) -> Unit,
    onUpdateReducedMotion: suspend (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onStartMatchFlow: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onContinueTournamentDraft: () -> Unit,
    onContinueSavedTournamentDraft: (String) -> Unit,
    onDiscardLocalTournamentDraft: () -> Unit,
    onOpenTeams: () -> Unit,
    onReplayWelcome: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (String, String) -> Unit,
    onToggleTournamentBookmark: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    onSignedInFromProfile: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenPlayerProfile: (String) -> Unit,
) {
    var selectedTabOrdinal by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = MainBottomTab.entries.getOrElse(selectedTabOrdinal) { MainBottomTab.HOME }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }

    var pendingLocationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            pendingLocationAction?.invoke()
        }
        pendingLocationAction = null
    }

    val onRequestLocationPermission: (onGranted: () -> Unit) -> Unit = { onGranted ->
        pendingLocationAction = onGranted
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    if (selectedTab != MainBottomTab.HOME) {
        BackHandler {
            selectedTabOrdinal = MainBottomTab.HOME.ordinal
        }
    }

    val homeSyncVisual = remember(matches, pendingSyncCount, isGuest) {
        val sampleState = matches.firstOrNull()?.entity?.syncState ?: "LOCAL_ONLY"
        resolveSyncState(sampleState)
    }

    val configuration = LocalConfiguration.current
    val useNavRail = configuration.screenWidthDp.dp >= 600.dp

    Box(modifier = Modifier.fillMaxSize()) {

        if (useNavRail) {
            Row(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                NavigationRail(
                    header = {
                        FloatingActionButton(
                            onClick = { showCreateSheet = true },
                            containerColor = CricHubThemeTokens.colors.scoreboardBg,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .testTag("nav_create_fab"),
                        ) {
                            Icon(CricHubIcons.Plus, contentDescription = "Create")
                        }
                    },
                ) {
                    MainBottomTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTabOrdinal = tab.ordinal },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    TabContent(
                        authUid = authUid,
                        selectedTab = selectedTab,
                        reducedMotion = preferences.reducedMotion,
                        displayName = displayName,
                        email = email,
                        photoUrl = photoUrl,
                        isGuest = isGuest,
                        preferences = preferences,
                        homeSyncVisual = homeSyncVisual,
                        pendingSyncCount = pendingSyncCount,
                        matches = matches,
                        teams = teams,
                        tournaments = tournaments,
                        isOnline = isOnline,
                        publicLiveMatches = publicLiveMatches,
                        publicTournaments = publicTournaments,
                        isPublicTournamentsLoading = isPublicTournamentsLoading,
                        publicTournamentsError = publicTournamentsError,
                        hasMorePublicTournaments = hasMorePublicTournaments,
                        onUpdateRegion = onUpdateRegion,
                        onUpdateLocation = onUpdateLocation,
                        onUpdateTournamentLocation = onUpdateTournamentLocation,
                        onRefreshPublicTournaments = onRefreshPublicTournaments,
                        onLoadMorePublicTournaments = onLoadMorePublicTournaments,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenRegionDialog = { showRegionDialog = true },
                        onUpdateLanguage = onUpdateLanguage,
                        onUpdateTheme = onUpdateTheme,
                        onUpdateReducedMotion = onUpdateReducedMotion,
                        onSyncNow = onSyncNow,
                        onStartMatchFlow = onStartMatchFlow,
                        onQuickMatch = onQuickMatch,
                        onStandardMatch = onStandardMatch,
                        onCreateTournament = onCreateTournament,
                        onContinueTournamentDraft = onContinueTournamentDraft,
                        onContinueSavedTournamentDraft = onContinueSavedTournamentDraft,
                        onDiscardLocalTournamentDraft = onDiscardLocalTournamentDraft,
                        onOpenTeams = onOpenTeams,
                        onReplayWelcome = onReplayWelcome,
                        onOpenMatchesTab = { selectedTabOrdinal = MainBottomTab.MATCHES.ordinal },
                        onOpenTournamentsTab = { selectedTabOrdinal = MainBottomTab.TOURNAMENTS.ordinal },
                        onResumeScoring = onResumeScoring,
                        onOpenSpectator = onOpenSpectator,
                        onOpenMatchResult = onOpenMatchResult,
                        onOpenTournament = onOpenTournament,
                        onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                        onOpenOrganizerSection = onOpenOrganizerSection,
                        onToggleTournamentBookmark = onToggleTournamentBookmark,
                        onOpenAuthUpgrade = onOpenAuthUpgrade,
                        onSignedInFromProfile = onSignedInFromProfile,
                        onSignedOut = onSignedOut,
                        onOpenPlayerProfile = onOpenPlayerProfile,
                    )
                }
            }
        } else {
            Scaffold(
                bottomBar = {
                    CricHubBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTabOrdinal = it.ordinal },
                        onOpenCreateMenu = { showCreateSheet = true },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    TabContent(
                        authUid = authUid,
                        selectedTab = selectedTab,
                        reducedMotion = preferences.reducedMotion,
                        displayName = displayName,
                        email = email,
                        photoUrl = photoUrl,
                        isGuest = isGuest,
                        preferences = preferences,
                        homeSyncVisual = homeSyncVisual,
                        pendingSyncCount = pendingSyncCount,
                        matches = matches,
                        teams = teams,
                        tournaments = tournaments,
                        isOnline = isOnline,
                        publicLiveMatches = publicLiveMatches,
                        publicTournaments = publicTournaments,
                        isPublicTournamentsLoading = isPublicTournamentsLoading,
                        publicTournamentsError = publicTournamentsError,
                        hasMorePublicTournaments = hasMorePublicTournaments,
                        onUpdateRegion = onUpdateRegion,
                        onUpdateLocation = onUpdateLocation,
                        onUpdateTournamentLocation = onUpdateTournamentLocation,
                        onRefreshPublicTournaments = onRefreshPublicTournaments,
                        onLoadMorePublicTournaments = onLoadMorePublicTournaments,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenRegionDialog = { showRegionDialog = true },
                        onUpdateLanguage = onUpdateLanguage,
                        onUpdateTheme = onUpdateTheme,
                        onUpdateReducedMotion = onUpdateReducedMotion,
                        onSyncNow = onSyncNow,
                        onStartMatchFlow = onStartMatchFlow,
                        onQuickMatch = onQuickMatch,
                        onStandardMatch = onStandardMatch,
                        onCreateTournament = onCreateTournament,
                        onContinueTournamentDraft = onContinueTournamentDraft,
                        onContinueSavedTournamentDraft = onContinueSavedTournamentDraft,
                        onDiscardLocalTournamentDraft = onDiscardLocalTournamentDraft,
                        onOpenTeams = onOpenTeams,
                        onReplayWelcome = onReplayWelcome,
                        onOpenMatchesTab = { selectedTabOrdinal = MainBottomTab.MATCHES.ordinal },
                        onOpenTournamentsTab = { selectedTabOrdinal = MainBottomTab.TOURNAMENTS.ordinal },
                        onResumeScoring = onResumeScoring,
                        onOpenSpectator = onOpenSpectator,
                        onOpenMatchResult = onOpenMatchResult,
                        onOpenTournament = onOpenTournament,
                        onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                        onOpenOrganizerSection = onOpenOrganizerSection,
                        onToggleTournamentBookmark = onToggleTournamentBookmark,
                        onOpenAuthUpgrade = onOpenAuthUpgrade,
                        onSignedInFromProfile = onSignedInFromProfile,
                        onSignedOut = onSignedOut,
                        onOpenPlayerProfile = onOpenPlayerProfile,
                    )
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateMenuBottomSheet(
            onDismiss = { showCreateSheet = false },
            onQuickMatch = {
                showCreateSheet = false
                onQuickMatch()
            },
            onCreateTournament = {
                showCreateSheet = false
                onCreateTournament()
            },
            onCreateTeam = {
                showCreateSheet = false
                onOpenTeams()
            },
        )
    }

    if (showRegionDialog) {
        var customRegion by remember(preferences.region) { mutableStateOf(preferences.region) }
        val presets = listOf(
            "Tamluk, Purba Medinipur",
            "Kolkata, West Bengal",
            "Howrah, West Bengal",
            "Pune, Maharashtra",
            "Bengaluru, Karnataka",
            "Jaipur, Rajasthan",
            "Kochi, Kerala",
        )
        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            title = { Text("Select city or ground") },
            text = {
                DismissFocusContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { preset ->
                            Surface(
                                onClick = {
                                    onUpdateRegion(preset)
                                    showRegionDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (preferences.region == preset) {
                                    CricHubThemeTokens.colors.mintTint
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(1.dp, CricHubThemeTokens.colors.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize(),
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                        CricHubOutlinedTextField(
                            value = customRegion,
                            onValueChange = { customRegion = it },
                            label = { Text("Custom region") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (customRegion.isNotBlank()) {
                            onUpdateRegion(customRegion.trim())
                        }
                        showRegionDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRegionDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CricHubBottomBar(
    selectedTab: MainBottomTab,
    onSelectTab: (MainBottomTab) -> Unit,
    onOpenCreateMenu: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider(thickness = 1.dp, color = semantic.cardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomBarItem(
                    tab = MainBottomTab.HOME,
                    selected = selectedTab == MainBottomTab.HOME,
                    onClick = { onSelectTab(MainBottomTab.HOME) },
                    modifier = Modifier.weight(1f),
                )
                BottomBarItem(
                    tab = MainBottomTab.MATCHES,
                    selected = selectedTab == MainBottomTab.MATCHES,
                    onClick = { onSelectTab(MainBottomTab.MATCHES) },
                    modifier = Modifier.weight(1f),
                )

                // Center elevated Create pill (07-home / 09-create-menu)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenCreateMenu)
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 4.dp)
                        .testTag("nav_create_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 46.dp, height = 34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(semantic.scoreboardBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Plus,
                            contentDescription = "Create",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "Create",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                BottomBarItem(
                    tab = MainBottomTab.TOURNAMENTS,
                    selected = selectedTab == MainBottomTab.TOURNAMENTS,
                    onClick = { onSelectTab(MainBottomTab.TOURNAMENTS) },
                    modifier = Modifier.weight(1f),
                )
                BottomBarItem(
                    tab = MainBottomTab.PROFILE,
                    selected = selectedTab == MainBottomTab.PROFILE,
                    onClick = { onSelectTab(MainBottomTab.PROFILE) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomBarItem(
    tab: MainBottomTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(tab.labelRes)
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 6.dp)
            .testTag("nav_tab_${tab.name.lowercase()}"),
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateMenuBottomSheet(
    onDismiss: () -> Unit,
    onQuickMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onCreateTeam: () -> Unit,
) {
    val semantic = CricHubThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CricHubBottomSheetHeader(
                title = "Let's get the game going.",
                onDismiss = onDismiss,
            )

            Text(
                text = "Big game or a quick knock. Start here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(2.dp))

            CreateMenuOptionCard(
                title = "Start a Quick Match",
                subtitle = "Just two teams and a love for the game.",
                icon = CricHubIcons.Matches,
                iconBg = semantic.mintTint,
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onQuickMatch,
                testTag = "create_menu_quick_match",
            )
            CreateMenuOptionCard(
                title = "Create a Tournament",
                subtitle = "Bring your local cricket community together.",
                icon = CricHubIcons.Trophy,
                iconBg = Color(0xFFFEF6E7),
                iconTint = Color(0xFFB47B2B),
                onClick = onCreateTournament,
                testTag = "create_menu_tournament",
            )
            CreateMenuOptionCard(
                title = "Create a Team",
                subtitle = "Your people. Your colours. Your team.",
                icon = CricHubIcons.Teams,
                iconBg = Color(0xFFEEF2FF),
                iconTint = Color(0xFF4F6BED),
                onClick = onCreateTeam,
                testTag = "create_menu_team",
            )
        }
    }
}

@Composable
private fun CreateMenuOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val semantic = CricHubThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = CricHubIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun TabContent(
    authUid: String?,
    selectedTab: MainBottomTab,
    reducedMotion: Boolean,
    displayName: String,
    email: String?,
    photoUrl: String?,
    isGuest: Boolean,
    preferences: UserPreferences,
    homeSyncVisual: com.crichub.app.core.designsystem.SyncVisualState,
    pendingSyncCount: Int,
    matches: List<com.crichub.app.core.sync.MatchOverview>,
    teams: List<com.crichub.app.core.database.TeamEntity>,
    tournaments: List<com.crichub.app.core.sync.TournamentOverview>,
    isOnline: Boolean,
    publicLiveMatches: List<FirestoreMatch>,
    publicTournaments: List<FirestoreTournament>,
    isPublicTournamentsLoading: Boolean,
    publicTournamentsError: String?,
    hasMorePublicTournaments: Boolean,
    onUpdateRegion: (String) -> Unit,
    onUpdateLocation: (Double, Double, String) -> Unit,
    onUpdateTournamentLocation: (String, Double?, Double?) -> Unit,
    onRefreshPublicTournaments: suspend () -> Unit,
    onLoadMorePublicTournaments: () -> Unit,
    onRequestLocationPermission: (onGranted: () -> Unit) -> Unit,
    onOpenRegionDialog: () -> Unit,
    onUpdateLanguage: suspend (AppLanguage) -> Unit,
    onUpdateTheme: suspend (ThemeMode) -> Unit,
    onUpdateReducedMotion: suspend (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onStartMatchFlow: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onContinueTournamentDraft: () -> Unit,
    onContinueSavedTournamentDraft: (String) -> Unit,
    onDiscardLocalTournamentDraft: () -> Unit,
    onOpenTeams: () -> Unit,
    onReplayWelcome: () -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (String, String) -> Unit,
    onToggleTournamentBookmark: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    onSignedInFromProfile: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenPlayerProfile: (String) -> Unit,
) {
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val goingForward = targetState.ordinal > initialState.ordinal
                val slideDirection = if (goingForward) 1 else -1
                (slideInHorizontally(
                    initialOffsetX = { fullWidth -> slideDirection * fullWidth },
                    animationSpec = tween(300)
                ) + fadeIn(animationSpec = tween(300))) togetherWith
                (slideOutHorizontally(
                    targetOffsetX = { fullWidth -> -slideDirection * fullWidth / 3 },
                    animationSpec = tween(300)
                ) + fadeOut(animationSpec = tween(300)))
            }
        },
        label = "TabTransition",
    ) { targetTab ->
        when (targetTab) {
            MainBottomTab.HOME -> HomeScreen(
                displayName = displayName,
                isGuest = isGuest,
                region = preferences.region,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                tournaments = tournaments,
                publicLiveMatches = publicLiveMatches,
                publicTournaments = publicTournaments,
                onChangeRegion = onUpdateRegion,
                onUpdateLocation = onUpdateLocation,
                onRequestLocationPermission = onRequestLocationPermission,
                onSyncNow = onSyncNow,
                onStartMatchFlow = onStartMatchFlow,
                onQuickMatch = onQuickMatch,
                onCreateTournament = onCreateTournament,
                onOpenTeams = onOpenTeams,
                onOpenMatchesTab = onOpenMatchesTab,
                onOpenTournamentsTab = onOpenTournamentsTab,
                onResumeMatch = onResumeScoring,
                onOpenMatchSpectator = onOpenSpectator,
                onOpenMatchResult = onOpenMatchResult,
                onOpenTournament = onOpenTournament,
                onOpenAuthUpgrade = onOpenAuthUpgrade,
                currentAuthUid = authUid,
            )

            MainBottomTab.MATCHES -> MatchesListScreen(
                region = preferences.region,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                onChangeRegion = onOpenRegionDialog,
                onSyncClick = onSyncNow,
                onQuickMatch = onQuickMatch,
                onStandardMatch = onStandardMatch,
                onResumeScoring = onResumeScoring,
                onOpenSpectator = onOpenSpectator,
                onOpenResult = onOpenMatchResult,
                currentAuthUid = authUid,
            )

            MainBottomTab.TOURNAMENTS -> TournamentsScreen(
                region = preferences.region,
                userLatitude = preferences.latitude,
                userLongitude = preferences.longitude,
                isOnline = isOnline,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                isGuest = isGuest,
                currentAuthUid = authUid,
                savedTournamentIds = preferences.savedTournamentIds,
                hasSavedDraft = !preferences.tournamentDraftJson.isNullOrBlank(),
                localTournaments = tournaments,
                publicTournaments = publicTournaments,
                isPublicLoading = isPublicTournamentsLoading,
                publicErrorMessage = publicTournamentsError,
                hasMorePublic = hasMorePublicTournaments,
                onChangeRegion = onOpenRegionDialog,
                onUpdateLocation = onUpdateTournamentLocation,
                onSyncClick = onSyncNow,
                onRefreshTournaments = onRefreshPublicTournaments,
                onLoadMorePublic = onLoadMorePublicTournaments,
                onCreateTournament = onCreateTournament,
                onContinueDraft = onContinueTournamentDraft,
                onContinueSavedDraft = onContinueSavedTournamentDraft,
                onDiscardLocalDraft = onDiscardLocalTournamentDraft,
                onOpenPublicTournament = onOpenTournament,
                onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                onOpenOrganizerSection = onOpenOrganizerSection,
                onToggleBookmark = onToggleTournamentBookmark,
                onOpenAuthUpgrade = onOpenAuthUpgrade,
            )

            MainBottomTab.PROFILE -> ProfileSettingsScreen(
                displayName = displayName,
                email = email,
                photoUrl = photoUrl,
                isGuest = isGuest,
                preferences = preferences,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                tournamentsCount = tournaments.size,
                teamsCount = teams.size,
                onUpdateLanguage = onUpdateLanguage,
                onUpdateRegion = { r -> onUpdateRegion(r) },
                onUpdateTheme = onUpdateTheme,
                onUpdateReducedMotion = onUpdateReducedMotion,
                onSyncNow = onSyncNow,
                onOpenTeams = onOpenTeams,
                onReplayWelcome = onReplayWelcome,
                onSignedIn = onSignedInFromProfile,
                onSignedOut = onSignedOut,
                onOpenPlayerProfile = onOpenPlayerProfile,
            )
        }
    }
}

@Composable
private fun LoadingScaffold(title: String, onBack: () -> Unit) {
    Scaffold(
        topBar = { CricHubTopBar(title = title, onBack = onBack) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
    }
}


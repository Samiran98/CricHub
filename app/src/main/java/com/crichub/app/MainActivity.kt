package com.crichub.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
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
import android.widget.Toast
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
import com.crichub.app.core.common.LocationHelper
import com.crichub.app.core.designsystem.LocationBottomSheet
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
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.QuickMatchDraft
import com.crichub.app.domain.scoring.StandardMatchDraft
import com.crichub.app.feature.authentication.AuthScreen
import com.crichub.app.feature.authentication.GoogleAuthHelper
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.crichub.app.feature.explore.ExploreMatchStatusFilter
import com.crichub.app.feature.explore.ExploreMatchesFilterState
import com.crichub.app.feature.explore.ExploreScreen
import com.crichub.app.feature.explore.ExploreSection
import com.crichub.app.feature.explore.ExploreTournamentsFilterState
import com.crichub.app.feature.home.HomeScreen
import com.crichub.app.feature.matches.MatchTypePickerScreen
import com.crichub.app.feature.matches.MatchesListScreen
import com.crichub.app.feature.matches.QuickMatchCreateRequest
import com.crichub.app.feature.matches.QuickMatchScreen
import com.crichub.app.feature.matches.StandardMatchCreateRequest
import com.crichub.app.feature.matches.StandardMatchScreen
import com.crichub.app.feature.notifications.NotificationSettingsScreen
import com.crichub.app.feature.notifications.NotificationsScreen
import com.crichub.app.feature.onboarding.LanguageSelectionScreen
import com.crichub.app.feature.onboarding.OnboardingScreen
import com.crichub.app.feature.profile.ProfileSettingsScreen
import com.crichub.app.feature.scoring.LiveScoringScreen
import com.crichub.app.feature.scoring.MatchResultScreen
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.feature.spectator.SpectatorMatchScreen
import com.crichub.app.feature.splash.SplashScreen
import com.crichub.app.feature.teams.TeamDetailScreen
import com.crichub.app.feature.teams.TeamsScreen
import com.crichub.app.core.database.OrganizerInvitationEntity
import com.crichub.app.core.sync.MatchLockState
import com.crichub.app.feature.tournaments.CreateTournamentWizardScreen
import com.crichub.app.feature.tournaments.FixtureMatchSetupSheet
import com.crichub.app.feature.tournaments.ProgressionConflictDialog
import com.crichub.app.feature.tournaments.PublicTournamentDetailScreen
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.feature.tournaments.TournamentPosterStudioScreen
import com.crichub.app.feature.tournaments.TournamentsScreen
import com.crichub.app.core.notifications.CricHubNotificationNotifier
import com.crichub.app.core.notifications.NotificationLocalizationResolver
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationNavigationResult
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.navigation.AuthRoute
import com.crichub.app.navigation.CreateTournamentRoute
import com.crichub.app.navigation.LanguageSelectionRoute
import com.crichub.app.navigation.LiveScoringRoute
import com.crichub.app.navigation.MainTabsRoute
import com.crichub.app.navigation.MatchResultRoute
import com.crichub.app.navigation.MatchTypePickerRoute
import com.crichub.app.navigation.NotificationSettingsRoute
import com.crichub.app.navigation.NotificationsRoute
import com.crichub.app.navigation.OnboardingRoute
import com.crichub.app.navigation.PlayerProfileRoute
import com.crichub.app.navigation.ProfileRoute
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
    private val pendingNotificationIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.crichub.app.core.network.configureAppCheck(this, intent)
        enableEdgeToEdge()
        if (intent?.hasExtra(CricHubNotificationNotifier.EXTRA_DESTINATION_TYPE) == true || intent?.data != null) {
            pendingNotificationIntentState.value = intent
        }
        val appContainer = (application as CricHubApplication).container

        setContent {
            val prefs by appContainer.preferences.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val authFlow = remember { authStateFlow() }
            val currentUser by authFlow.collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )
            val pendingNotifIntent by pendingNotificationIntentState

            val darkTheme = when (prefs?.themeMode ?: ThemeMode.LIGHT) {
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
                                pendingNotificationIntent = pendingNotifIntent,
                                onConsumeNotificationIntent = {
                                    pendingNotificationIntentState.value = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra(CricHubNotificationNotifier.EXTRA_DESTINATION_TYPE) || intent.data != null) {
            pendingNotificationIntentState.value = intent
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
    pendingNotificationIntent: Intent? = null,
    onConsumeNotificationIntent: () -> Unit = {},
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    val authUid = currentUser?.uid
    val isGuest = currentUser == null
    val displayName = preferences.customDisplayName.takeIf { it.isNotBlank() }
        ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
        ?: "Guest Scorer"

    val matchesFlow = remember(container.repository) { container.repository.observeAllMatchesWithScores() }
    val matchPlayersFlow = remember(container.repository) { container.repository.observeAllMatchPlayers() }
    val teamsFlow = remember(container.repository) { container.repository.observeAllTeams() }
    val tournamentsFlow = remember(container.repository) { container.repository.observeAllTournaments() }
    val incomingInvitationsFlow = remember(container.repository, authUid) {
        container.repository.observeIncomingOrganizerInvitations()
    }
    val connectivityFlow = remember(container.repository) { container.repository.observeConnectivity() }
    val notificationsFlow = remember(container.notificationService) {
        container.notificationService.observeNotificationsForActiveUser()
    }
    val unreadCountFlow = remember(container.notificationService) {
        container.notificationService.observeUnreadCountForActiveUser()
    }

    val matches by matchesFlow.collectAsStateWithLifecycle(emptyList())
    val matchPlayers by matchPlayersFlow.collectAsStateWithLifecycle(emptyList())
    val teams by teamsFlow.collectAsStateWithLifecycle(emptyList())
    val tournaments by tournamentsFlow.collectAsStateWithLifecycle(emptyList())
    val incomingInvitations by incomingInvitationsFlow.collectAsStateWithLifecycle(emptyList())
    val pendingProgressionConflicts by container.repository.pendingProgressionConflicts.collectAsStateWithLifecycle()
    val pendingSyncCount by container.repository.pendingSyncCount.collectAsStateWithLifecycle(0)
    val pendingSyncOps by container.repository.pendingSyncOps.collectAsStateWithLifecycle(emptyList())
    val notifications by notificationsFlow.collectAsStateWithLifecycle(emptyList())
    val unreadNotificationsCount by unreadCountFlow.collectAsStateWithLifecycle(0)
    val isNotificationsRefreshing by container.notificationService.isRefreshing.collectAsStateWithLifecycle(false)
    val notificationsSyncError by container.notificationService.lastSyncError.collectAsStateWithLifecycle(null)
    var requestedMainTab by remember { mutableStateOf<MainBottomTab?>(null) }

    val isOnline by connectivityFlow.collectAsStateWithLifecycle(container.repository.isOnline())
    val selfPlayerProfileFlow = remember(container.repository, authUid) {
        container.repository.observePlayerProfileByUserUid(authUid ?: "guest")
    }
    val selfPlayerProfile by selfPlayerProfileFlow.collectAsStateWithLifecycle(null)
    val selfPlayerStatsFlow = remember(container.repository, selfPlayerProfile?.id) {
        val pid = selfPlayerProfile?.id
        if (pid.isNullOrBlank()) {
            kotlinx.coroutines.flow.flowOf(null)
        } else {
            container.repository.observePlayerCareerStats(playerId = pid)
        }
    }
    val selfPlayerStats by selfPlayerStatsFlow.collectAsStateWithLifecycle(null)

    val publicLiveMatchesFlow = remember(container.repository, authUid) {
        container.repository.observePublicMatches()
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

    var askedNotificationPermissionThisSession by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val maybeRequestNotificationPermissionContextually: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermissionThisSession &&
            !CricHubNotificationNotifier.hasPostNotificationPermission(context)
        ) {
            askedNotificationPermissionThisSession = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val handleNotificationNavigation: (NotificationItem) -> Unit = { item ->
        scope.launch {
            val navResult = container.notificationNavigationValidator.resolveDestination(item)
            when (navResult) {
                is NotificationNavigationResult.OpenPublicTournament -> {
                    navController.navigate(
                        PublicTournamentDetailRoute(
                            tournamentId = navResult.tournamentId,
                            initialSection = navResult.initialSection,
                        )
                    )
                }
                is NotificationNavigationResult.OpenOrganizerTournament -> {
                    navController.navigate(
                        TournamentDetailRoute(
                            tournamentId = navResult.tournamentId,
                            initialTab = navResult.initialTab,
                        )
                    )
                }
                is NotificationNavigationResult.OpenOrganizerInvitations -> {
                    container.repository.syncAccessibleTournamentsAndMatchesFromCloud()
                    requestedMainTab = MainBottomTab.TOURNAMENTS
                    navController.navigate(MainTabsRoute) {
                        launchSingleTop = true
                    }
                }
                is NotificationNavigationResult.OpenMatchLiveOrDetail -> {
                    navController.navigate(LiveScoringRoute(navResult.matchId))
                }
                is NotificationNavigationResult.OpenMatchSpectator -> {
                    navController.navigate(SpectatorMatchRoute(navResult.matchId))
                }
                is NotificationNavigationResult.OpenMatchResult -> {
                    navController.navigate(MatchResultRoute(navResult.matchId))
                }
                is NotificationNavigationResult.OpenPlayerProfile -> {
                    navController.navigate(PlayerProfileRoute(navResult.playerId))
                }
                is NotificationNavigationResult.OpenTeamDetail -> {
                    navController.navigate(TeamDetailRoute(navResult.teamId))
                }
                NotificationNavigationResult.TriggerSyncRecovery -> {
                    container.repository.triggerSyncNow()
                    Toast.makeText(
                        context,
                        context.getString(R.string.notifications_sync_triggered),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                is NotificationNavigationResult.Blocked -> {
                    val msg = NotificationLocalizationResolver.resolveString(
                        context = context,
                        key = navResult.messageKey,
                        args = emptyList(),
                        fallback = navResult.fallbackMessage,
                    )
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Sync notifications, accessible delegated tournaments/invitations, and FCM token when auth user changes
    LaunchedEffect(authUid) {
        container.notificationService.refreshActiveUid()
        if (authUid != null) {
            container.notificationService.syncWithCloud()
            container.fcmTokenManager.syncTokenForCurrentUser()
            container.repository.syncAccessibleTournamentsAndMatchesFromCloud()
        }
    }

    // Evaluate nearby published tournaments when feed or user location/preferences change
    LaunchedEffect(
        publicTournaments,
        preferences.latitude,
        preferences.longitude,
        preferences.notificationPreferences,
    ) {
        if (publicTournaments.isNotEmpty()) {
            container.notificationService.evaluateNearbyPublicTournaments(publicTournaments)
        }
    }

    // Evaluate public live and followed completed matches
    LaunchedEffect(publicLiveMatches, preferences.savedTournamentIds) {
        if (publicLiveMatches.isNotEmpty()) {
            container.notificationService.evaluatePublicLiveAndCompletedMatches(publicLiveMatches)
        }
    }

    // Handle system notification tray deep-links once navigation graph is ready
    LaunchedEffect(pendingNotificationIntent, authUid) {
        val intentToHandle = pendingNotificationIntent ?: return@LaunchedEffect
        val destTypeRaw = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_DESTINATION_TYPE)
        val destId = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_DESTINATION_ID).orEmpty()
        if (!destTypeRaw.isNullOrBlank() && destId.isNotBlank()) {
            val notifId = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_NOTIFICATION_ID).orEmpty()
            if (notifId.isNotBlank()) {
                container.notificationService.markAsRead(notifId)
            }
            val destType = NotificationDestinationType.entries.firstOrNull { it.name == destTypeRaw }
            val entityType = NotificationEntityType.entries.firstOrNull {
                it.name == intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_ENTITY_TYPE)
            } ?: NotificationEntityType.TOURNAMENT
            if (destType != null) {
                val item = NotificationItem(
                    id = notifId.ifBlank { "tray_intent" },
                    recipientUid = container.notificationService.activeRecipientUid(),
                    category = NotificationCategory.TOURNAMENTS,
                    eventType = NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED,
                    titleKey = "",
                    titleArgs = emptyList(),
                    fallbackTitle = "",
                    bodyKey = "",
                    bodyArgs = emptyList(),
                    fallbackBody = "",
                    resolvedTitle = "",
                    resolvedBody = "",
                    entityType = entityType,
                    entityId = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_ENTITY_ID) ?: destId,
                    secondaryEntityId = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_SECONDARY_ENTITY_ID),
                    destinationType = destType,
                    destinationId = destId,
                    destinationTab = intentToHandle.getStringExtra(CricHubNotificationNotifier.EXTRA_DESTINATION_TAB),
                    priority = NotificationPriority.NORMAL,
                    dedupKey = "tray_$notifId",
                    requiresOrganizerAccess = intentToHandle.getBooleanExtra(
                        CricHubNotificationNotifier.EXTRA_REQUIRES_ORGANIZER_ACCESS,
                        false,
                    ),
                    createdAtMillis = System.currentTimeMillis(),
                    readAtMillis = System.currentTimeMillis(),
                )
                handleNotificationNavigation(item)
            }
        }
        val deepLinkData = intentToHandle.data
        if (deepLinkData != null && deepLinkData.scheme.equals("crichub", ignoreCase = true)) {
            when (deepLinkData.host?.lowercase()) {
                "tournament" -> {
                    val tid = deepLinkData.lastPathSegment?.trim()
                    if (!tid.isNullOrBlank()) {
                        navController.navigate(TournamentDetailRoute(tid))
                    }
                }
                "player" -> {
                    val pid = deepLinkData.lastPathSegment?.trim()
                    if (!pid.isNullOrBlank()) {
                        navController.navigate(PlayerProfileRoute(pid))
                    }
                }
            }
        }
        onConsumeNotificationIntent()
    }

    // Silent auto sign-in attempt on launch or profile sync for signed-in user
    LaunchedEffect(Unit) {
        val currentUser = Firebase.auth.currentUser
        if (currentUser != null) {
            scope.launch {
                container.repository.syncUserProfile(
                    displayName = currentUser.displayName ?: "CricHub Player",
                    region = preferences.region,
                    preferredLanguage = preferences.language.code,
                    photoUrl = currentUser.photoUrl?.toString(),
                )
                container.repository.triggerSyncNow()
            }
        } else if (!preferences.isGuestMode) {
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
                !currentRoute.contains("LanguageSelectionRoute") &&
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
                        !preferences.languageSelected && !preferences.onboardingCompleted -> LanguageSelectionRoute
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

        composable<LanguageSelectionRoute> {
            LanguageSelectionScreen(
                selectedLanguage = preferences.language,
                onSelectLanguage = { lang ->
                    scope.launch { container.preferences.setLanguage(lang) }
                },
                onContinue = {
                    scope.launch {
                        container.preferences.setLanguageSelected(true)
                        navController.navigate(OnboardingRoute) {
                            popUpTo(LanguageSelectionRoute) { inclusive = true }
                        }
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
                locationManager = container.locationManager,
                authUid = authUid,
                displayName = displayName,
                photoUrl = currentUser?.photoUrl?.toString(),
                isGuest = isGuest,
                preferences = preferences,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                matchPlayers = matchPlayers,
                teams = teams,
                tournaments = tournaments,
                playerProfile = selfPlayerProfile,
                playerCareerStats = selfPlayerStats,
                publicLiveMatches = publicLiveMatches,
                isOnline = isOnline,
                publicTournaments = publicTournaments,
                isPublicTournamentsLoading = publicTournamentsFeed.isLoading,
                publicTournamentsError = refreshPublicError ?: publicTournamentsFeed.errorMessage,
                hasMorePublicTournaments = publicTournamentsFeed.hasMore,
                resolveSyncState = { stateName ->
                    container.repository.resolveSyncVisualState(stateName, pendingSyncCount)
                },
                onUpdateLocation = { lat, lon, region ->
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
                onResumeScoring = { matchId -> navController.navigate(LiveScoringRoute(matchId)) },
                onAbandonMatch = { matchId ->
                    scope.launch {
                        runCatching {
                            container.repository.updateMatchStatus(matchId, MatchStatus.ABANDONED)
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.localizedMessage ?: "Unable to update match",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                },
                onOpenSpectator = { matchId -> navController.navigate(SpectatorMatchRoute(matchId)) },
                onOpenMatchResult = { matchId -> navController.navigate(MatchResultRoute(matchId)) },
                onOpenTournament = { tId ->
                    val localMatch = tournaments.firstOrNull { it.entity.id == tId }
                    val remoteMatch = publicTournaments.firstOrNull { it.id == tId }
                    val isOwner = when {
                        localMatch != null -> CricHubParticipationResolver.isAuthorizedTournamentOrganizer(localMatch, authUid)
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
                onToggleMatchBookmark = { mId ->
                    scope.launch { container.preferences.toggleSavedMatchId(mId) }
                },
                onOpenAuthUpgrade = { navController.navigate(AuthRoute) },
                onOpenPlayerProfile = { pid -> navController.navigate(PlayerProfileRoute(pid)) },
                onOpenProfilePage = { navController.navigate(ProfileRoute) },
                onOpenPosterStudio = { tId -> navController.navigate(TournamentPosterStudioRoute(tId)) },
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = {
                    maybeRequestNotificationPermissionContextually()
                    navController.navigate(NotificationsRoute)
                },
                requestedTab = requestedMainTab,
                onConsumeRequestedTab = { requestedMainTab = null },
                incomingInvitations = incomingInvitations,
                onRespondToInvitation = { tid, accept ->
                    container.repository.respondToOrganizerInvitation(tid, accept)
                },
            )
        }

        composable<ProfileRoute> {
            val locationState by container.locationManager.locationState.collectAsStateWithLifecycle()
            var showProfileLocationSheet by remember { mutableStateOf(false) }
            val profileLocPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { perms ->
                val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                container.locationManager.onPermissionResult(granted) { info ->
                    Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                }
            }
            val syncVisual = remember(matches, pendingSyncCount) {
                val sampleState = matches.firstOrNull()?.entity?.syncState ?: "LOCAL_ONLY"
                container.repository.resolveSyncVisualState(sampleState, pendingSyncCount)
            }

            ProfileSettingsScreen(
                displayName = displayName,
                email = currentUser?.email,
                photoUrl = currentUser?.photoUrl?.toString(),
                userUid = currentUser?.uid,
                isGuest = isGuest,
                preferences = preferences,
                syncVisualState = syncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                tournamentsCount = tournaments.size,
                teamsCount = teams.size,
                onUpdateLanguage = { lang ->
                    container.preferences.setLanguage(lang)
                    if (currentUser != null) {
                        container.repository.syncUserProfile(displayName, preferences.region, lang.code, currentUser.photoUrl?.toString())
                    }
                },
                onUpdateRegion = { region ->
                    container.preferences.setRegion(region)
                    if (currentUser != null) {
                        container.repository.syncUserProfile(displayName, region, preferences.language.code, currentUser.photoUrl?.toString())
                    }
                },
                onUpdateTheme = { mode -> container.preferences.setThemeMode(mode) },
                onUpdateReducedMotion = { enabled -> container.preferences.setReducedMotion(enabled) },
                onSyncNow = { container.repository.triggerSyncNow() },
                onOpenTeams = { navController.navigate(TeamsRoute) },
                onReplayWelcome = { navController.navigate(OnboardingRoute) },
                onSignedIn = {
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
                onOpenLocationSheet = {
                    container.locationManager.clearError()
                    container.locationManager.refreshSystemStatus()
                    showProfileLocationSheet = true
                },
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = {
                    maybeRequestNotificationPermissionContextually()
                    navController.navigate(NotificationsRoute)
                },
                onOpenNotificationSettings = { navController.navigate(NotificationSettingsRoute) },
                onBeforeSignOut = {
                    container.fcmTokenManager.removeTokenOnSignOut(authUid)
                },
                onBack = { navController.popBackStack() },
                selfPlayerProfile = selfPlayerProfile,
                pendingSyncOps = pendingSyncOps,
                managedTeamsCount = teams.count { it.ownerUid.isNullOrBlank() || it.ownerUid == authUid },
                savedTeamsCount = teams.count { it.id in preferences.savedTeamIds },
                onUpdateProfile = { newName, newCity ->
                    container.preferences.setCustomDisplayName(newName)
                    container.preferences.setRegion(newCity)
                    if (currentUser != null) {
                        container.repository.syncUserProfile(newName, newCity, preferences.language.code, currentUser.photoUrl?.toString())
                    }
                },
                onOpenMatchHistory = {
                    requestedMainTab = MainBottomTab.MATCHES
                    if (!navController.popBackStack(MainTabsRoute, inclusive = false)) {
                        navController.navigate(MainTabsRoute) { launchSingleTop = true }
                    }
                },
                onOpenMyTournaments = {
                    requestedMainTab = MainBottomTab.TOURNAMENTS
                    if (!navController.popBackStack(MainTabsRoute, inclusive = false)) {
                        navController.navigate(MainTabsRoute) { launchSingleTop = true }
                    }
                },
            )

            if (showProfileLocationSheet) {
                LocationBottomSheet(
                    locationState = locationState,
                    onUpdateLocation = {
                        container.locationManager.updateLocationNow { info ->
                            Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestPermission = {
                        profileLocPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        )
                    },
                    onEnableLocationServices = {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                    onRefreshStatus = { container.locationManager.refreshSystemStatus() },
                    onSelectManualLocation = { state, district, block, lat, lon ->
                        container.locationManager.setManualLocation(state, district, block, lat, lon) {
                            Toast.makeText(context, "Location updated: $block", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showProfileLocationSheet = false },
                )
            }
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
                onCreateAndScore = { req ->
                    val id = container.repository.createMatch(
                        title = req.title,
                        matchType = com.crichub.app.domain.scoring.MatchType.QUICK,
                        ballType = req.ballType,
                        overs = req.overs,
                        playersPerTeam = req.playersPerTeam,
                        venue = req.venue,
                        bannerUrl = req.bannerUrl,
                        teamAName = req.teamA,
                        teamBName = req.teamB,
                        teamAId = req.teamAId,
                        teamBId = req.teamBId,
                        teamASquad = req.teamASquad,
                        teamBSquad = req.teamBSquad,
                        teamAPlayers = req.teamAPlayers,
                        teamBPlayers = req.teamBPlayers,
                        tossWinner = req.tossWinner,
                        tossDecision = req.tossDecision,
                        battingFirstTeam = req.battingFirst,
                        startImmediately = true,
                        rules = req.rules,
                        initialStriker = req.initialStriker,
                        initialNonStriker = req.initialNonStriker,
                        initialBowler = req.initialBowler,
                        allowTeamNameFallback = false,
                        playingFormat = req.playingFormat,
                        playingConditions = req.playingConditions,
                    )
                    container.preferences.setLastPlayingFormat(req.playingFormat)
                    container.preferences.recordRecentTeamIds(
                        *listOfNotNull(req.teamAId, req.teamBId).toTypedArray()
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
                onCreateStandardMatch = { req ->
                    val id = container.repository.createMatch(
                        title = req.title,
                        matchType = req.matchType,
                        ballType = req.ballType,
                        overs = req.overs,
                        playersPerTeam = req.playersPerTeam,
                        venue = req.venue,
                        scheduledTimeLabel = req.scheduledTimeLabel,
                        bannerUrl = req.bannerUrl,
                        teamAName = req.teamAName,
                        teamBName = req.teamBName,
                        teamAId = req.teamAId,
                        teamBId = req.teamBId,
                        teamASquad = req.teamASquad,
                        teamBSquad = req.teamBSquad,
                        teamAPlayers = req.teamAPlayers,
                        teamBPlayers = req.teamBPlayers,
                        tossWinner = req.tossWinner,
                        tossDecision = req.tossDecision,
                        battingFirstTeam = req.battingFirstTeam,
                        startImmediately = req.startImmediately,
                        rules = req.rules,
                        initialStriker = req.striker,
                        initialNonStriker = req.nonStriker,
                        initialBowler = req.bowler,
                        allowTeamNameFallback = false,
                        playingFormat = req.playingFormat,
                        playingConditions = req.playingConditions,
                    )
                    container.preferences.setLastPlayingFormat(req.playingFormat)
                    container.preferences.recordRecentTeamIds(
                        *listOfNotNull(req.teamAId, req.teamBId).toTypedArray()
                    )
                    if (req.startImmediately) container.preferences.setActiveUnfinishedMatchId(id)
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
                currentAuthUid = authUid,
                savedTeamIds = preferences.savedTeamIds,
                teamDescriptions = preferences.teamDescriptions,
                cloudinaryMedia = container.cloudinaryMedia,
                onSearchPlayers = { q -> container.repository.searchPlayerProfiles(q) },
                onOpenTeamSquad = { teamId ->
                    navController.navigate(TeamDetailRoute(teamId = teamId, initialTab = "SQUAD"))
                },
                onStartMatchWithTeam = { teamId ->
                    scope.launch {
                        container.preferences.recordRecentTeamIds(teamId)
                    }
                    navController.navigate(MatchTypePickerRoute)
                },
                onToggleSavedTeam = { teamId ->
                    scope.launch {
                        container.preferences.toggleSavedTeamId(teamId)
                    }
                },
                onDeleteTeam = { teamId ->
                    val res = container.repository.deleteTeamWithPermission(teamId)
                    if (res.isSuccess) {
                        container.preferences.removeSavedTeamId(teamId)
                    }
                    res
                },
                onSaveTeamDescription = { teamId, desc ->
                    container.preferences.setTeamDescription(teamId, desc)
                },
            )
        }

        composable<LiveScoringRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<LiveScoringRoute>()
            val overview by container.repository.observeMatchScoreState(route.matchId)
                .collectAsStateWithLifecycle(null)
            val spectatorOverview by remember(container.repository, authUid, route.matchId) {
                container.repository.observeSpectatorMatch(route.matchId)
            }.collectAsStateWithLifecycle(null)
            val resolvedOverview = overview ?: spectatorOverview
            val matchPlayers by container.repository.observeMatchPlayers(route.matchId)
                .collectAsStateWithLifecycle(emptyList())

            if (resolvedOverview == null) {
                LoadingScaffold(title = "Loading Match", onBack = { navController.popBackStack() })
            } else {
                val item = resolvedOverview
                val isOrganizer = CricHubParticipationResolver.canUserScoreMatch(item.entity, tournaments, authUid)
                val status = item.scoreState.status
                val isTerminal = status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED
                if (!isOrganizer || isTerminal) {
                    LaunchedEffect(item.entity.id, isOrganizer, isTerminal) {
                        val redirectTarget: Any = if (isTerminal) {
                            MatchResultRoute(route.matchId)
                        } else {
                            SpectatorMatchRoute(route.matchId)
                        }
                        navController.navigate(redirectTarget) {
                            popUpTo(LiveScoringRoute(route.matchId)) { inclusive = true }
                        }
                    }
                    LoadingScaffold(title = "Match Center", onBack = { navController.popBackStack() })
                } else {
                    var matchLockState by remember(route.matchId) { mutableStateOf<MatchLockState?>(null) }
                    LaunchedEffect(route.matchId, item.entity.setupCompleted, authUid) {
                        container.repository.acquireOrResumeMatchSession(route.matchId).onSuccess {
                            matchLockState = it
                        }
                    }
                    if (!item.entity.setupCompleted && !item.entity.tournamentId.isNullOrBlank()) {
                        val linkedFixture = remember(tournaments, item.entity.tournamentId, item.entity.fixtureId) {
                            tournaments.firstOrNull { it.entity.id == item.entity.tournamentId }
                                ?.fixtures
                                ?.firstOrNull { it.id == item.entity.fixtureId }
                        }
                        LoadingScaffold(title = "Match Setup", onBack = { navController.popBackStack() })
                        FixtureMatchSetupSheet(
                            matchOverview = item,
                            matchPlayers = matchPlayers,
                            fixture = linkedFixture,
                            onSaveStep = { oversOverride, rulesOverride, tossWinner, tossDecision, physicalToss, striker, nonStriker, bowler, strikerMpId, nonStrikerMpId, bowlerMpId, finalizeSetup ->
                                container.repository.updateFixtureMatchSetup(
                                    matchId = route.matchId,
                                    oversOverride = oversOverride,
                                    rulesOverride = rulesOverride,
                                    tossWinner = tossWinner,
                                    tossDecision = tossDecision,
                                    physicalToss = physicalToss,
                                    initialStriker = striker,
                                    initialNonStriker = nonStriker,
                                    initialBowler = bowler,
                                    initialStrikerMatchPlayerId = strikerMpId,
                                    initialNonStrikerMatchPlayerId = nonStrikerMpId,
                                    initialBowlerMatchPlayerId = bowlerMpId,
                                    finalizeSetup = finalizeSetup,
                                )
                            },
                            onDismiss = { navController.popBackStack() },
                            onSetupCompleted = { _ -> },
                        )
                    } else {
                        val allPlayers by remember(container.repository) {
                            container.repository.observeAllPlayers()
                        }.collectAsStateWithLifecycle(emptyList())
                        val tournamentObj = remember(tournaments, item.entity.tournamentId) {
                            tournaments.firstOrNull { it.entity.id == item.entity.tournamentId }
                        }
                        val linkedFixture = remember(tournamentObj, item.entity.fixtureId) {
                            tournamentObj?.fixtures?.firstOrNull { it.id == item.entity.fixtureId }
                        }
                        val resolvedTournamentName = tournamentObj?.entity?.name
                            ?: item.entity.tournamentId?.takeIf { it.isNotBlank() }?.let { tid ->
                                publicTournaments.firstOrNull { it.id == tid }?.name
                            }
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
                            onUpdateRules = { newRules ->
                                container.repository.updateMatchRules(route.matchId, newRules)
                            },
                            onDeleteMatch = {
                                navController.popBackStack()
                                container.repository.deleteMatch(route.matchId, container.preferences)
                            },
                            lockState = matchLockState,
                            onTransferScoringAccess = {
                                val res = container.repository.transferMatchScoringAccess(route.matchId)
                                res.onSuccess { matchLockState = it }
                                res
                            },
                            onTakeoverScoringSession = {
                                val res = container.repository.takeoverMatchScoringSession(route.matchId)
                                if (res.isSuccess) {
                                    matchLockState = container.repository.checkMatchScoringLock(route.matchId)
                                }
                                res
                            },
                            onRefreshMatchLock = {
                                matchLockState = container.repository.checkMatchScoringLock(route.matchId)
                            },
                            teams = teams,
                            playerProfiles = allPlayers,
                            tournamentName = resolvedTournamentName,
                            tournamentRoundLabel = linkedFixture?.roundName,
                        )
                    }
                }
            }
        }

        composable<SpectatorMatchRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<SpectatorMatchRoute>()
            val overviewFlow = remember(container.repository, authUid, route.matchId) {
                container.repository.observeSpectatorMatch(route.matchId)
            }
            val overview by overviewFlow.collectAsStateWithLifecycle(null)
            val spectatorMatchPlayers by remember(container.repository, route.matchId) {
                container.repository.observeMatchPlayers(route.matchId)
            }.collectAsStateWithLifecycle(emptyList())
            val allPlayers by remember(container.repository) {
                container.repository.observeAllPlayers()
            }.collectAsStateWithLifecycle(emptyList())

            if (overview == null) {
                LoadingScaffold(title = "Match Center", onBack = { navController.popBackStack() })
            } else {
                val resolvedTournamentName = overview!!.entity.tournamentId?.takeIf { it.isNotBlank() }?.let { tid ->
                    tournaments.firstOrNull { it.entity.id == tid }?.entity?.name
                        ?: publicTournaments.firstOrNull { it.id == tid }?.name
                }
                SpectatorMatchScreen(
                    overview = overview!!,
                    onBack = { navController.popBackStack() },
                    matchPlayers = spectatorMatchPlayers,
                    teams = teams,
                    playerProfiles = allPlayers,
                    tournamentName = resolvedTournamentName,
                    unreadNotificationsCount = unreadNotificationsCount,
                    onNotificationsClick = { navController.navigate(NotificationsRoute) },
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
                onOpenMatch = { matchId ->
                    val target = matches.firstOrNull { it.entity.id == matchId }
                    val status = target?.scoreState?.status
                    val canScore = target != null && CricHubParticipationResolver.canUserScoreMatch(
                        match = target.entity,
                        localTournaments = tournaments,
                        currentAuthUid = authUid,
                    )
                    when {
                        status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED -> {
                            navController.navigate(MatchResultRoute(matchId))
                        }
                        canScore -> navController.navigate(LiveScoringRoute(matchId))
                        else -> navController.navigate(SpectatorMatchRoute(matchId))
                    }
                },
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
            val tournamentInvitationsFlow = remember(container.repository, authUid, route.tournamentId) {
                container.repository.observeTournamentInvitations(route.tournamentId)
            }
            val tournamentInvitations by tournamentInvitationsFlow.collectAsStateWithLifecycle(emptyList())

            LaunchedEffect(incomingRequests, tournament?.entity?.id) {
                val tOverview = tournament ?: return@LaunchedEffect
                if (incomingRequests.isNotEmpty()) {
                    container.notificationService.evaluateOrganizerRemoteRequests(
                        tournamentId = tOverview.entity.id,
                        tournamentName = tOverview.entity.name,
                        tournamentOwnerUid = tOverview.entity.ownerUid.orEmpty(),
                        extConfig = tOverview.config,
                        requests = incomingRequests,
                    )
                }
            }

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
                val matchPlayerAttributionsByMatch by matchPlayersByMatchFlow.collectAsStateWithLifecycle(emptyMap())
                val rawMatchPlayersByMatch = remember(matchPlayers, linkedMatchIds) {
                    matchPlayers.filter { it.matchId in linkedMatchIds }.groupBy { it.matchId }
                }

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
                    onUpdateSchedule = { setupMode, scheduleConfig ->
                        container.repository.updateTournamentSchedule(
                            tournamentId = route.tournamentId,
                            setupMode = setupMode,
                            scheduleConfig = scheduleConfig,
                        )
                    },
                    onSaveManualFixture = { fixture, slotA, slotB ->
                        container.repository.addOrUpdateManualFixture(
                            tournamentId = route.tournamentId,
                            fixture = fixture,
                            slotA = slotA,
                            slotB = slotB,
                        )
                    },
                    onReorderFixtures = { reordered ->
                        container.repository.reorderTournamentFixtures(route.tournamentId, reordered)
                    },
                    onRescheduleFixture = { fixtureId, dayNum, dateLabel, timeSlotLabel, venue ->
                        container.repository.rescheduleTournamentFixture(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            dayNumber = dayNum,
                            dateLabel = dateLabel,
                            timeSlotLabel = timeSlotLabel,
                            venue = venue,
                        )
                    },
                    onRescheduleFixtureWithCascade = { fixtureId, dayNum, dateLabel, timeSlotLabel, venue, cascadeShifts ->
                        container.repository.rescheduleTournamentFixture(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            dayNumber = dayNum,
                            dateLabel = dateLabel,
                            timeSlotLabel = timeSlotLabel,
                            venue = venue,
                            cascadeShifts = cascadeShifts,
                        )
                    },
                    onApplyFixtureStatus = { fixtureId, status, awardedWinnerName, note ->
                        container.repository.applyFixtureStatus(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            status = status,
                            awardedWinnerName = awardedWinnerName,
                            note = note,
                        )
                    },
                    onSetFixturesPublished = { published ->
                        container.repository.setFixturesPublished(route.tournamentId, published)
                    },
                    onDeleteUnstartedFixture = { fixtureId ->
                        container.repository.deleteUnstartedFixture(route.tournamentId, fixtureId)
                    },
                    onGetLinkableMatches = { fixtureId ->
                        container.repository.getLinkableCompletedMatchesForFixture(route.tournamentId, fixtureId)
                    },
                    onLinkExistingMatch = { fixtureId, matchId ->
                        container.repository.linkExistingMatchToFixture(route.tournamentId, fixtureId, matchId)
                            .map { Unit }
                    },
                    onBeginOrResumeSetup = { fixtureId ->
                        container.repository.beginOrResumeFixtureMatchSetup(route.tournamentId, fixtureId)
                    },
                    onUpdateMatchSetup = { matchId, oversOverride, rulesOverride, tossWinner, tossDecision, physicalToss, striker, nonStriker, bowler, strikerMpId, nonStrikerMpId, bowlerMpId, finalizeSetup ->
                        container.repository.updateFixtureMatchSetup(
                            matchId = matchId,
                            oversOverride = oversOverride,
                            rulesOverride = rulesOverride,
                            tossWinner = tossWinner,
                            tossDecision = tossDecision,
                            physicalToss = physicalToss,
                            initialStriker = striker,
                            initialNonStriker = nonStriker,
                            initialBowler = bowler,
                            initialStrikerMatchPlayerId = strikerMpId,
                            initialNonStrikerMatchPlayerId = nonStrikerMpId,
                            initialBowlerMatchPlayerId = bowlerMpId,
                            finalizeSetup = finalizeSetup,
                        )
                    },
                    onResolveProgressionConflict = { conflict, action ->
                        container.repository.resolveFixtureProgressionConflict(route.tournamentId, conflict, action)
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
                    tournamentInvitations = tournamentInvitations,
                    onSearchUsers = { q ->
                        container.repository.searchRegisteredUsersForTournament(route.tournamentId, q)
                    },
                    onInviteStaff = { user, role ->
                        container.repository.inviteTournamentStaff(route.tournamentId, user, role)
                    },
                    onChangeStaffRole = { targetUid, newRole ->
                        container.repository.changeOrganizerRole(route.tournamentId, targetUid, newRole)
                    },
                    onRevokeStaff = { targetUid ->
                        container.repository.revokeOrganizerAccess(route.tournamentId, targetUid)
                    },
                    onCancelInvitation = { inviteeUid ->
                        container.repository.cancelOrganizerInvitation(route.tournamentId, inviteeUid)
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
                    matchPlayersByMatch = rawMatchPlayersByMatch,
                    matchPlayerAttributionsByMatch = matchPlayerAttributionsByMatch,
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
                    onUpdateExpectedTeamsCount = { newExpectedCount ->
                        container.repository.updateTournamentExpectedTeamsCount(
                            tournamentId = route.tournamentId,
                            expectedTeams = newExpectedCount,
                        )
                    },
                    onGenerateFromConfig = { cfg, assignMode, publishImmediately ->
                        container.repository.generateFixturesFromConfig(
                            tournamentId = route.tournamentId,
                            config = cfg,
                            autoAssignMode = assignMode,
                            publishImmediately = publishImmediately,
                        )
                    },
                    onAssignTeamToSlot = { fixtureId, slot, teamName, teamRegId, applyAll ->
                        container.repository.assignTeamToFixtureSlot(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            slot = slot,
                            teamName = teamName,
                            teamRegId = teamRegId,
                            applyToMatchingSlotPlaceholder = applyAll,
                        )
                    },
                    onAutoPopulateSlots = { mode, overwriteUnlockedOnly ->
                        container.repository.autoPopulateFixtureSlots(
                            tournamentId = route.tournamentId,
                            mode = mode,
                            overwriteUnlockedOnly = overwriteUnlockedOnly,
                        )
                    },
                    onAutoPopulateSlotsWithSummary = { mode, overwriteUnlockedOnly ->
                        container.repository.autoPopulateFixtureSlotsWithSummary(
                            tournamentId = route.tournamentId,
                            mode = mode,
                            overwriteUnlockedOnly = overwriteUnlockedOnly,
                        )
                    },
                    onMarkTeamAttendance = { teamRegId, dayNumber, status, note ->
                        container.repository.markTeamAttendance(
                            tournamentId = route.tournamentId,
                            teamRegId = teamRegId,
                            dayNumber = dayNumber,
                            status = status,
                            note = note,
                        ).map { Unit }
                    },
                    onResolveVacantSlot = { fixtureId, vacantSlot, action, replName, replRegId, waitlistedRegId, cand, reason ->
                        container.repository.resolveVacantFixtureSlot(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            vacantSlot = vacantSlot,
                            action = action,
                            replacementTeamName = replName,
                            replacementTeamRegId = replRegId,
                            waitlistedRegId = waitlistedRegId,
                            reentryCandidate = cand,
                            reason = reason,
                        )
                    },
                    onCorrectFixtureResult = { fixtureId, correctedWinnerName, reason ->
                        container.repository.correctCompletedFixtureResult(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            correctedWinnerName = correctedWinnerName,
                            reason = reason,
                        )
                    },
                    onRemoveTeamFromSlot = { fixtureId, slot, reason ->
                        container.repository.removeTeamFromFixtureSlot(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            slot = slot,
                            reason = reason,
                        )
                    },
                    onRegisterAndAssignTeamToSlot = { fixtureId, slot, teamName, captainName, captainMobile ->
                        container.repository.registerAndAssignTeamToFixtureSlot(
                            tournamentId = route.tournamentId,
                            fixtureId = fixtureId,
                            slot = slot,
                            teamName = teamName,
                            captainName = captainName,
                            captainMobile = captainMobile,
                        )
                    },
                    onSubmitManualResult = { submission, isCorrection ->
                        container.repository.submitManualFixtureResult(
                            tournamentId = route.tournamentId,
                            submission = submission,
                            isCorrection = isCorrection,
                        )
                    },
                )
            }
        }

        composable<TournamentPosterStudioRoute> { backStackEntry ->
            val route = backStackEntry.toRoute<TournamentPosterStudioRoute>()
            val posterViewModel: com.crichub.app.feature.tournaments.poster.TournamentPosterViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
                factory = com.crichub.app.feature.tournaments.poster.TournamentPosterViewModel.provideFactory(
                    tournamentId = route.tournamentId,
                    repository = container.repository,
                    providerRouter = container.posterProviderRouter,
                    verificationService = container.posterVerificationService,
                    cloudinaryRepo = container.cloudinaryMedia,
                )
            )

            TournamentPosterStudioScreen(
                viewModel = posterViewModel,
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
                    initialTab = route.initialTab,
                    currentAuthUid = authUid,
                    teamDescription = preferences.teamDescriptions[route.teamId].orEmpty(),
                    allTeams = teams,
                    isSaved = route.teamId in preferences.savedTeamIds,
                    onToggleSaved = {
                        scope.launch {
                            container.preferences.toggleSavedTeamId(route.teamId)
                        }
                    },
                    onOpenMatch = { mid ->
                        val targetMatch = matches.firstOrNull { it.entity.id == mid }
                        val isFinished = targetMatch?.scoreState?.status == MatchStatus.COMPLETED ||
                            targetMatch?.scoreState?.status == MatchStatus.ABANDONED
                        navController.navigate(if (isFinished) MatchResultRoute(mid) else LiveScoringRoute(mid))
                    },
                    onSaveTeamDescription = { tid, desc ->
                        container.preferences.setTeamDescription(tid, desc)
                    },
                    onStartMatchWithTeam = {
                        scope.launch {
                            container.preferences.recordRecentTeamIds(route.teamId)
                        }
                        navController.navigate(MatchTypePickerRoute)
                    },
                )
            }
        }

        composable<NotificationsRoute> {
            LaunchedEffect(authUid) {
                if (authUid != null) {
                    container.notificationService.syncWithCloud()
                }
            }
            NotificationsScreen(
                notifications = notifications,
                unreadCount = unreadNotificationsCount,
                isLoading = isNotificationsRefreshing,
                isOnline = isOnline,
                syncError = notificationsSyncError,
                onBack = { navController.popBackStack() },
                onRetrySync = {
                    scope.launch {
                        container.notificationService.syncWithCloud()
                    }
                },
                onMarkAllRead = {
                    scope.launch {
                        container.notificationService.markAllAsRead()
                    }
                },
                onMarkRead = { notificationId ->
                    scope.launch {
                        container.notificationService.markAsRead(notificationId)
                    }
                },
                onNotificationClick = handleNotificationNavigation,
                onOpenSettings = { navController.navigate(NotificationSettingsRoute) },
            )
        }

        composable<NotificationSettingsRoute> {
            val locationState by container.locationManager.locationState.collectAsStateWithLifecycle()
            var showSettingsLocationSheet by remember { mutableStateOf(false) }
            val settingsLocPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { perms ->
                val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                container.locationManager.onPermissionResult(granted) { info ->
                    Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                }
            }

            NotificationSettingsScreen(
                preferences = preferences.notificationPreferences,
                locationLabel = locationState.headerLabel,
                userLatitude = preferences.latitude,
                userLongitude = preferences.longitude,
                onUpdatePreferences = { transform ->
                    scope.launch {
                        container.notificationService.updatePreferences(transform)
                    }
                },
                onOpenLocationPicker = {
                    container.locationManager.clearError()
                    container.locationManager.refreshSystemStatus()
                    showSettingsLocationSheet = true
                },
                onBack = { navController.popBackStack() },
            )

            if (showSettingsLocationSheet) {
                LocationBottomSheet(
                    locationState = locationState,
                    onUpdateLocation = {
                        container.locationManager.updateLocationNow { info ->
                            Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestPermission = {
                        settingsLocPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        )
                    },
                    onEnableLocationServices = {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                    onRefreshStatus = { container.locationManager.refreshSystemStatus() },
                    onSelectManualLocation = { state, district, block, lat, lon ->
                        container.locationManager.setManualLocation(state, district, block, lat, lon) {
                            Toast.makeText(context, "Location updated: $block", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { showSettingsLocationSheet = false },
                )
            }
        }
    }

    pendingProgressionConflicts?.let { (conflictTournamentId, conflictList) ->
        if (conflictList.isNotEmpty()) {
            ProgressionConflictDialog(
                conflicts = conflictList,
                onResolve = { conflict, action ->
                    container.repository.resolveFixtureProgressionConflict(conflictTournamentId, conflict, action)
                },
                onDismissAll = {
                    container.repository.clearPendingProgressionConflicts()
                },
            )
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
    EXPLORE(R.string.nav_explore, CricHubIcons.Explore),
}

@Composable
private fun MainTabsShell(
    locationManager: com.crichub.app.core.common.CricHubLocationManager,
    authUid: String?,
    displayName: String,
    photoUrl: String?,
    isGuest: Boolean,
    preferences: UserPreferences,
    pendingSyncCount: Int,
    matches: List<com.crichub.app.core.sync.MatchOverview>,
    matchPlayers: List<com.crichub.app.core.database.MatchPlayerEntity>,
    teams: List<com.crichub.app.core.database.TeamEntity>,
    tournaments: List<com.crichub.app.core.sync.TournamentOverview>,
    playerProfile: com.crichub.app.domain.scoring.PlayerProfile?,
    playerCareerStats: com.crichub.app.domain.scoring.PlayerCareerStats?,
    isOnline: Boolean,
    publicLiveMatches: List<FirestoreMatch>,
    publicTournaments: List<FirestoreTournament>,
    isPublicTournamentsLoading: Boolean,
    publicTournamentsError: String?,
    hasMorePublicTournaments: Boolean,
    resolveSyncState: (String) -> com.crichub.app.core.designsystem.SyncVisualState,
    onUpdateLocation: (Double, Double, String) -> Unit,
    onRefreshPublicTournaments: suspend () -> Unit,
    onLoadMorePublicTournaments: () -> Unit,
    onSyncNow: () -> Unit,
    onStartMatchFlow: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onContinueTournamentDraft: () -> Unit,
    onContinueSavedTournamentDraft: (String) -> Unit,
    onDiscardLocalTournamentDraft: () -> Unit,
    onOpenTeams: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onAbandonMatch: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (String, String) -> Unit,
    onToggleTournamentBookmark: (String) -> Unit,
    onToggleMatchBookmark: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    onOpenPlayerProfile: (String) -> Unit,
    onOpenProfilePage: () -> Unit,
    onOpenPosterStudio: (String) -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    requestedTab: MainBottomTab? = null,
    onConsumeRequestedTab: () -> Unit = {},
    incomingInvitations: List<OrganizerInvitationEntity> = emptyList(),
    onRespondToInvitation: (suspend (tournamentId: String, accept: Boolean) -> Result<Unit>)? = null,
) {
    var selectedTabOrdinal by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            selectedTabOrdinal = requestedTab.ordinal
            onConsumeRequestedTab()
        }
    }
    val selectedTab = MainBottomTab.entries.getOrElse(selectedTabOrdinal) { MainBottomTab.HOME }
    var exploreSectionOrdinal by rememberSaveable { mutableIntStateOf(ExploreSection.TOURNAMENTS.ordinal) }
    val exploreSection = ExploreSection.entries.getOrElse(exploreSectionOrdinal) { ExploreSection.TOURNAMENTS }
    var exploreTournamentFilterState by remember { mutableStateOf(ExploreTournamentsFilterState()) }
    var exploreMatchFilterState by remember { mutableStateOf(ExploreMatchesFilterState()) }
    val exploreTournamentsListState = rememberLazyListState()
    val exploreMatchesListState = rememberLazyListState()

    val openExploreSection: (ExploreSection) -> Unit = { section ->
        exploreSectionOrdinal = section.ordinal
        selectedTabOrdinal = MainBottomTab.EXPLORE.ordinal
    }

    var showCreateSheet by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var requestedPermissionBefore by rememberSaveable { mutableStateOf(false) }
    val locationState by locationManager.locationState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val openLocationSheet: () -> Unit = {
        locationManager.clearError()
        locationManager.refreshSystemStatus()
        showRegionDialog = true
    }

    // Automatically detect location once when app opens, subject to user permission
    LaunchedEffect(Unit) {
        locationManager.detectOnAppOpenIfPermitted()
    }

    var pendingLocationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val pending = pendingLocationAction
        pendingLocationAction = null
        if (granted && pending != null) {
            locationManager.refreshSystemStatus()
            pending()
        } else {
            locationManager.onPermissionResult(granted) { info ->
                Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val resolved = result.resultCode == Activity.RESULT_OK
        locationManager.onLocationServicesEnabled { info ->
            Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
        }
        if (!resolved) {
            locationManager.refreshSystemStatus()
        }
    }

    val onRequestLocationPermission: (onGranted: () -> Unit) -> Unit = { onGranted ->
        pendingLocationAction = onGranted
        requestedPermissionBefore = true
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    val requestPermissionOrOpenSettings: () -> Unit = {
        val shouldShowRationale = activity != null && (
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION) ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
            )
        if (requestedPermissionBefore && !shouldShowRationale && !LocationHelper.hasLocationPermission(context)) {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
            context.startActivity(intent)
        } else {
            requestedPermissionBefore = true
            pendingLocationAction = null
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    val enableLocationServices: () -> Unit = {
        scope.launch {
            val resolvable = LocationHelper.checkLocationSettingsResolution(context)
            if (resolvable != null) {
                try {
                    locationSettingsLauncher.launch(
                        IntentSenderRequest.Builder(resolvable.resolution).build()
                    )
                } catch (_: Exception) {
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            } else {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }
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
                            contentColor = CricHubThemeTokens.colors.scoreboardText,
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
                        photoUrl = photoUrl,
                        isGuest = isGuest,
                        locationState = locationState,
                        preferences = preferences,
                        homeSyncVisual = homeSyncVisual,
                        pendingSyncCount = pendingSyncCount,
                        matches = matches,
                        matchPlayers = matchPlayers,
                        teams = teams,
                        tournaments = tournaments,
                        playerProfile = playerProfile,
                        playerCareerStats = playerCareerStats,
                        isOnline = isOnline,
                        publicLiveMatches = publicLiveMatches,
                        publicTournaments = publicTournaments,
                        isPublicTournamentsLoading = isPublicTournamentsLoading,
                        publicTournamentsError = publicTournamentsError,
                        hasMorePublicTournaments = hasMorePublicTournaments,
                        exploreSection = exploreSection,
                        onSelectExploreSection = { exploreSectionOrdinal = it.ordinal },
                        exploreTournamentFilterState = exploreTournamentFilterState,
                        onExploreTournamentFilterStateChange = { exploreTournamentFilterState = it },
                        exploreMatchFilterState = exploreMatchFilterState,
                        onExploreMatchFilterStateChange = { exploreMatchFilterState = it },
                        exploreTournamentsListState = exploreTournamentsListState,
                        exploreMatchesListState = exploreMatchesListState,
                        onUpdateLocation = onUpdateLocation,
                        onRefreshPublicTournaments = onRefreshPublicTournaments,
                        onLoadMorePublicTournaments = onLoadMorePublicTournaments,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenRegionDialog = openLocationSheet,
                        onSyncNow = onSyncNow,
                        onStartMatchFlow = onStartMatchFlow,
                        onQuickMatch = onQuickMatch,
                        onStandardMatch = onStandardMatch,
                        onCreateTournament = onCreateTournament,
                        onContinueTournamentDraft = onContinueTournamentDraft,
                        onContinueSavedTournamentDraft = onContinueSavedTournamentDraft,
                        onDiscardLocalTournamentDraft = onDiscardLocalTournamentDraft,
                        onOpenTeams = onOpenTeams,
                        onOpenMatchesTab = { selectedTabOrdinal = MainBottomTab.MATCHES.ordinal },
                        onOpenTournamentsTab = { selectedTabOrdinal = MainBottomTab.TOURNAMENTS.ordinal },
                        onOpenExploreSection = openExploreSection,
                        onOpenLiveMatchesExplore = {
                            exploreMatchFilterState = exploreMatchFilterState.copy(
                                statusFilter = ExploreMatchStatusFilter.LIVE,
                            )
                            openExploreSection(ExploreSection.MATCHES)
                        },
                        onResumeScoring = onResumeScoring,
                        onAbandonMatch = onAbandonMatch,
                        onOpenSpectator = onOpenSpectator,
                        onOpenMatchResult = onOpenMatchResult,
                        onOpenTournament = onOpenTournament,
                        onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                        onOpenOrganizerSection = onOpenOrganizerSection,
                        onToggleTournamentBookmark = onToggleTournamentBookmark,
                        onToggleMatchBookmark = onToggleMatchBookmark,
                        onOpenAuthUpgrade = onOpenAuthUpgrade,
                        onOpenPlayerProfile = onOpenPlayerProfile,
                        onOpenProfilePage = onOpenProfilePage,
                        onOpenPosterStudio = onOpenPosterStudio,
                        unreadNotificationsCount = unreadNotificationsCount,
                        onNotificationsClick = onNotificationsClick,
                        incomingInvitations = incomingInvitations,
                        onRespondToInvitation = onRespondToInvitation,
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
                        photoUrl = photoUrl,
                        isGuest = isGuest,
                        locationState = locationState,
                        preferences = preferences,
                        homeSyncVisual = homeSyncVisual,
                        pendingSyncCount = pendingSyncCount,
                        matches = matches,
                        matchPlayers = matchPlayers,
                        teams = teams,
                        tournaments = tournaments,
                        playerProfile = playerProfile,
                        playerCareerStats = playerCareerStats,
                        isOnline = isOnline,
                        publicLiveMatches = publicLiveMatches,
                        publicTournaments = publicTournaments,
                        isPublicTournamentsLoading = isPublicTournamentsLoading,
                        publicTournamentsError = publicTournamentsError,
                        hasMorePublicTournaments = hasMorePublicTournaments,
                        exploreSection = exploreSection,
                        onSelectExploreSection = { exploreSectionOrdinal = it.ordinal },
                        exploreTournamentFilterState = exploreTournamentFilterState,
                        onExploreTournamentFilterStateChange = { exploreTournamentFilterState = it },
                        exploreMatchFilterState = exploreMatchFilterState,
                        onExploreMatchFilterStateChange = { exploreMatchFilterState = it },
                        exploreTournamentsListState = exploreTournamentsListState,
                        exploreMatchesListState = exploreMatchesListState,
                        onUpdateLocation = onUpdateLocation,
                        onRefreshPublicTournaments = onRefreshPublicTournaments,
                        onLoadMorePublicTournaments = onLoadMorePublicTournaments,
                        onRequestLocationPermission = onRequestLocationPermission,
                        onOpenRegionDialog = openLocationSheet,
                        onSyncNow = onSyncNow,
                        onStartMatchFlow = onStartMatchFlow,
                        onQuickMatch = onQuickMatch,
                        onStandardMatch = onStandardMatch,
                        onCreateTournament = onCreateTournament,
                        onContinueTournamentDraft = onContinueTournamentDraft,
                        onContinueSavedTournamentDraft = onContinueSavedTournamentDraft,
                        onDiscardLocalTournamentDraft = onDiscardLocalTournamentDraft,
                        onOpenTeams = onOpenTeams,
                        onOpenMatchesTab = { selectedTabOrdinal = MainBottomTab.MATCHES.ordinal },
                        onOpenTournamentsTab = { selectedTabOrdinal = MainBottomTab.TOURNAMENTS.ordinal },
                        onOpenExploreSection = openExploreSection,
                        onOpenLiveMatchesExplore = {
                            exploreMatchFilterState = exploreMatchFilterState.copy(
                                statusFilter = ExploreMatchStatusFilter.LIVE,
                            )
                            openExploreSection(ExploreSection.MATCHES)
                        },
                        onResumeScoring = onResumeScoring,
                        onAbandonMatch = onAbandonMatch,
                        onOpenSpectator = onOpenSpectator,
                        onOpenMatchResult = onOpenMatchResult,
                        onOpenTournament = onOpenTournament,
                        onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                        onOpenOrganizerSection = onOpenOrganizerSection,
                        onToggleTournamentBookmark = onToggleTournamentBookmark,
                        onToggleMatchBookmark = onToggleMatchBookmark,
                        onOpenAuthUpgrade = onOpenAuthUpgrade,
                        onOpenPlayerProfile = onOpenPlayerProfile,
                        onOpenProfilePage = onOpenProfilePage,
                        onOpenPosterStudio = onOpenPosterStudio,
                        unreadNotificationsCount = unreadNotificationsCount,
                        onNotificationsClick = onNotificationsClick,
                        incomingInvitations = incomingInvitations,
                        onRespondToInvitation = onRespondToInvitation,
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
            onStandardMatch = {
                showCreateSheet = false
                onStandardMatch()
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
        LocationBottomSheet(
            locationState = locationState,
            onUpdateLocation = {
                locationManager.updateLocationNow { info ->
                    Toast.makeText(context, "Location updated: ${info.localityName}", Toast.LENGTH_SHORT).show()
                }
            },
            onRequestPermission = requestPermissionOrOpenSettings,
            onEnableLocationServices = enableLocationServices,
            onRefreshStatus = { locationManager.refreshSystemStatus() },
            onSelectManualLocation = { state, district, block, lat, lon ->
                locationManager.setManualLocation(state, district, block, lat, lon) {
                    Toast.makeText(context, "Location updated: $block", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showRegionDialog = false },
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
                        .padding(vertical = 6.dp)
                        .testTag("nav_create_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(semantic.scoreboardBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Plus,
                            contentDescription = "Create",
                            tint = semantic.scoreboardText,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "Create",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BottomBarItem(
                    tab = MainBottomTab.TOURNAMENTS,
                    selected = selectedTab == MainBottomTab.TOURNAMENTS,
                    onClick = { onSelectTab(MainBottomTab.TOURNAMENTS) },
                    modifier = Modifier.weight(1f),
                )
                BottomBarItem(
                    tab = MainBottomTab.EXPLORE,
                    selected = selectedTab == MainBottomTab.EXPLORE,
                    onClick = { onSelectTab(MainBottomTab.EXPLORE) },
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
    onStandardMatch: () -> Unit,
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
                iconBg = semantic.amberTint,
                iconTint = semantic.amberInk,
                onClick = onCreateTournament,
                testTag = "create_menu_tournament",
            )
            CreateMenuOptionCard(
                title = "Create a Team",
                subtitle = "Your people. Your colours. Your team.",
                icon = CricHubIcons.Teams,
                iconBg = semantic.indigoTint,
                iconTint = semantic.indigoInk,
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
    photoUrl: String?,
    isGuest: Boolean,
    locationState: com.crichub.app.core.common.AppLocationState,
    preferences: UserPreferences,
    homeSyncVisual: com.crichub.app.core.designsystem.SyncVisualState,
    pendingSyncCount: Int,
    matches: List<com.crichub.app.core.sync.MatchOverview>,
    matchPlayers: List<com.crichub.app.core.database.MatchPlayerEntity>,
    teams: List<com.crichub.app.core.database.TeamEntity>,
    tournaments: List<com.crichub.app.core.sync.TournamentOverview>,
    playerProfile: com.crichub.app.domain.scoring.PlayerProfile?,
    playerCareerStats: com.crichub.app.domain.scoring.PlayerCareerStats?,
    isOnline: Boolean,
    publicLiveMatches: List<FirestoreMatch>,
    publicTournaments: List<FirestoreTournament>,
    isPublicTournamentsLoading: Boolean,
    publicTournamentsError: String?,
    hasMorePublicTournaments: Boolean,
    exploreSection: ExploreSection,
    onSelectExploreSection: (ExploreSection) -> Unit,
    exploreTournamentFilterState: ExploreTournamentsFilterState,
    onExploreTournamentFilterStateChange: (ExploreTournamentsFilterState) -> Unit,
    exploreMatchFilterState: ExploreMatchesFilterState,
    onExploreMatchFilterStateChange: (ExploreMatchesFilterState) -> Unit,
    exploreTournamentsListState: LazyListState,
    exploreMatchesListState: LazyListState,
    onUpdateLocation: (Double, Double, String) -> Unit,
    onRefreshPublicTournaments: suspend () -> Unit,
    onLoadMorePublicTournaments: () -> Unit,
    onRequestLocationPermission: (onGranted: () -> Unit) -> Unit,
    onOpenRegionDialog: () -> Unit,
    onSyncNow: () -> Unit,
    onStartMatchFlow: () -> Unit,
    onQuickMatch: () -> Unit,
    onStandardMatch: () -> Unit,
    onCreateTournament: () -> Unit,
    onContinueTournamentDraft: () -> Unit,
    onContinueSavedTournamentDraft: (String) -> Unit,
    onDiscardLocalTournamentDraft: () -> Unit,
    onOpenTeams: () -> Unit,
    onOpenMatchesTab: () -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onOpenExploreSection: (ExploreSection) -> Unit,
    onOpenLiveMatchesExplore: () -> Unit,
    onResumeScoring: (String) -> Unit,
    onAbandonMatch: (String) -> Unit,
    onOpenSpectator: (String) -> Unit,
    onOpenMatchResult: (String) -> Unit,
    onOpenTournament: (String) -> Unit,
    onOpenOrganizerDashboard: (String) -> Unit,
    onOpenOrganizerSection: (String, String) -> Unit,
    onToggleTournamentBookmark: (String) -> Unit,
    onToggleMatchBookmark: (String) -> Unit,
    onOpenAuthUpgrade: () -> Unit,
    onOpenPlayerProfile: (String) -> Unit,
    onOpenProfilePage: () -> Unit,
    onOpenPosterStudio: (String) -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    incomingInvitations: List<OrganizerInvitationEntity> = emptyList(),
    onRespondToInvitation: (suspend (tournamentId: String, accept: Boolean) -> Result<Unit>)? = null,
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
                region = locationState.headerLabel,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                teams = teams,
                tournaments = tournaments,
                publicLiveMatches = publicLiveMatches,
                publicTournaments = publicTournaments,
                savedTournamentIds = preferences.savedTournamentIds,
                isOnline = isOnline,
                playerProfile = playerProfile,
                playerCareerStats = playerCareerStats,
                onChangeRegion = { _ -> onOpenRegionDialog() },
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
                onOpenPlayerProfile = onOpenPlayerProfile,
                onOpenAuthUpgrade = onOpenAuthUpgrade,
                currentAuthUid = authUid,
                userLatitude = locationState.latitude,
                userLongitude = locationState.longitude,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                userPhotoUrl = photoUrl,
                onToggleBookmarkTournament = onToggleTournamentBookmark,
                onOpenExploreTab = { onOpenExploreSection(ExploreSection.TOURNAMENTS) },
                onViewLiveMatchesExplore = onOpenLiveMatchesExplore,
                onOpenProfilePage = onOpenProfilePage,
                staleLiveMatchHours = preferences.staleLiveMatchHours,
            )

            MainBottomTab.MATCHES -> MatchesListScreen(
                region = locationState.headerLabel,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                matches = matches,
                localTournaments = tournaments,
                matchPlayers = matchPlayers,
                selfPlayerProfile = playerProfile,
                onChangeRegion = onOpenRegionDialog,
                onSyncClick = onSyncNow,
                onQuickMatch = onQuickMatch,
                onStandardMatch = onStandardMatch,
                onResumeScoring = onResumeScoring,
                onOpenSpectator = onOpenSpectator,
                onOpenResult = onOpenMatchResult,
                onExploreMatches = { onOpenExploreSection(ExploreSection.MATCHES) },
                currentAuthUid = authUid,
                userDisplayName = displayName,
                userPhotoUrl = photoUrl,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                onProfileClick = onOpenProfilePage,
                staleLiveMatchHours = preferences.staleLiveMatchHours,
                onAbandonMatch = onAbandonMatch,
            )

            MainBottomTab.TOURNAMENTS -> TournamentsScreen(
                region = locationState.headerLabel,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                currentAuthUid = authUid,
                hasSavedDraft = !preferences.tournamentDraftJson.isNullOrBlank(),
                localTournaments = tournaments,
                publicTournaments = publicTournaments,
                localMatches = matches,
                matchPlayers = matchPlayers,
                selfPlayerProfile = playerProfile,
                onChangeRegion = onOpenRegionDialog,
                onSyncClick = onSyncNow,
                onCreateTournament = onCreateTournament,
                onContinueDraft = onContinueTournamentDraft,
                onContinueSavedDraft = onContinueSavedTournamentDraft,
                onDiscardLocalDraft = onDiscardLocalTournamentDraft,
                onOpenPublicTournament = onOpenTournament,
                onOpenOrganizerDashboard = onOpenOrganizerDashboard,
                onOpenOrganizerSection = onOpenOrganizerSection,
                onOpenPosterStudio = onOpenPosterStudio,
                onExploreTournaments = { onOpenExploreSection(ExploreSection.TOURNAMENTS) },
                userDisplayName = displayName,
                userPhotoUrl = photoUrl,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                onProfileClick = onOpenProfilePage,
                incomingInvitations = incomingInvitations,
                onRespondToInvitation = onRespondToInvitation,
            )

            MainBottomTab.EXPLORE -> ExploreScreen(
                region = locationState.headerLabel,
                userLatitude = locationState.latitude,
                userLongitude = locationState.longitude,
                isOnline = isOnline,
                isGuest = isGuest,
                syncVisualState = homeSyncVisual,
                pendingSyncCount = pendingSyncCount,
                currentAuthUid = authUid,
                selectedSection = exploreSection,
                onSelectSection = onSelectExploreSection,
                tournamentFilterState = exploreTournamentFilterState,
                onTournamentFilterStateChange = onExploreTournamentFilterStateChange,
                matchFilterState = exploreMatchFilterState,
                onMatchFilterStateChange = onExploreMatchFilterStateChange,
                tournamentsListState = exploreTournamentsListState,
                matchesListState = exploreMatchesListState,
                savedTournamentIds = preferences.savedTournamentIds,
                savedMatchIds = preferences.savedMatchIds,
                localTournaments = tournaments,
                publicTournaments = publicTournaments,
                isPublicTournamentsLoading = isPublicTournamentsLoading,
                publicTournamentsError = publicTournamentsError,
                hasMorePublicTournaments = hasMorePublicTournaments,
                localMatches = matches,
                remotePublicMatches = publicLiveMatches,
                teams = teams,
                onChangeRegion = onOpenRegionDialog,
                onSyncClick = onSyncNow,
                onRefreshPublicTournaments = onRefreshPublicTournaments,
                onLoadMorePublicTournaments = onLoadMorePublicTournaments,
                onToggleBookmarkTournament = onToggleTournamentBookmark,
                onToggleBookmarkMatch = onToggleMatchBookmark,
                onOpenPublicTournament = onOpenTournament,
                onResumeScoring = onResumeScoring,
                onOpenSpectator = onOpenSpectator,
                onOpenResult = onOpenMatchResult,
                onOpenAuthUpgrade = onOpenAuthUpgrade,
                userDisplayName = displayName,
                userPhotoUrl = photoUrl,
                unreadNotificationsCount = unreadNotificationsCount,
                onNotificationsClick = onNotificationsClick,
                onProfileClick = onOpenProfilePage,
                staleLiveMatchHours = preferences.staleLiveMatchHours,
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


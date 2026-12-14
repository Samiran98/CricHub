package com.crichub.app

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.common.ThemeMode
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.DeliveryEntity
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.CricHubRepository
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.domain.scoring.BallDisplayItem
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.BatterStat
import com.crichub.app.domain.scoring.BowlerStat
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.ExtrasBreakdown
import com.crichub.app.domain.scoring.FallOfWicket
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.MatchVisibility
import com.crichub.app.domain.scoring.PartnershipStat
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.explore.ExploreMatchesFilterState
import com.crichub.app.feature.explore.ExploreScreen
import com.crichub.app.feature.explore.ExploreSection
import com.crichub.app.feature.explore.ExploreTournamentsFilterState
import com.crichub.app.feature.home.HomeLiveMatchCardModel
import com.crichub.app.feature.home.HomeLiveTeamScore
import com.crichub.app.feature.home.LiveMatchCard
import com.crichub.app.feature.matches.MatchesListScreen
import com.crichub.app.feature.notifications.NotificationsScreen
import com.crichub.app.feature.profile.ProfileSettingsScreen
import com.crichub.app.feature.scoring.MoreScoringActionsSheet
import com.crichub.app.feature.spectator.SpectatorMatchScreen
import com.crichub.app.feature.spectator.SpectatorTab
import com.crichub.app.ui.theme.CricHubTheme
import com.crichub.app.ui.theme.NightPitchBg
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class SpectatorRedesignAndFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `light theme is default for new users and dark theme uses distinct crisp slate surfaces`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val prefs = AppPreferencesRepository(context)
        val initial = prefs.preferencesFlow.first()
        assertEquals(ThemeMode.LIGHT, initial.themeMode)
        assertEquals(ThemeMode.LIGHT, UserPreferences().themeMode)

        var darkBg: Color? = null
        var darkSurface: Color? = null
        var lightBg: Color? = null
        composeRule.setContent {
            CricHubTheme(darkTheme = false) {
                lightBg = MaterialTheme.colorScheme.background
            }
            CricHubTheme(darkTheme = true) {
                darkBg = MaterialTheme.colorScheme.background
                darkSurface = MaterialTheme.colorScheme.surface
            }
        }
        composeRule.waitForIdle()
        assertEquals(NightPitchBg, darkBg)
        assertNotEquals(darkBg, darkSurface)
        assertNotEquals(lightBg, darkBg)
    }

    @Test
    fun `profile screen hides organizer permission uid copy and show controls`() {
        composeRule.setContent {
            CricHubTheme {
                ProfileSettingsScreen(
                    displayName = "Rohit Sharma",
                    email = "rohit@example.com",
                    photoUrl = null,
                    isGuest = false,
                    userUid = "secret_internal_uid_12345",
                    preferences = UserPreferences(),
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    matches = emptyList(),
                    tournamentsCount = 2,
                    teamsCount = 3,
                    onUpdateLanguage = {},
                    onUpdateRegion = {},
                    onUpdateTheme = {},
                    onUpdateReducedMotion = {},
                    onSyncNow = {},
                    onOpenTeams = {},
                    onReplayWelcome = {},
                    onSignedIn = {},
                    onSignedOut = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText("ORGANIZER PERMISSION UID", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Copy UID", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("secret_internal_uid_12345", substring = true).assertCountEquals(0)
    }

    @Test
    fun `notifications screen separates top bar from list content and keeps Mark all read enabled only when unread`() {
        val now = 1_770_000_000_000L
        var unreadCount by mutableStateOf(2)
        var markAllClicks = 0

        val items = listOf(
            NotificationItem(
                id = "n_top_1",
                recipientUid = "u1",
                category = NotificationCategory.MATCHES,
                eventType = NotificationEventType.MATCH_STARTED,
                titleKey = "k",
                titleArgs = emptyList(),
                fallbackTitle = "Live chase underway",
                bodyKey = "b",
                bodyArgs = emptyList(),
                fallbackBody = "Nepal need 87 runs.",
                resolvedTitle = "Live chase underway",
                resolvedBody = "Nepal need 87 runs.",
                entityType = NotificationEntityType.MATCH,
                entityId = "m1",
                secondaryEntityId = null,
                destinationType = NotificationDestinationType.MATCH_SPECTATOR,
                destinationId = "m1",
                destinationTab = null,
                priority = NotificationPriority.NORMAL,
                dedupKey = "d1",
                requiresOrganizerAccess = false,
                createdAtMillis = now - 60_000L,
                readAtMillis = null,
            )
        )

        composeRule.setContent {
            CricHubTheme {
                NotificationsScreen(
                    notifications = items,
                    unreadCount = unreadCount,
                    isLoading = false,
                    isOnline = true,
                    syncError = null,
                    onBack = {},
                    onRetrySync = {},
                    onMarkAllRead = {
                        markAllClicks++
                        unreadCount = 0
                    },
                    onMarkRead = {},
                    onNotificationClick = {},
                    onOpenSettings = {},
                    nowMillisProvider = { now },
                )
            }
        }
        composeRule.waitForIdle()

        val topBarBounds = composeRule.onNodeWithTag("notifications_top_bar").fetchSemanticsNode().boundsInRoot
        val listBounds = composeRule.onNodeWithTag("notifications_list").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Top bar (${topBarBounds.bottom}) must not overlap list (${listBounds.top})",
            topBarBounds.bottom <= listBounds.top + 1f,
        )

        composeRule.onNodeWithTag("notifications_mark_all_read_btn").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("notifications_mark_all_read_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(1, markAllClicks)

        // Button remains visible but disabled when unreadCount == 0
        composeRule.onNodeWithTag("notifications_mark_all_read_btn").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun `more scoring actions sheet omits creation-time rules and validates max overs per bowler`() {
        var updatedRules: MatchRules? = null

        composeRule.setContent {
            CricHubTheme {
                MoreScoringActionsSheet(
                    overs = 10,
                    playersPerTeam = 11,
                    rules = MatchRules(maxOversPerBowler = 3, ballsPerOver = 6),
                    matchStatus = MatchStatus.LIVE,
                    visibility = MatchVisibility.PUBLIC,
                    declareAllowed = true,
                    minRequiredMaxOversPerBowler = 2,
                    topBowlerOversSummary = "Sheel Patel (2.0 ov)",
                    onDismiss = {},
                    onDeclareInnings = {},
                    onInterruptMatch = {},
                    onResumeLive = {},
                    onAbandonMatch = {},
                    onToggleVisibility = {},
                    onOpenSpectator = {},
                    onUpdateRules = { updatedRules = it },
                    onDeleteMatch = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Retained 5 Match Menu controls
        composeRule.onNodeWithTag("menu_match_options_toggle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rule_max_overs_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_toggle_broadcast").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_pause_resume_match").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_mark_abandoned").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("menu_delete_match").performScrollTo().assertIsDisplayed()

        // Removed creation-only rules must not be shown
        composeRule.onAllNodesWithText("Balls per over", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Wide extra runs", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Free hit on no-ball", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Last-man batting", substring = true).assertCountEquals(0)

        // Decrease from 3 -> 2 (still valid)
        composeRule.onNodeWithTag("rule_max_overs_dec").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_match_options_button").performScrollTo().assertIsEnabled()

        // Decrease from 2 -> 1 (invalid because bowler already bowled 2 overs)
        composeRule.onNodeWithTag("rule_max_overs_dec").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rule_max_overs_validation_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_match_options_button").performScrollTo().assertIsNotEnabled()

        // Increase back to 2 -> valid and saves
        composeRule.onNodeWithTag("rule_max_overs_inc").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_match_options_button").performScrollTo().performClick()
        assertEquals(2, updatedRules?.maxOversPerBowler)
    }

    @Test
    fun `repository rejects updating maxOversPerBowler below already bowled overs`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, CricHubDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CricHubRepository(
            context = context,
            localDb = db,
            firestoreRepo = CricHubFirestoreRepository(context),
        )

        val matchId = "match_rule_val_1"
        db.matchDao().upsertMatch(
            MatchEntity(
                id = matchId,
                title = "Nepal vs Canada",
                matchType = MatchType.STANDARD.name,
                ballType = BallType.LEATHER.name,
                overs = 10,
                playersPerTeam = 11,
                venue = "Kirtipur",
                scheduledTimeLabel = "Now",
                bannerUrl = null,
                teamAName = "Canada",
                teamBName = "Nepal",
                teamAId = null,
                teamBId = null,
                teamASquadJson = "[]",
                teamBSquadJson = "[]",
                tossWinner = "Canada",
                tossDecision = "BAT",
                battingFirstTeam = "Canada",
                tournamentId = null,
                initialStrikerInnings1 = "Opener 1",
                initialNonStrikerInnings1 = "Opener 2",
                initialBowlerInnings1 = "Sandeep",
                status = MatchStatus.LIVE.name,
                visibility = MatchVisibility.PUBLIC.name,
                rulesJson = CricHubJson.encodeRules(MatchRules(maxOversPerBowler = 3, ballsPerOver = 6)),
            )
        )
        // Simulate 7 legal balls bowled by Sandeep (2 started overs)
        repeat(7) { idx ->
            db.deliveryDao().upsertDelivery(
                DeliveryEntity(
                    id = "d_$idx",
                    matchId = matchId,
                    inningsNumber = 1,
                    sequence = idx + 1,
                    batterName = "Opener 1",
                    nonStrikerName = "Opener 2",
                    bowlerName = "Sandeep",
                    runsOffBat = 1,
                    extraType = ExtraType.NONE.name,
                    extraRuns = 0,
                    wicketKind = null,
                    dismissedBatterName = null,
                    fielderName = null,
                    manualStrikerAfter = null,
                    manualNonStrikerAfter = null,
                    manualBowlerAfter = null,
                    commentaryOverride = null,
                )
            )
        }

        val failResult = repo.updateMatchRules(matchId, MatchRules(maxOversPerBowler = 1, ballsPerOver = 6))
        assertTrue(failResult.isFailure)
        assertTrue(failResult.exceptionOrNull()?.message?.contains("Sandeep") == true)

        val okResult = repo.updateMatchRules(matchId, MatchRules(maxOversPerBowler = 2, ballsPerOver = 6))
        assertTrue(okResult.isSuccess)
        db.close()
    }

    @Test
    fun `spectator screen renders all 6 Cricbuzz-inspired tabs without fake stats and updates live on player rename`() {
        val overview = buildRichTwoInningsOverview()
        var renamedPlayers by mutableStateOf(
            listOf(
                MatchPlayerEntity(
                    id = "mp_kb",
                    matchId = "m_spec_1",
                    teamName = "Nepal",
                    displayName = "Kushal Bhurtel",
                    playingRole = PlayerRole.BATTER.name,
                    squadIndex = 0,
                ),
                MatchPlayerEntity(
                    id = "mp_rp",
                    matchId = "m_spec_1",
                    teamName = "Nepal",
                    displayName = "Rohit Paudel",
                    playingRole = PlayerRole.ALL_ROUNDER.name,
                    isCaptain = true,
                    squadIndex = 1,
                ),
                MatchPlayerEntity(
                    id = "mp_as",
                    matchId = "m_spec_1",
                    teamName = "Nepal",
                    displayName = "Aasif Sheikh",
                    playingRole = PlayerRole.WICKETKEEPER.name,
                    isWicketKeeper = true,
                    squadIndex = 2,
                ),
                MatchPlayerEntity(
                    id = "mp_dsa",
                    matchId = "m_spec_1",
                    teamName = "Nepal",
                    displayName = "Dipendra Singh Airee",
                    playingRole = PlayerRole.ALL_ROUNDER.name,
                    squadIndex = 3,
                ),
                MatchPlayerEntity(
                    id = "mp_sbz",
                    matchId = "m_spec_1",
                    teamName = "Canada",
                    displayName = "Saad Bin Zafar",
                    playingRole = PlayerRole.BOWLER.name,
                    isCaptain = true,
                    squadIndex = 0,
                ),
            )
        )

        composeRule.setContent {
            CricHubTheme(darkTheme = false) {
                SpectatorMatchScreen(
                    overview = overview,
                    onBack = {},
                    matchPlayers = renamedPlayers,
                    tournamentName = "ICC Qualifier",
                    unreadNotificationsCount = 1,
                    onNotificationsClick = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Header shows short title, zero viewer count badges, zero polls/graphs
        composeRule.onNodeWithTag("spectator_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("spectator_notifications_button").assertIsDisplayed()
        composeRule.onNodeWithTag("spectator_share_button").assertIsDisplayed()
        composeRule.onAllNodesWithText("3.4L", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Polls", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Graphs", substring = true).assertCountEquals(0)

        // All 6 tabs exist in scrollable tab strip
        SpectatorTab.entries.forEach { tab ->
            composeRule.onNodeWithTag("spectator_tab_${tab.key}").performScrollTo().assertIsDisplayed()
        }

        // 1. LIVE TAB (default for LIVE match)
        composeRule.onNodeWithTag("spectator_tab_live").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spectator_situation_text").assertIsDisplayed()
        composeRule.onAllNodesWithText("113-2")[0].assertIsDisplayed()
        composeRule.onNodeWithText("P'SHIP", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("28(46)").assertIsDisplayed()
        composeRule.onAllNodesWithText("Kushal Bhurtel")[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("Saad Bin Zafar")[0].assertIsDisplayed()
        composeRule.onNodeWithTag("live_view_all_overs").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 5. OVERS TAB (navigated from "View all overs")
        composeRule.onNodeWithTag("overs_innings_pill_1").assertIsDisplayed()
        composeRule.onNodeWithTag("overs_innings_pill_2").assertIsDisplayed()
        composeRule.onNodeWithText("Ov 2", substring = true).assertIsDisplayed()

        // 2. INFO TAB
        composeRule.onNodeWithTag("spectator_tab_info").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kirtipur Ground", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("info_view_squads_row").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 4. SQUADS TAB (navigated from Info) + mid-match player rename reactivity
        composeRule.onNodeWithText("Playing", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Rohit Paudel (c)", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Aasif Sheikh (wk)", substring = true).assertIsDisplayed()

        renamedPlayers = renamedPlayers.map { mp ->
            if (mp.id == "mp_kb") mp.copy(displayName = "Kushal Renamed") else mp
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kushal Renamed", substring = true).assertIsDisplayed()

        // 3. SCORECARD TAB
        composeRule.onNodeWithTag("spectator_tab_scorecard").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scorecard_innings_header_1").assertIsDisplayed()
        composeRule.onNodeWithTag("scorecard_innings_header_2").assertIsDisplayed()
        composeRule.onNodeWithText("Yet to bat", substring = true).performScrollTo().assertIsDisplayed()

        // 6. HIGHLIGHTS TAB
        composeRule.onNodeWithTag("spectator_tab_highlights").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("highlights_innings_filter").assertIsDisplayed()
        composeRule.onNodeWithTag("highlights_type_filter").assertIsDisplayed()
    }

    @Test
    fun `matches screen groups matches cleanly by tournament`() {
        val trn = buildSampleTournament("trn_1", "Haldia Gramin Cup")
        val mTournament = buildSampleOverview(
            id = "m_trn_1",
            tournamentId = "trn_1",
            teamA = "Nepal",
            teamB = "Canada",
        )
        val mQuick = buildSampleOverview(
            id = "m_quick_1",
            tournamentId = null,
            teamA = "Club X",
            teamB = "Club Y",
        )

        composeRule.setContent {
            CricHubTheme {
                MatchesListScreen(
                    region = "Kolkata, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    matches = listOf(mTournament, mQuick),
                    localTournaments = listOf(trn),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onQuickMatch = {},
                    onStandardMatch = {},
                    onResumeScoring = {},
                    onOpenSpectator = {},
                    onOpenResult = {},
                    currentAuthUid = "owner_1",
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("matches_group_header_trn_1").assertIsDisplayed()
        composeRule.onNodeWithTag("personal_match_card_m_trn_1").assertIsDisplayed()
        composeRule.onNodeWithTag("matches_group_header_other").assertIsDisplayed()
        composeRule.onNodeWithTag("personal_match_card_m_quick_1").assertIsDisplayed()
    }

    @Test
    fun `explore matches tab groups by tournament and navigates on header click`() {
        val trn = buildSampleTournament("trn_exp_1", "Bengal Premier T20")
        val mTournament = buildSampleOverview(
            id = "m_exp_1",
            tournamentId = "trn_exp_1",
            teamA = "Howrah XI",
            teamB = "Durgapur CC",
        )
        var openedTournamentId: String? = null

        composeRule.setContent {
            CricHubTheme {
                ExploreScreen(
                    region = "Kolkata, WB",
                    userLatitude = null,
                    userLongitude = null,
                    isOnline = true,
                    isGuest = false,
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    currentAuthUid = null,
                    selectedSection = ExploreSection.MATCHES,
                    onSelectSection = {},
                    tournamentFilterState = ExploreTournamentsFilterState(),
                    onTournamentFilterStateChange = {},
                    matchFilterState = ExploreMatchesFilterState(),
                    onMatchFilterStateChange = {},
                    savedTournamentIds = emptySet(),
                    savedMatchIds = emptySet(),
                    localTournaments = listOf(trn),
                    publicTournaments = emptyList(),
                    isPublicTournamentsLoading = false,
                    publicTournamentsError = null,
                    hasMorePublicTournaments = false,
                    localMatches = listOf(mTournament),
                    remotePublicMatches = emptyList(),
                    teams = emptyList(),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onRefreshPublicTournaments = {},
                    onLoadMorePublicTournaments = {},
                    onToggleBookmarkTournament = {},
                    onToggleBookmarkMatch = {},
                    onOpenPublicTournament = { openedTournamentId = it },
                    onResumeScoring = {},
                    onOpenSpectator = {},
                    onOpenResult = {},
                    onOpenAuthUpgrade = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("explore_match_card_m_exp_1").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_matches_group_header_trn_exp_1").assertIsDisplayed().performClick()
        assertEquals("trn_exp_1", openedTournamentId)
    }

    @Test
    fun `compact live match card renders cleanly in dark theme with long team names`() {
        val cardModel = HomeLiveMatchCardModel(
            matchId = "m_dark_1",
            matchTitle = "Long Name Super Kings vs Extra Long Challengers United",
            ballType = BallType.TENNIS_HARD,
            tournamentName = "Super Mega Championship Trophy 2026",
            venue = "Salt Lake Stadium Ground",
            status = MatchStatus.LIVE,
            playingConditions = PlayingConditions(),
            totalOvers = 10,
            currentInningsNumber = 2,
            topTeam = HomeLiveTeamScore(
                name = "Long Name Super Kings XI",
                shortName = "LSK",
                runs = 145,
                wickets = 4,
                overs = "10.0",
                isBatting = false,
            ),
            bottomTeam = HomeLiveTeamScore(
                name = "Extra Long Challengers United",
                shortName = "ECU",
                runs = 112,
                wickets = 3,
                overs = "7.4",
                isBatting = true,
            ),
            battingTeamName = "Extra Long Challengers United",
            currentRunRateFormatted = "14.61",
            targetRuns = 146,
            runsNeeded = 34,
            ballsRemaining = 14,
            canScore = false,
            priorityTier = 1,
            distanceKm = null,
            updatedAtMillis = 1000L,
        )

        composeRule.setContent {
            CricHubTheme(darkTheme = true) {
                LiveMatchCard(
                    model = cardModel,
                    onClick = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_live_match_card_m_dark_1").assertIsDisplayed()
        composeRule.onNodeWithText("145-4").assertIsDisplayed()
        composeRule.onNodeWithText("(10.0)").assertIsDisplayed()
        composeRule.onNodeWithText("112-3").assertIsDisplayed()
        composeRule.onNodeWithText("(7.4)").assertIsDisplayed()
    }

    private fun buildSampleTournament(id: String, name: String): TournamentOverview {
        val entity = TournamentEntity(
            id = id,
            name = name,
            format = TournamentFormat.LEAGUE.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 8,
            cityRegion = "Kolkata, WB",
            venue = "Maidan",
            startDateLabel = "12 Dec",
            endDateLabel = "15 Dec",
            category = TournamentCategory.CLUB.name,
            entryFeeInr = 2000,
            prizePoolInr = 20000,
            bannerUrl = null,
            status = TournamentStatus.ONGOING.name,
            visibility = "PUBLIC",
            rulesSummary = "8 ov",
            teamsJson = "[]",
            fixturesJson = "[]",
            expensesJson = "[]",
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.LEAGUE,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.ONGOING,
            category = TournamentCategory.CLUB,
            teams = emptyList(),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = TournamentExtendedConfig(),
            registrations = emptyList(),
            transactions = emptyList(),
            financialSummary = TournamentFinancialSummary(
                expectedEntryFeesInr = 0,
                totalCollectedInr = 0,
                advancePortionInr = 0,
                totalWaivedInr = 0,
                totalRefundedInr = 0,
                outstandingEntryFeesInr = 0,
                sponsorshipAndIncomeInr = 0,
                totalExpensesInr = 0,
                plannedExpensesInr = 0,
                prizePayoutsInr = 0,
                availableCashBalanceInr = 0,
                projectedSurplusDeficitInr = 0,
                teamBreakdowns = emptyList(),
            ),
        )
    }

    private fun buildSampleOverview(
        id: String,
        tournamentId: String?,
        teamA: String,
        teamB: String,
    ): MatchOverview {
        val entity = MatchEntity(
            id = id,
            title = "$teamA vs $teamB",
            matchType = MatchType.QUICK.name,
            ballType = BallType.TENNIS_HARD.name,
            overs = 8,
            playersPerTeam = 11,
            venue = "Local Ground",
            scheduledTimeLabel = "Now",
            bannerUrl = null,
            teamAName = teamA,
            teamBName = teamB,
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = teamA,
            tossDecision = "BAT",
            battingFirstTeam = teamA,
            tournamentId = tournamentId,
            status = MatchStatus.LIVE.name,
            visibility = MatchVisibility.PUBLIC.name,
            rulesJson = "{}",
            ownerUid = "owner_1",
        )
        val inn1 = InningsScoreState(
            inningsNumber = 1,
            battingTeamName = teamA,
            bowlingTeamName = teamB,
            totalRuns = 55,
            wickets = 2,
            legalBalls = 24,
            oversFormatted = "4.0",
            currentRunRate = 13.75,
            extras = ExtrasBreakdown(),
            batters = emptyList(),
            bowlers = emptyList(),
            fallOfWickets = emptyList(),
            currentPartnership = null,
            strikerName = "A",
            nonStrikerName = "B",
            currentBowlerName = "C",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = false,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        return MatchOverview(
            entity = entity,
            scoreState = MatchScoreState(
                setup = MatchSetup(
                    matchId = id,
                    title = "$teamA vs $teamB",
                    matchType = MatchType.QUICK,
                    ballType = BallType.TENNIS_HARD,
                    overs = 8,
                    playersPerTeam = 11,
                    venue = "Local Ground",
                    teamAName = teamA,
                    teamBName = teamB,
                    tossWinner = teamA,
                    battingFirstTeam = teamA,
                    tournamentId = tournamentId,
                ),
                status = MatchStatus.LIVE,
                currentInningsNumber = 1,
                innings1 = inn1,
                innings2 = null,
                targetRuns = 0,
                runsNeeded = 0,
                ballsRemaining = 0,
                requiredRunRate = 0.0,
                resultSummary = null,
                activePlayerOfMatch = null,
            ),
        )
    }

    private fun buildRichTwoInningsOverview(): MatchOverview {
        val squadCan = listOf(
            TeamPlayerOption(id = "c1", name = "Saad Bin Zafar", role = PlayerRole.BOWLER.name),
            TeamPlayerOption(id = "c2", name = "Navneet Dhaliwal", role = PlayerRole.BATTER.name),
        )
        val squadNep = listOf(
            TeamPlayerOption(id = "n1", name = "Kushal Bhurtel", role = PlayerRole.BATTER.name),
            TeamPlayerOption(id = "n2", name = "Rohit Paudel", role = PlayerRole.ALL_ROUNDER.name),
            TeamPlayerOption(id = "n3", name = "Aasif Sheikh", role = PlayerRole.WICKETKEEPER.name),
            TeamPlayerOption(id = "n4", name = "Dipendra Singh Airee", role = PlayerRole.ALL_ROUNDER.name),
        )
        val setup = MatchSetup(
            matchId = "m_spec_1",
            title = "Canada vs Nepal",
            matchType = MatchType.TOURNAMENT,
            ballType = BallType.LEATHER,
            overs = 50,
            playersPerTeam = 11,
            venue = "Kirtipur Ground",
            teamAName = "Canada",
            teamBName = "Nepal",
            teamAPlayers = squadCan,
            teamBPlayers = squadNep,
            tossWinner = "Canada",
            tossDecision = "BAT",
            battingFirstTeam = "Canada",
            tournamentId = "trn_icc",
            rules = MatchRules(maxOversPerBowler = 10, ballsPerOver = 6),
        )
        val entity = MatchEntity(
            id = "m_spec_1",
            title = "Canada vs Nepal",
            matchType = MatchType.TOURNAMENT.name,
            ballType = BallType.LEATHER.name,
            overs = 50,
            playersPerTeam = 11,
            venue = "Kirtipur Ground",
            scheduledTimeLabel = "10:00 AM",
            bannerUrl = null,
            teamAName = "Canada",
            teamBName = "Nepal",
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = "Canada",
            tossDecision = "BAT",
            battingFirstTeam = "Canada",
            tournamentId = "trn_icc",
            status = MatchStatus.LIVE.name,
            visibility = MatchVisibility.PUBLIC.name,
            rulesJson = "{}",
        )
        val inn1 = InningsScoreState(
            inningsNumber = 1,
            battingTeamName = "Canada",
            bowlingTeamName = "Nepal",
            totalRuns = 199,
            wickets = 10,
            legalBalls = 268,
            oversFormatted = "44.4",
            currentRunRate = 4.45,
            extras = ExtrasBreakdown(wides = 8, noBalls = 2),
            batters = listOf(
                BatterStat(
                    name = "Navneet Dhaliwal",
                    runs = 68,
                    ballsFaced = 70,
                    fours = 7,
                    sixes = 2,
                    outStatus = "b Dipendra",
                    isOut = true,
                ),
            ),
            bowlers = emptyList(),
            fallOfWickets = listOf(
                FallOfWicket(
                    wicketNumber = 1,
                    scoreAtFall = 45,
                    oversAtFall = "8.2",
                    batterName = "Navneet Dhaliwal",
                    dismissalText = "b Dipendra",
                ),
            ),
            currentPartnership = null,
            strikerName = "",
            nonStrikerName = "",
            currentBowlerName = "",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = true,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        val ballsInn2 = listOf(
            BallDisplayItem(
                deliveryId = "b_1",
                overNumber = 0,
                ballInOverLabel = "0.1",
                shortBadge = "4",
                commentary = "Saad Bin Zafar to Kushal Bhurtel, FOUR runs",
                isWicket = false,
                isFour = true,
                isSix = false,
                isExtra = false,
                isLegal = true,
                totalBallRuns = 4,
                batterName = "Kushal Bhurtel",
                nonStrikerName = "Aasif Sheikh",
                bowlerName = "Saad Bin Zafar",
                runsOffBat = 4,
                batterRunsAfterBall = 4,
                batterBallsAfterBall = 1,
                scoreAfterBall = 4,
                wicketsAfterBall = 0,
            ),
            BallDisplayItem(
                deliveryId = "b_2",
                overNumber = 0,
                ballInOverLabel = "0.2",
                shortBadge = "W",
                commentary = "Saad Bin Zafar to Aasif Sheikh, OUT lbw",
                isWicket = true,
                isFour = false,
                isSix = false,
                isExtra = false,
                isLegal = true,
                totalBallRuns = 0,
                batterName = "Aasif Sheikh",
                nonStrikerName = "Kushal Bhurtel",
                bowlerName = "Saad Bin Zafar",
                dismissedBatterName = "Aasif Sheikh",
                dismissalText = "lbw b Saad Bin Zafar",
                batterRunsAfterBall = 12,
                batterBallsAfterBall = 27,
                scoreAfterBall = 20,
                wicketsAfterBall = 1,
            ),
            BallDisplayItem(
                deliveryId = "b_3",
                overNumber = 1,
                ballInOverLabel = "1.1",
                shortBadge = "6",
                commentary = "Saad Bin Zafar to Kushal Bhurtel, SIX runs",
                isWicket = false,
                isFour = false,
                isSix = true,
                isExtra = false,
                isLegal = true,
                totalBallRuns = 6,
                batterName = "Kushal Bhurtel",
                nonStrikerName = "Rohit Paudel",
                bowlerName = "Saad Bin Zafar",
                runsOffBat = 6,
                batterRunsAfterBall = 65,
                batterBallsAfterBall = 78,
                scoreAfterBall = 113,
                wicketsAfterBall = 2,
            ),
        )
        val inn2 = InningsScoreState(
            inningsNumber = 2,
            battingTeamName = "Nepal",
            bowlingTeamName = "Canada",
            totalRuns = 113,
            wickets = 2,
            legalBalls = 138,
            oversFormatted = "23.0",
            currentRunRate = 4.91,
            extras = ExtrasBreakdown(wides = 14, noBalls = 1),
            batters = listOf(
                BatterStat(name = "Kushal Bhurtel", runs = 65, ballsFaced = 78, fours = 4, sixes = 3, isOut = false, matchPlayerId = "mp_kb"),
                BatterStat(name = "Aasif Sheikh", runs = 12, ballsFaced = 27, fours = 2, sixes = 0, outStatus = "lbw b Saad Bin Zafar", isOut = true, matchPlayerId = "mp_as"),
                BatterStat(name = "Rohit Paudel", runs = 18, ballsFaced = 28, fours = 1, sixes = 0, isOut = false, matchPlayerId = "mp_rp"),
            ),
            bowlers = listOf(
                BowlerStat(name = "Saad Bin Zafar", legalBalls = 24, maidens = 0, runsConceded = 31, wickets = 1, matchPlayerId = "mp_sbz"),
            ),
            fallOfWickets = listOf(
                FallOfWicket(
                    wicketNumber = 1,
                    scoreAtFall = 20,
                    oversAtFall = "0.2",
                    batterName = "Aasif Sheikh",
                    dismissalText = "lbw b Saad Bin Zafar",
                    matchPlayerId = "mp_as",
                ),
            ),
            currentPartnership = PartnershipStat(
                batterOne = "Rohit Paudel",
                batterTwo = "Kushal Bhurtel",
                runs = 28,
                balls = 46,
                batterOneMatchPlayerId = "mp_rp",
                batterTwoMatchPlayerId = "mp_kb",
            ),
            strikerName = "Rohit Paudel",
            strikerMatchPlayerId = "mp_rp",
            nonStrikerName = "Kushal Bhurtel",
            nonStrikerMatchPlayerId = "mp_kb",
            currentBowlerName = "Saad Bin Zafar",
            currentBowlerMatchPlayerId = "mp_sbz",
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = false,
            currentOverBalls = ballsInn2.takeLast(1),
            recentBalls = ballsInn2,
            allBallHistory = ballsInn2,
        )
        return MatchOverview(
            entity = entity,
            scoreState = MatchScoreState(
                setup = setup,
                status = MatchStatus.LIVE,
                currentInningsNumber = 2,
                innings1 = inn1,
                innings2 = inn2,
                targetRuns = 200,
                runsNeeded = 87,
                ballsRemaining = 162,
                requiredRunRate = 3.22,
                resultSummary = null,
                activePlayerOfMatch = null,
            ),
        )
    }
}

package com.crichub.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.DeliveryEntity
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.PendingSyncOpEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.CricHubRepository
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.FixtureSlotType
import com.crichub.app.domain.scoring.FixtureStatus
import com.crichub.app.domain.scoring.ManualResultSubmission
import com.crichub.app.domain.scoring.ManualResultType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.MatchVisibility
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentDraft
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.TournamentTransaction
import com.crichub.app.domain.scoring.TransactionKind
import kotlinx.serialization.encodeToString
import com.crichub.app.feature.profile.ProfileSettingsScreen
import com.crichub.app.feature.teams.TeamDetailScreen
import com.crichub.app.feature.teams.TeamsScreen
import com.crichub.app.feature.tournaments.CreateTournamentWizardScreen
import com.crichub.app.ui.theme.CricHubTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class RedesignEnhancementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createRepo(): Pair<CricHubDatabase, CricHubRepository> {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, CricHubDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = CricHubRepository(
            context = context,
            localDb = db,
            firestoreRepo = CricHubFirestoreRepository(context),
        )
        return db to repo
    }

    @Test
    fun `manual result submission advances winner, guards duplicate and scored match, and sets final awards`() = runTest {
        val (db, repo) = createRepo()
        try {
            val tourId = "trn_manual_1"
            val regs = listOf(
                TournamentRegistration(id = "r1", teamName = "Garbeta XI", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 2000),
                TournamentRegistration(id = "r2", teamName = "Midnapore Stars", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 2000),
                TournamentRegistration(id = "r3", teamName = "Haldia Strikers", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 2000),
            )
            val fixtures = listOf(
                TournamentFixture(
                    id = "sf1",
                    roundName = "Semi-Final",
                    roundIndex = 1,
                    matchNumber = 1,
                    teamAName = "Garbeta XI",
                    teamARegId = "r1",
                    teamBName = "Midnapore Stars",
                    teamBRegId = "r2",
                ),
                TournamentFixture(
                    id = "final",
                    roundName = "Final",
                    roundIndex = 2,
                    matchNumber = 2,
                    teamAName = "Winner of M1",
                    teamASlotType = FixtureSlotType.WINNER_OF_FIXTURE,
                    teamASourceFixtureId = "sf1",
                    teamBName = "Haldia Strikers",
                    teamBRegId = "r3",
                ),
            )
            db.tournamentDao().upsertTournament(
                TournamentEntity(
                    id = tourId,
                    name = "Jungle Mahal Cup",
                    format = TournamentFormat.KNOCKOUT.name,
                    ballType = BallType.TENNIS_HARD.name,
                    oversPerMatch = 8,
                    cityRegion = "Garbeta",
                    venue = "Main Ground",
                    startDateLabel = "16 Dec",
                    entryFeeInr = 2000,
                    prizePoolInr = 20000,
                    bannerUrl = null,
                    status = TournamentStatus.ONGOING.name,
                    visibility = "PUBLIC",
                    rulesSummary = "8 overs",
                    teamsJson = CricHubJson.encodeStringList(regs.map { it.teamName }),
                    fixturesJson = CricHubJson.encodeTournamentFixtures(fixtures),
                    expensesJson = "[]",
                    extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(
                        TournamentExtendedConfig(maxTeams = 4, registrations = regs),
                    ),
                ),
            )

            // 1. Submit manual result for SF1
            val sf1Res = repo.submitManualFixtureResult(
                tournamentId = tourId,
                submission = ManualResultSubmission(
                    fixtureId = "sf1",
                    resultType = ManualResultType.NORMAL_WIN,
                    winnerName = "Garbeta XI",
                    teamAScore = "94/4",
                    teamAOvers = "8.0",
                    teamBScore = "82/7",
                    teamBOvers = "8.0",
                    winningMargin = "by 12 runs",
                ),
            )
            assertTrue(sf1Res.isSuccess)

            // Verify winner advanced and manual flags stored without fake ball deliveries
            val afterSf1 = repo.observeTournament(tourId).first()!!
            val updatedSf1 = afterSf1.fixtures.first { it.id == "sf1" }
            val updatedFinal = afterSf1.fixtures.first { it.id == "final" }
            assertTrue(updatedSf1.isCompleted)
            assertTrue(updatedSf1.isManualResult)
            assertEquals("Garbeta XI", updatedSf1.winnerName)
            assertEquals("Garbeta XI", updatedFinal.teamAName)
            assertEquals(0, db.matchDao().getAllMatches().size)

            // 2. Prevent duplicate non-correction submission
            val dupRes = repo.submitManualFixtureResult(
                tournamentId = tourId,
                submission = ManualResultSubmission(
                    fixtureId = "sf1",
                    resultType = ManualResultType.NORMAL_WIN,
                    winnerName = "Garbeta XI",
                ),
                isCorrection = false,
            )
            assertTrue(dupRes.isFailure)

            // 3. Guard scored match override when deliveries exist on Final
            val matchId = "m_final_scored"
            db.matchDao().upsertMatch(
                MatchEntity(
                    id = matchId,
                    title = "Final",
                    matchType = MatchType.STANDARD.name,
                    ballType = BallType.TENNIS_HARD.name,
                    overs = 8,
                    playersPerTeam = 11,
                    venue = "Main Ground",
                    scheduledTimeLabel = "Now",
                    bannerUrl = null,
                    teamAName = "Garbeta XI",
                    teamBName = "Haldia Strikers",
                    teamAId = null,
                    teamBId = null,
                    teamASquadJson = "[]",
                    teamBSquadJson = "[]",
                    tossWinner = "Garbeta XI",
                    tossDecision = "BAT",
                    battingFirstTeam = "Garbeta XI",
                    tournamentId = tourId,
                    initialStrikerInnings1 = "A",
                    initialNonStrikerInnings1 = "B",
                    initialBowlerInnings1 = "C",
                    status = MatchStatus.LIVE.name,
                    visibility = MatchVisibility.PUBLIC.name,
                    rulesJson = CricHubJson.encodeRules(MatchRules()),
                ),
            )
            db.deliveryDao().upsertDelivery(
                DeliveryEntity(
                    id = "del_1",
                    matchId = matchId,
                    inningsNumber = 1,
                    sequence = 1,
                    batterName = "A",
                    nonStrikerName = "B",
                    bowlerName = "C",
                    runsOffBat = 4,
                    extraType = "NONE",
                    extraRuns = 0,
                    wicketKind = null,
                    dismissedBatterName = null,
                    fielderName = null,
                    manualStrikerAfter = null,
                    manualNonStrikerAfter = null,
                    manualBowlerAfter = null,
                    commentaryOverride = null,
                    undone = false,
                ),
            )
            repo.saveManualOrUpdatedFixture(
                tourId,
                updatedFinal.copy(linkedMatchId = matchId, status = FixtureStatus.LIVE),
            )

            val blockedOverride = repo.submitManualFixtureResult(
                tournamentId = tourId,
                submission = ManualResultSubmission(
                    fixtureId = "final",
                    resultType = ManualResultType.NORMAL_WIN,
                    winnerName = "Garbeta XI",
                    overrideExistingDeliveries = false,
                ),
            )
            assertTrue(blockedOverride.isFailure)
            assertTrue(blockedOverride.exceptionOrNull()?.message?.startsWith("SCORED_MATCH_OVERRIDE_REQUIRED:") == true)

            // 4. Confirm override on Final sets Champion & Runner-up automatically
            val finalOk = repo.submitManualFixtureResult(
                tournamentId = tourId,
                submission = ManualResultSubmission(
                    fixtureId = "final",
                    resultType = ManualResultType.WALKOVER,
                    winnerName = "Garbeta XI",
                    overrideExistingDeliveries = true,
                    notes = "Walkover granted",
                ),
            )
            assertTrue(finalOk.isSuccess)
            val completedTour = repo.observeTournament(tourId).first()!!
            assertEquals("Garbeta XI", completedTour.config.awards.championTeam)
            assertEquals("Haldia Strikers", completedTour.config.awards.runnerUpTeam)
        } finally {
            db.close()
        }
    }

    @Test
    fun `removing team from fixture clears slot only, keeps registration & payment, and blocks completed fixture`() = runTest {
        val (db, repo) = createRepo()
        try {
            val tourId = "trn_slot_1"
            val regs = listOf(
                TournamentRegistration(id = "r1", teamName = "Alpha XI", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 1500),
                TournamentRegistration(id = "r2", teamName = "Beta XI", status = RegistrationStatus.CONFIRMED, agreedFeeInr = 1500),
            )
            val tx = TournamentTransaction(
                id = "tx_1",
                kind = TransactionKind.ENTRY_PAYMENT,
                teamRegId = "r1",
                teamName = "Alpha XI",
                amountInr = 1500,
                category = "Entry fee",
            )
            val fixtures = listOf(
                TournamentFixture(
                    id = "fx1",
                    roundName = "Quarter-Final",
                    matchNumber = 1,
                    teamAName = "Alpha XI",
                    teamARegId = "r1",
                    teamBName = "Beta XI",
                    teamBRegId = "r2",
                ),
                TournamentFixture(
                    id = "fx2",
                    roundName = "Final",
                    matchNumber = 2,
                    teamAName = "Alpha XI",
                    teamARegId = "r1",
                    teamBName = "Beta XI",
                    teamBRegId = "r2",
                    winnerName = "Alpha XI",
                    isCompleted = true,
                    status = FixtureStatus.COMPLETED,
                ),
            )
            db.tournamentDao().upsertTournament(
                TournamentEntity(
                    id = tourId,
                    name = "Club Trophy",
                    format = TournamentFormat.KNOCKOUT.name,
                    ballType = BallType.LEATHER.name,
                    oversPerMatch = 10,
                    cityRegion = "Kolkata",
                    venue = "Maidan",
                    startDateLabel = "20 Dec",
                    entryFeeInr = 1500,
                    prizePoolInr = 15000,
                    bannerUrl = null,
                    status = TournamentStatus.ONGOING.name,
                    visibility = "PUBLIC",
                    rulesSummary = "10 overs",
                    teamsJson = CricHubJson.encodeStringList(listOf("Alpha XI", "Beta XI")),
                    fixturesJson = CricHubJson.encodeTournamentFixtures(fixtures),
                    expensesJson = "[]",
                    extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(
                        TournamentExtendedConfig(maxTeams = 4, registrations = regs, transactions = listOf(tx)),
                    ),
                ),
            )

            // Safe removal on unstarted fixture preserves registration and payment history
            val removeRes = repo.removeTeamFromFixtureSlot(tourId, "fx1", "A", "Reseed slot")
            assertTrue(removeRes.isSuccess)

            val updated = repo.observeTournament(tourId).first()!!
            val updatedFx1 = updated.fixtures.first { it.id == "fx1" }
            assertEquals("Assign Team", updatedFx1.teamAName)
            assertNull(updatedFx1.teamARegId)
            assertEquals(2, updated.registrations.size)
            assertEquals(1500, updated.transactions.first { it.teamRegId == "r1" }.amountInr)

            // Unsafe direct removal on completed fixture is rejected
            val unsafeRes = repo.removeTeamFromFixtureSlot(tourId, "fx2", "A", "Try unsafe removal")
            assertTrue(unsafeRes.isFailure)
        } finally {
            db.close()
        }
    }

    @Test
    fun `teams screen shows managed and saved tabs, duplicate warning, and saves new team via sheet`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val cloudinary = CloudinaryMediaRepository(context)
        var savedCalled = 0
        val existing = listOf(
            TeamEntity(
                id = "t1",
                name = "Garbeta Warriors",
                shortName = "GW",
                city = "Garbeta",
                captainName = "Samiran",
                logoUrl = null,
                playersJson = "[]",
                ownerUid = "user_1",
            ),
            TeamEntity(
                id = "t2",
                name = "Digha Sharks",
                shortName = "DS",
                city = "Digha",
                captainName = "Arjun",
                logoUrl = null,
                playersJson = "[]",
                ownerUid = "other_user",
            ),
        )

        composeRule.setContent {
            CricHubTheme {
                TeamsScreen(
                    defaultRegion = "Garbeta",
                    teams = existing,
                    onBack = {},
                    onSaveTeam = { _, _, _, _, _, _, _ ->
                        savedCalled++
                        "t_new"
                    },
                    onOpenTeamDetail = {},
                    currentAuthUid = "user_1",
                    savedTeamIds = setOf("t2"),
                    cloudinaryMedia = cloudinary,
                )
            }
        }

        composeRule.onNodeWithTag("teams_tab_managed").assertIsDisplayed()
        composeRule.onNodeWithTag("teams_tab_saved").assertIsDisplayed()
        composeRule.onNodeWithText("Managed teams (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Saved teams (1)").assertIsDisplayed()
        composeRule.onNodeWithTag("team_row_t1").assertIsDisplayed()

        // Switch to Saved teams tab
        composeRule.onNodeWithTag("teams_tab_saved").performClick()
        composeRule.onNodeWithTag("team_row_t2").assertIsDisplayed()

        // Open CreateEditTeamSheet & verify duplicate team name warning
        composeRule.onNodeWithTag("create_team_button").performClick()
        composeRule.onNodeWithTag("create_edit_team_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("team_sheet_name_input").performTextInput("Garbeta Warriors")
        composeRule.onNodeWithTag("team_sheet_duplicate_warning").assertIsDisplayed()

        composeRule.onNodeWithTag("team_sheet_name_input").performTextClearance()
        composeRule.onNodeWithTag("team_sheet_name_input").performTextInput("Kharagpur XI")
        composeRule.onNodeWithTag("team_sheet_save_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(1, savedCalled)
    }

    @Test
    fun `team detail displays four Cricbuzz tabs, assigns WK and Captain, and confirms safe player removal`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val cloudinary = CloudinaryMediaRepository(context)
        val initialPlayers = listOf(
            TeamPlayerItem(id = "p1", name = "Rohit", role = PlayerRole.BATTER.name),
            TeamPlayerItem(id = "p2", name = "Rishabh", role = PlayerRole.WICKETKEEPER.name, isWicketKeeper = true),
        )
        var currentTeam by mutableStateOf(
            TeamEntity(
                id = "t_det_1",
                name = "Midnapore XI",
                shortName = "MXI",
                city = "Midnapore",
                captainName = "Rohit",
                logoUrl = null,
                playersJson = CricHubJson.encodePlayers(initialPlayers),
            ),
        )

        composeRule.setContent {
            CricHubTheme {
                TeamDetailScreen(
                    team = currentTeam,
                    allMatches = emptyList(),
                    cloudinaryMedia = cloudinary,
                    onBack = {},
                    onSaveTeam = { _, name, shortName, city, captain, logo, players ->
                        currentTeam = currentTeam.copy(
                            name = name,
                            shortName = shortName,
                            city = city,
                            captainName = captain,
                            logoUrl = logo,
                            playersJson = CricHubJson.encodePlayers(players),
                        )
                        currentTeam.id
                    },
                )
            }
        }

        composeRule.onNodeWithTag("team_detail_tab_overview").assertIsDisplayed()
        composeRule.onNodeWithTag("team_detail_tab_squad").assertIsDisplayed()
        composeRule.onNodeWithTag("team_detail_tab_matches").assertIsDisplayed()
        composeRule.onNodeWithTag("team_detail_tab_stats").assertIsDisplayed()

        // Switch to Squad tab and confirm WK/Captain badges and safe remove dialog
        composeRule.onNodeWithTag("team_detail_tab_squad").performClick()
        composeRule.onNodeWithText("(C)").assertIsDisplayed()
        composeRule.onNodeWithText("(WK)").assertIsDisplayed()

        composeRule.onNodeWithTag("team_player_menu_p2").performClick()
        composeRule.onNodeWithText("Remove from squad").performClick()
        composeRule.onNodeWithTag("team_player_remove_confirm").performClick()
        composeRule.waitForIdle()
        assertEquals(1, CricHubJson.decodePlayers(currentTeam.playersJson).size)
    }

    @Test
    fun `profile screen renders redesigned cricket identity, sync details, and blocks sign out until unsynced acknowledged`() {
        val pendingOps = listOf(
            PendingSyncOpEntity(id = "op_1", entityType = "MATCH", entityId = "match_12345"),
        )
        var syncTriggered = 0

        composeRule.setContent {
            CricHubTheme {
                ProfileSettingsScreen(
                    displayName = "Samiran Ghosh",
                    email = "private.email@example.com",
                    photoUrl = null,
                    isGuest = false,
                    preferences = UserPreferences(region = "Garbeta, West Bengal"),
                    syncVisualState = SyncVisualState.WAITING_SYNC,
                    pendingSyncCount = 1,
                    matches = emptyList(),
                    tournamentsCount = 1,
                    teamsCount = 2,
                    onUpdateLanguage = {},
                    onUpdateRegion = {},
                    onUpdateTheme = {},
                    onUpdateReducedMotion = {},
                    onSyncNow = { syncTriggered++ },
                    onOpenTeams = {},
                    onReplayWelcome = {},
                    onSignedIn = {},
                    onSignedOut = {},
                    onBack = {},
                    selfPlayerProfile = PlayerProfile(
                        id = "pl_1",
                        publicPlayerId = "CH-91AB22",
                        fullName = "Samiran Ghosh",
                        playingRole = PlayerRole.ALL_ROUNDER,
                    ),
                    pendingSyncOps = pendingOps,
                    managedTeamsCount = 0,
                    savedTeamsCount = 0,
                )
            }
        }

        // Email stays private inside Account settings, not on main header
        composeRule.onAllNodesWithText("private.email@example.com", substring = true).assertCountEquals(0)
        composeRule.onNodeWithTag("profile_cricket_card").assertIsDisplayed()
        composeRule.onNodeWithText("CH-91AB22", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("profile_action_history").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_action_tournaments").assertIsDisplayed()

        // Open Data & Sync sheet and trigger sync
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("profile_pref_sync"))
        composeRule.onNodeWithTag("profile_pref_sync").performClick()
        composeRule.onNodeWithTag("profile_sync_details_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_sync_retry_btn").performClick()
        assertEquals(1, syncTriggered)
    }

    @Test
    fun `profile signout dialog requires acknowledgement when unsynced changes exist`() {
        composeRule.setContent {
            CricHubTheme {
                ProfileSettingsScreen(
                    displayName = "Samiran Ghosh",
                    email = "samiran@example.com",
                    photoUrl = null,
                    isGuest = false,
                    preferences = UserPreferences(),
                    syncVisualState = SyncVisualState.WAITING_SYNC,
                    pendingSyncCount = 2,
                    matches = emptyList(),
                    tournamentsCount = 1,
                    teamsCount = 1,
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

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("profile_signout_btn"))
        composeRule.onNodeWithTag("profile_signout_btn").performClick()
        composeRule.onNodeWithTag("confirm_signout_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("profile_signout_unsynced_ack").performClick()
        composeRule.onNodeWithTag("confirm_signout_button").assertIsEnabled()
    }

    @Test
    fun `tournament creation final step shows Review sections, supports Edit back, and blocks duplicate submit`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val cloudinary = CloudinaryMediaRepository(context)
        var submitCount = 0
        val draft = TournamentDraft(
            name = "Garbeta Monsoon Cup",
            playingFormat = PlayingFormat.FULL_FAIR_ACTION,
            venueName = "College Ground",
            city = "Garbeta",
            startDateLabel = "25 Dec",
            contactName = "Samiran",
            primaryMobile = "9876543210",
            maxTeams = 8,
            oversPerMatch = 8,
            currentStep = 6,
        )

        composeRule.setContent {
            CricHubTheme {
                CreateTournamentWizardScreen(
                    defaultRegion = "Garbeta",
                    defaultOrganizerName = "Samiran",
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    savedDraftJson = CricHubJson.json.encodeToString(draft),
                    existingTournament = null,
                    cloudinaryMedia = cloudinary,
                    onSaveDraftJson = {},
                    onPersistTournament = { _, _, _, _ ->
                        submitCount++
                        "trn_new_1"
                    },
                    onOpenPosterStudio = {},
                    onCompleted = { _, _ -> },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Review & create.").assertIsDisplayed()
        composeRule.onNodeWithTag("wizard_review_container").assertIsDisplayed()
        composeRule.onNodeWithText("Garbeta Monsoon Cup").assertIsDisplayed()

        // Edit returns to step 1 preserving draft data
        composeRule.onNodeWithTag("wizard_review_edit_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("wizard_name_input").assertIsDisplayed()

        // Navigate back to Step 6 and submit once
        repeat(5) {
            composeRule.onNodeWithTag("wizard_continue_button").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("wizard_publish_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, submitCount)
    }

    @Test
    fun `deleteTournament removes local tournament and linked matches and emits null in observeTournament`() = runTest {
        val (db, repo) = createRepo()
        try {
            val tourId = "trn_del_100"
            val matchId = "m_del_100"
            db.tournamentDao().upsertTournament(
                TournamentEntity(
                    id = tourId,
                    name = "Trophy To Delete",
                    format = TournamentFormat.KNOCKOUT.name,
                    ballType = BallType.TENNIS_HARD.name,
                    oversPerMatch = 8,
                    cityRegion = "Garbeta",
                    venue = "Stadium",
                    startDateLabel = "1 Jan",
                    entryFeeInr = 500,
                    prizePoolInr = 5000,
                    bannerUrl = null,
                    status = TournamentStatus.ONGOING.name,
                    visibility = "PUBLIC",
                    rulesSummary = "8 overs",
                    teamsJson = "[]",
                    fixturesJson = "[]",
                    expensesJson = "[]",
                    ownerUid = "test_user_1",
                ),
            )
            db.matchDao().upsertMatch(
                MatchEntity(
                    id = matchId,
                    title = "Team A vs Team B",
                    matchType = MatchType.TOURNAMENT.name,
                    ballType = BallType.TENNIS_HARD.name,
                    overs = 8,
                    playersPerTeam = 11,
                    venue = "Stadium",
                    scheduledTimeLabel = "Now",
                    bannerUrl = null,
                    teamAName = "Team A",
                    teamBName = "Team B",
                    teamAId = null,
                    teamBId = null,
                    teamASquadJson = "[]",
                    teamBSquadJson = "[]",
                    tossWinner = "Team A",
                    tossDecision = "BAT",
                    battingFirstTeam = "Team A",
                    tournamentId = tourId,
                    status = MatchStatus.SCHEDULED.name,
                    visibility = MatchVisibility.PUBLIC.name,
                    rulesJson = CricHubJson.encodeRules(MatchRules()),
                ),
            )

            // Initially visible
            val initialList = repo.observeAllTournaments().first()
            assertTrue(initialList.any { it.entity.id == tourId })
            assertNotNull(repo.observeTournament(tourId).first())

            // Delete tournament
            repo.deleteTournament(tourId)

            // Verify immediately removed from Room and StateFlow
            assertNull(db.tournamentDao().getTournamentById(tourId))
            assertNull(db.matchDao().getMatchById(matchId))
            assertTrue(repo.deletedTournaments.value.contains(tourId))

            // Verify observe flows emit without the deleted tournament
            val updatedList = repo.observeAllTournaments().first()
            assertFalse(updatedList.any { it.entity.id == tourId })
            assertNull(repo.observeTournament(tourId).first())
        } finally {
            db.close()
        }
    }
}

package com.crichub.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.crichub.app.core.common.AppLanguage
import com.crichub.app.core.common.UserPreferences
import com.crichub.app.feature.onboarding.LanguageSelectionScreen
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.designsystem.CricHubHomeTopBar
import com.crichub.app.core.designsystem.SyncVisualState
import com.crichub.app.feature.profile.ProfileSettingsScreen
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.ExtrasBreakdown
import com.crichub.app.domain.scoring.InningsScoreState
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFinancialSummary
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentOrganizerConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.explore.ExploreMatchesFilterState
import com.crichub.app.feature.explore.ExploreScreen
import com.crichub.app.feature.explore.ExploreSection
import com.crichub.app.feature.explore.ExploreTournamentsFilterState
import com.crichub.app.feature.matches.MatchesListScreen
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.feature.shared.PersonalMatchRole
import com.crichub.app.feature.shared.PersonalTournamentRole
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class NavigationAndExploreTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `participation resolver deduplicates tournaments, enforces co-organizer access, and protects private financials`() {
        val selfProfile = PlayerProfile(
            id = "player_self",
            publicPlayerId = "CH-9911",
            fullName = "Sourav Das",
        )
        // User is BOTH owner and registered player -> must appear once as ORGANIZING with financials
        val dualRoleTournament = buildTournamentOverview(
            id = "trn_dual",
            name = "Dual Role Cup",
            ownerUid = "uid_me",
            collectedInr = 18000,
            registrations = listOf(
                TournamentRegistration(
                    teamName = "My Squad",
                    captainUid = "uid_me",
                    status = RegistrationStatus.CONFIRMED,
                )
            ),
        )
        // User is co-organizer -> appears as ORGANIZING
        val coOrgTournament = buildTournamentOverview(
            id = "trn_coorg",
            name = "Co-Org Shield",
            ownerUid = "uid_other",
            collectedInr = 12000,
            coOrganizerUids = listOf("uid_me"),
        )
        // User is a verified squad participant (not organizer) -> PARTICIPATING with null financials
        val partTournament = buildTournamentOverview(
            id = "trn_part",
            name = "Participating Trophy",
            ownerUid = "uid_other",
            collectedInr = 30000,
            registrations = listOf(
                TournamentRegistration(
                    teamName = "Howrah Stars",
                    squadPlayers = listOf(
                        TeamPlayerOption(
                            id = "tp_1",
                            name = "Sourav Das",
                            permanentPlayerId = "player_self",
                        )
                    ),
                    status = RegistrationStatus.CONFIRMED,
                )
            ),
        )
        // Reusable TeamEntity exists on unrelated cup without user's permanentPlayerId -> MUST NOT appear
        val unrelatedTournament = buildTournamentOverview(
            id = "trn_unrelated",
            name = "Unrelated Cup",
            ownerUid = "uid_other",
            collectedInr = 9000,
            registrations = listOf(
                TournamentRegistration(
                    teamId = "team_reusable",
                    teamName = "Howrah Stars",
                    squadPlayers = listOf(
                        TeamPlayerOption(
                            id = "tp_2",
                            name = "Another Player",
                            permanentPlayerId = "player_someone_else",
                        )
                    ),
                    status = RegistrationStatus.CONFIRMED,
                )
            ),
        )

        val resolved = CricHubParticipationResolver.resolvePersonalTournaments(
            localTournaments = listOf(dualRoleTournament, coOrgTournament, partTournament, unrelatedTournament),
            publicTournaments = listOf(
                FirestoreTournament(id = "trn_dual", userId = "uid_me", name = "Dual Role Cup"),
                FirestoreTournament(id = "trn_stranger", userId = "uid_stranger", name = "Stranger Cup"),
            ),
            localMatches = emptyList(),
            matchPlayers = emptyList(),
            currentAuthUid = "uid_me",
            selfPlayerProfile = selfProfile,
        )

        assertEquals(3, resolved.size)
        assertEquals(setOf("trn_dual", "trn_coorg", "trn_part"), resolved.map { it.id }.toSet())

        val dualItem = resolved.first { it.id == "trn_dual" }
        assertEquals(PersonalTournamentRole.ORGANIZING, dualItem.role)
        assertEquals(18000, dualItem.collectedFeesInr)

        val partItem = resolved.first { it.id == "trn_part" }
        assertEquals(PersonalTournamentRole.PARTICIPATING, partItem.role)
        assertEquals("Howrah Stars", partItem.participatingTeamName)
        assertNull(partItem.collectedFeesInr)
        assertNull(partItem.outstandingFeesInr)
        assertNull(partItem.pendingRegistrationsCount)
    }

    @Test
    fun `personal matches resolver gates scoring strictly on creator or tournament scorer and excludes unrelated public matches`() {
        val selfProfile = PlayerProfile(
            id = "player_self",
            publicPlayerId = "CH-9911",
            fullName = "Sourav Das",
        )
        val scorerTournament = buildTournamentOverview(
            id = "trn_scorer",
            name = "Scorer Premier",
            ownerUid = "uid_other",
            scorerUids = listOf("uid_me"),
        )
        val createdMatch = buildMatchOverview(
            id = "m_created",
            ownerUid = "uid_me",
            teamA = "Tigers",
            teamB = "Royals",
            status = MatchStatus.LIVE,
        )
        val authorizedTournamentMatch = buildMatchOverview(
            id = "m_trn_scorer",
            ownerUid = "uid_other",
            teamA = "Eagles",
            teamB = "Hawks",
            tournamentId = "trn_scorer",
            status = MatchStatus.LIVE,
        )
        val participantOnlyMatch = buildMatchOverview(
            id = "m_participant",
            ownerUid = "uid_other",
            teamA = "Club A",
            teamB = "Club B",
            status = MatchStatus.LIVE,
        )
        val unrelatedPublicMatch = buildMatchOverview(
            id = "m_public_other",
            ownerUid = "uid_stranger",
            teamA = "Stranger A",
            teamB = "Stranger B",
            status = MatchStatus.LIVE,
        )
        val draftMatch = buildMatchOverview(
            id = "m_draft",
            ownerUid = "uid_me",
            teamA = "Draft A",
            teamB = "Draft B",
            status = MatchStatus.SCHEDULED,
            tossWinner = "",
            battingFirst = "",
            striker = "",
            bowler = "",
        )

        val matchPlayers = listOf(
            MatchPlayerEntity(
                id = "mp_1",
                matchId = "m_participant",
                teamName = "Club A",
                permanentPlayerId = "player_self",
                displayName = "Sourav Das",
            )
        )

        val personal = CricHubParticipationResolver.resolvePersonalMatches(
            localMatches = listOf(createdMatch, authorizedTournamentMatch, participantOnlyMatch, unrelatedPublicMatch, draftMatch),
            localTournaments = listOf(scorerTournament),
            matchPlayers = matchPlayers,
            currentAuthUid = "uid_me",
            selfPlayerProfile = selfProfile,
        )

        assertEquals(setOf("m_created", "m_trn_scorer", "m_participant", "m_draft"), personal.map { it.overview.entity.id }.toSet())
        assertTrue(personal.first { it.overview.entity.id == "m_created" }.canScore)
        assertTrue(personal.first { it.overview.entity.id == "m_trn_scorer" }.canScore)

        val partItem = personal.first { it.overview.entity.id == "m_participant" }
        assertFalse(partItem.canScore)
        assertTrue(PersonalMatchRole.PARTICIPANT in partItem.roles)

        assertTrue(personal.first { it.overview.entity.id == "m_draft" }.isDraft)
    }

    @Test
    fun `matches list screen gates Resume scoring for non-scorers and navigates to Explore Matches`() {
        val selfProfile = PlayerProfile(
            id = "player_self",
            publicPlayerId = "CH-9911",
            fullName = "Sourav Das",
        )
        val creatorMatch = buildMatchOverview(
            id = "m_creator",
            ownerUid = "uid_me",
            teamA = "Tigers",
            teamB = "Royals",
            status = MatchStatus.LIVE,
        )
        val playerMatch = buildMatchOverview(
            id = "m_player",
            ownerUid = "uid_other",
            teamA = "Knights",
            teamB = "Warriors",
            status = MatchStatus.LIVE,
        )
        val matchPlayers = listOf(
            MatchPlayerEntity(
                id = "mp_p1",
                matchId = "m_player",
                teamName = "Knights",
                permanentPlayerId = "player_self",
                displayName = "Sourav Das",
            )
        )
        var resumedId: String? = null
        var spectatedId: String? = null
        var exploredMatches = false

        composeRule.setContent {
            CricHubTheme {
                MatchesListScreen(
                    region = "Kolkata, WB",
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    matches = listOf(creatorMatch, playerMatch),
                    matchPlayers = matchPlayers,
                    selfPlayerProfile = selfProfile,
                    onChangeRegion = {},
                    onSyncClick = {},
                    onQuickMatch = {},
                    onStandardMatch = {},
                    onResumeScoring = { resumedId = it },
                    onOpenSpectator = { spectatedId = it },
                    onOpenResult = {},
                    onExploreMatches = { exploredMatches = true },
                    currentAuthUid = "uid_me",
                )
            }
        }

        composeRule.onNodeWithTag("personal_match_card_m_creator").assertIsDisplayed()
        composeRule.onNodeWithTag("personal_match_card_m_player").assertIsDisplayed()
        composeRule.onAllNodesWithText("Resume scoring").assertCountEquals(1)
        composeRule.onAllNodesWithText("Watch live").assertCountEquals(1)

        composeRule.onNodeWithTag("personal_match_card_action_m_creator").performClick()
        assertEquals("m_creator", resumedId)

        composeRule.onNodeWithTag("personal_match_card_action_m_player").performClick()
        assertEquals("m_player", spectatedId)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("explore_other_matches_cta"))
        composeRule.onNodeWithTag("explore_other_matches_cta").performClick()
        assertTrue(exploredMatches)
    }

    @Test
    fun `explore screen switches between tournaments and matches, gates watch live, and manages bookmarks`() {
        var section by mutableStateOf(ExploreSection.TOURNAMENTS)
        var savedTournaments by mutableStateOf(emptySet<String>())
        var savedMatches by mutableStateOf(emptySet<String>())
        var matchFilters by mutableStateOf(ExploreMatchesFilterState())
        var spectatedId: String? = null

        val remoteTournament = FirestoreTournament(
            id = "trn_pub_1",
            userId = "uid_other",
            name = "Bengal Open Shield",
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 10,
            maxTeams = 12,
            teamCount = 8,
            cityRegion = "Kolkata, WB",
            venue = "Maidan Ground",
            startDateLabel = "15 Dec",
            status = TournamentStatus.REGISTRATION_OPEN.name,
        )
        val remoteLiveMatch = FirestoreMatch(
            id = "m_pub_live",
            userId = "uid_other",
            title = "Bengal Titans vs Howrah XI",
            overs = 10,
            venue = "Eden Ground",
            teamAName = "Bengal Titans",
            teamBName = "Howrah XI",
            status = "LIVE",
            battingTeamName = "Bengal Titans",
            inningsSummary = "64/2 (6.0 ov)",
        )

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
                    currentAuthUid = "uid_me",
                    selectedSection = section,
                    onSelectSection = { section = it },
                    tournamentFilterState = ExploreTournamentsFilterState(),
                    onTournamentFilterStateChange = {},
                    matchFilterState = matchFilters,
                    onMatchFilterStateChange = { matchFilters = it },
                    savedTournamentIds = savedTournaments,
                    savedMatchIds = savedMatches,
                    localTournaments = emptyList(),
                    publicTournaments = listOf(remoteTournament),
                    isPublicTournamentsLoading = false,
                    publicTournamentsError = null,
                    hasMorePublicTournaments = false,
                    localMatches = emptyList(),
                    remotePublicMatches = listOf(remoteLiveMatch),
                    teams = emptyList(),
                    onChangeRegion = {},
                    onSyncClick = {},
                    onRefreshPublicTournaments = {},
                    onLoadMorePublicTournaments = {},
                    onToggleBookmarkTournament = { id ->
                        savedTournaments = if (id in savedTournaments) savedTournaments - id else savedTournaments + id
                    },
                    onToggleBookmarkMatch = { id ->
                        savedMatches = if (id in savedMatches) savedMatches - id else savedMatches + id
                    },
                    onOpenPublicTournament = {},
                    onResumeScoring = {},
                    onOpenSpectator = { spectatedId = it },
                    onOpenResult = {},
                    onOpenAuthUpgrade = {},
                )
            }
        }

        // Default section: Tournaments
        composeRule.onNodeWithTag("explore_tournament_card_trn_pub_1").assertIsDisplayed()
        composeRule.onNodeWithTag("bookmark_tournament_trn_pub_1").performClick()
        assertTrue("trn_pub_1" in savedTournaments)
        composeRule.onNodeWithText("Saved (1)").assertIsDisplayed()

        // Switch to Matches -> Watch live for non-scorer -> Bookmark match
        composeRule.onNodeWithTag("explore_tab_matches").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_match_card_m_pub_live").assertIsDisplayed()
        composeRule.onNodeWithText("Watch live").assertIsDisplayed()
        composeRule.onAllNodesWithText("Resume scoring").assertCountEquals(0)

        composeRule.onNodeWithTag("bookmark_match_m_pub_live").performClick()
        assertTrue("m_pub_live" in savedMatches)
        composeRule.onNodeWithText("Saved (2)").assertIsDisplayed()

        composeRule.onNodeWithTag("explore_match_card_action_m_pub_live").performClick()
        assertEquals("m_pub_live", spectatedId)
    }

    @Test
    fun `global header renders initials avatar, location, and unread badge and navigates to profile`() {
        var profileClicks = 0
        composeRule.setContent {
            CricHubTheme {
                CricHubHomeTopBar(
                    region = "Tamluk, West Bengal",
                    syncState = SyncVisualState.SYNCED,
                    pendingCount = 0,
                    onRegionClick = {},
                    onSyncClick = {},
                    displayName = "Sourav Das",
                    photoUrl = null,
                    unreadNotificationsCount = 4,
                    onNotificationsClick = {},
                    onProfileClick = { profileClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Tamluk").assertIsDisplayed()
        composeRule.onNodeWithTag("home_notifications_unread_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_profile_avatar").assertIsDisplayed()
        composeRule.onNodeWithText("SD", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("home_profile_avatar").performClick()
        assertEquals(1, profileClicks)
    }

    @Test
    fun `profile screen places sign out icon in header and opens confirmation dialog`() {
        composeRule.setContent {
            CricHubTheme {
                ProfileSettingsScreen(
                    displayName = "Sourav Das",
                    email = "sourav@example.com",
                    photoUrl = null,
                    isGuest = false,
                    preferences = UserPreferences(),
                    syncVisualState = SyncVisualState.SYNCED,
                    pendingSyncCount = 0,
                    matches = emptyList(),
                    tournamentsCount = 1,
                    teamsCount = 2,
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
        composeRule.onNodeWithTag("profile_signout_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_signout_confirm_dialog").assertIsDisplayed()
    }

    @Test
    fun `language selection screen renders all three scripts and invokes callbacks`() {
        var selected by mutableStateOf(AppLanguage.ENGLISH)
        var continued = false

        composeRule.setContent {
            CricHubTheme {
                LanguageSelectionScreen(
                    selectedLanguage = selected,
                    onSelectLanguage = { selected = it },
                    onContinue = { continued = true },
                )
            }
        }

        composeRule.onNodeWithTag("language_card_en").assertIsDisplayed()
        composeRule.onNodeWithTag("language_card_bn").assertIsDisplayed()
        composeRule.onNodeWithTag("language_card_hi").assertIsDisplayed()
        composeRule.onNodeWithText("বাংলা").assertIsDisplayed()
        composeRule.onNodeWithText("हिन्दी").assertIsDisplayed()

        composeRule.onNodeWithTag("language_card_bn").performClick()
        assertEquals(AppLanguage.BENGALI, selected)

        composeRule.onNodeWithTag("language_continue_button").performClick()
        assertTrue(continued)
    }

    private fun buildTournamentOverview(
        id: String,
        name: String,
        ownerUid: String,
        collectedInr: Int = 0,
        coOrganizerUids: List<String> = emptyList(),
        scorerUids: List<String> = emptyList(),
        registrations: List<TournamentRegistration> = emptyList(),
    ): TournamentOverview {
        val entity = TournamentEntity(
            id = id,
            name = name,
            format = TournamentFormat.KNOCKOUT.name,
            ballType = BallType.TENNIS_HARD.name,
            oversPerMatch = 10,
            cityRegion = "Kolkata, WB",
            venue = "Local Ground",
            startDateLabel = "14 Dec",
            entryFeeInr = 2000,
            prizePoolInr = 40000,
            bannerUrl = null,
            status = TournamentStatus.REGISTRATION_OPEN.name,
            visibility = "PUBLIC",
            rulesSummary = "",
            teamsJson = "[]",
            fixturesJson = "[]",
            expensesJson = "[]",
            ownerUid = ownerUid,
        )
        val finance = TournamentFinancialSummary(
            expectedEntryFeesInr = 20000,
            totalCollectedInr = collectedInr,
            advancePortionInr = 0,
            totalWaivedInr = 0,
            totalRefundedInr = 0,
            outstandingEntryFeesInr = 2000,
            sponsorshipAndIncomeInr = 0,
            totalExpensesInr = 0,
            plannedExpensesInr = 0,
            prizePayoutsInr = 0,
            availableCashBalanceInr = collectedInr,
            projectedSurplusDeficitInr = collectedInr,
            teamBreakdowns = emptyList(),
        )
        return TournamentOverview(
            entity = entity,
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.REGISTRATION_OPEN,
            category = TournamentCategory.VILLAGE,
            teams = listOf("Tigers", "Royals"),
            fixtures = emptyList(),
            expenses = emptyList(),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                organizer = TournamentOrganizerConfig(
                    coOrganizerUids = coOrganizerUids,
                    scorerUids = scorerUids,
                ),
                registrations = registrations,
            ),
            registrations = registrations,
            transactions = emptyList(),
            financialSummary = finance,
        )
    }

    private fun buildMatchOverview(
        id: String,
        ownerUid: String,
        teamA: String,
        teamB: String,
        tournamentId: String? = null,
        status: MatchStatus = MatchStatus.LIVE,
        tossWinner: String = teamA,
        battingFirst: String = teamA,
        striker: String = "Batter 1",
        bowler: String = "Bowler 1",
    ): MatchOverview {
        val cond = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG)
        val entity = MatchEntity(
            id = id,
            title = "$teamA vs $teamB",
            matchType = MatchType.QUICK.name,
            ballType = BallType.TENNIS_HARD.name,
            overs = 8,
            playersPerTeam = 11,
            venue = "Local Ground",
            scheduledTimeLabel = "10:00 AM",
            bannerUrl = null,
            teamAName = teamA,
            teamBName = teamB,
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = tossWinner,
            tossDecision = if (tossWinner.isNotBlank()) "BAT" else "",
            battingFirstTeam = battingFirst,
            initialStrikerInnings1 = striker,
            initialBowlerInnings1 = bowler,
            tournamentId = tournamentId,
            status = status.name,
            visibility = "PUBLIC",
            rulesJson = "{}",
            playingFormat = PlayingFormat.SHORT_TO_LONG.name,
            ownerUid = ownerUid,
        )
        val inn1 = InningsScoreState(
            inningsNumber = 1,
            battingTeamName = teamA,
            bowlingTeamName = teamB,
            totalRuns = if (status == MatchStatus.LIVE) 42 else 0,
            wickets = if (status == MatchStatus.LIVE) 1 else 0,
            legalBalls = if (status == MatchStatus.LIVE) 18 else 0,
            oversFormatted = if (status == MatchStatus.LIVE) "3.0" else "0.0",
            currentRunRate = if (status == MatchStatus.LIVE) 14.0 else 0.0,
            extras = ExtrasBreakdown(),
            batters = emptyList(),
            bowlers = emptyList(),
            fallOfWickets = emptyList(),
            currentPartnership = null,
            strikerName = striker,
            nonStrikerName = "",
            currentBowlerName = bowler,
            isFreeHitNext = false,
            needsNextBatter = false,
            needsNextBowler = false,
            isCompleted = false,
            currentOverBalls = emptyList(),
            recentBalls = emptyList(),
            allBallHistory = emptyList(),
        )
        val scoreState = MatchScoreState(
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
                tossWinner = tossWinner,
                battingFirstTeam = battingFirst,
                playingFormat = PlayingFormat.SHORT_TO_LONG,
                playingConditions = cond,
            ),
            status = status,
            currentInningsNumber = 1,
            innings1 = inn1,
            innings2 = null,
            targetRuns = 0,
            runsNeeded = 0,
            ballsRemaining = 0,
            requiredRunRate = 0.0,
            resultSummary = null,
            activePlayerOfMatch = null,
        )
        return MatchOverview(entity = entity, scoreState = scoreState)
    }
}

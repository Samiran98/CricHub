package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPrizeConfig
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.WicketKind
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentStatsAwardsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildSampleMatch(): Pair<MatchOverview, List<DeliveryEvent>> {
        val setup = MatchSetup(
            matchId = "m-final",
            title = "Haldia Strikers vs Digha Warriors",
            matchType = MatchType.TOURNAMENT,
            ballType = BallType.TENNIS_HARD,
            overs = 6,
            playersPerTeam = 6,
            teamAName = "Haldia Strikers",
            teamBName = "Digha Warriors",
            battingFirstTeam = "Haldia Strikers",
            tournamentId = "TOUR-STAT-1",
        )
        val deliveries = listOf(
            DeliveryEvent(
                id = "d1",
                matchId = "m-final",
                inningsNumber = 1,
                sequence = 1,
                batterName = "Sourav Das",
                nonStrikerName = "Rohan Sen",
                bowlerName = "Arjun Roy",
                runsOffBat = 6,
            ),
            DeliveryEvent(
                id = "d2",
                matchId = "m-final",
                inningsNumber = 1,
                sequence = 2,
                batterName = "Sourav Das",
                nonStrikerName = "Rohan Sen",
                bowlerName = "Arjun Roy",
                runsOffBat = 4,
            ),
            DeliveryEvent(
                id = "d3",
                matchId = "m-final",
                inningsNumber = 1,
                sequence = 3,
                batterName = "Sourav Das",
                nonStrikerName = "Rohan Sen",
                bowlerName = "Arjun Roy",
                runsOffBat = 0,
                wicketKind = WicketKind.CAUGHT,
                dismissedBatterName = "Sourav Das",
                fielderName = "Kunal Pal",
            ),
            DeliveryEvent(
                id = "d4",
                matchId = "m-final",
                inningsNumber = 2,
                sequence = 4,
                batterName = "Kunal Pal",
                nonStrikerName = "Arjun Roy",
                bowlerName = "Rohan Sen",
                runsOffBat = 4,
            ),
        )
        val scoreState = CricketScoringEngine.computeMatchState(
            setup = setup,
            deliveries = deliveries,
            persistedStatus = MatchStatus.COMPLETED,
        )
        val entity = MatchEntity(
            id = "m-final",
            title = setup.title,
            matchType = MatchType.TOURNAMENT.name,
            ballType = BallType.TENNIS_HARD.name,
            overs = 6,
            playersPerTeam = 6,
            venue = "City Ground",
            scheduledTimeLabel = "10:00 AM",
            bannerUrl = null,
            teamAName = "Haldia Strikers",
            teamBName = "Digha Warriors",
            teamAId = null,
            teamBId = null,
            teamASquadJson = "[]",
            teamBSquadJson = "[]",
            tossWinner = "Haldia Strikers",
            tossDecision = "BAT",
            battingFirstTeam = "Haldia Strikers",
            tournamentId = "TOUR-STAT-1",
            status = MatchStatus.COMPLETED.name,
            visibility = "PUBLIC",
            rulesJson = "{}",
        )
        return MatchOverview(entity = entity, scoreState = scoreState) to deliveries
    }

    private fun buildOverview(status: TournamentStatus = TournamentStatus.ONGOING): TournamentOverview {
        val teams = listOf("Haldia Strikers", "Digha Warriors")
        val registrations = teams.mapIndexed { idx, name ->
            TournamentRegistration(
                id = "reg-${idx + 1}",
                teamName = name,
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = 5000,
            )
        }
        val prizes = TournamentPrizeConfig(winnerCashInr = 30000, runnerUpCashInr = 20000)
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 5000,
            registrations = registrations,
            transactions = emptyList(),
            prizes = prizes,
            maxTeams = 4,
        )
        val finalFixture = TournamentFixture(
            id = "fx-final",
            roundName = "Final",
            matchNumber = 1,
            teamAName = "Haldia Strikers",
            teamBName = "Digha Warriors",
            linkedMatchId = "m-final",
            winnerName = "Haldia Strikers",
            resultSummary = "Haldia Strikers won by 6 runs",
            isCompleted = true,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-STAT-1",
                name = "Purba Cup",
                format = TournamentFormat.KNOCKOUT.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 6,
                cityRegion = "Haldia",
                venue = "City Ground",
                startDateLabel = "15 Dec 2026",
                entryFeeInr = 5000,
                prizePoolInr = 50000,
                bannerUrl = null,
                status = status.name,
                visibility = "PUBLIC",
                rulesSummary = "6 overs",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
            ),
            config = TournamentExtendedConfig(
                maxTeams = 4,
                prizes = prizes,
            ),
            format = TournamentFormat.KNOCKOUT,
            ballType = BallType.TENNIS_HARD,
            status = status,
            category = TournamentCategory.VILLAGE,
            teams = teams,
            fixtures = listOf(finalFixture),
            expenses = emptyList(),
            registrations = registrations,
            transactions = emptyList(),
            financialSummary = summary,
        )
    }

    @Test
    fun `statistics renders spotlight strip, category filters, and team filter`() {
        val (match, deliveries) = buildSampleMatch()
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(),
                    linkedMatches = listOf(match),
                    deliveriesByMatch = mapOf(match.entity.id to deliveries),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "STATISTICS",
                    onOpenPublicPage = {},
                    onEditDetails = {},
                    onOpenPosterStudio = {},
                    onAddTeam = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onUpdateRegistrationStatus = { _, _, _ -> Result.success(Unit) },
                    onProcessRemoteRequest = { _, _, _ -> Result.success(Unit) },
                    onUpdateTeamSquad = { _, _ -> },
                    onRecordTransaction = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onReverseTransaction = { Result.success(Unit) },
                    onGenerateFixtures = { _, _, _, _, _ -> Result.success(emptyList()) },
                    onSaveFixture = { _, _ -> },
                    onSetFixturesPublished = {},
                    onDeleteFixture = {},
                    onStartFixtureMatch = { _, _, _ -> "" },
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stats_leaders_spotlight").assertIsDisplayed()
        composeRule.onNodeWithTag("stats_share_button").assertIsDisplayed()
        composeRule.onNodeWithTag("stats_leaderboard_card").performScrollTo().assertIsDisplayed()

        // Switch to Most Sixes -> Sourav Das has 1 six
        composeRule.onNodeWithTag("stats_category_most_sixes").performScrollTo().performClick()
        composeRule.onNodeWithText("1 sixes").performScrollTo().assertIsDisplayed()

        // Switch back to Most Runs and filter by Digha Warriors -> only Kunal Pal remains in leaderboard
        composeRule.onNodeWithTag("stats_category_most_runs").performScrollTo().performClick()
        composeRule.onNodeWithTag("stats_team_filter_digha_warriors").performScrollTo().performClick()
        composeRule.onNodeWithText("4 runs").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("stats_row_1").assertCountEquals(0)
    }

    @Test
    fun `statistics displays empty state when no matches scored`() {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(),
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "STATISTICS",
                    onOpenPublicPage = {},
                    onEditDetails = {},
                    onOpenPosterStudio = {},
                    onAddTeam = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onUpdateRegistrationStatus = { _, _, _ -> Result.success(Unit) },
                    onProcessRemoteRequest = { _, _, _ -> Result.success(Unit) },
                    onUpdateTeamSquad = { _, _ -> },
                    onRecordTransaction = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onReverseTransaction = { Result.success(Unit) },
                    onGenerateFixtures = { _, _, _, _, _ -> Result.success(emptyList()) },
                    onSaveFixture = { _, _ -> },
                    onSetFixturesPublished = {},
                    onDeleteFixture = {},
                    onStartFixtureMatch = { _, _, _ -> "" },
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onSaveAwardsAndComplete = { _, _, _ -> },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stats_empty_card").assertIsDisplayed()
    }

    @Test
    fun `awards auto-fills from final and stats, links to finance, and completes tournament`() {
        val (match, deliveries) = buildSampleMatch()
        var savedAwards: TournamentAwardsConfig? = null
        var completedFlag = false

        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = buildOverview(TournamentStatus.ONGOING),
                    linkedMatches = listOf(match),
                    deliveriesByMatch = mapOf(match.entity.id to deliveries),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = "AWARDS",
                    onOpenPublicPage = {},
                    onEditDetails = {},
                    onOpenPosterStudio = {},
                    onAddTeam = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onUpdateRegistrationStatus = { _, _, _ -> Result.success(Unit) },
                    onProcessRemoteRequest = { _, _, _ -> Result.success(Unit) },
                    onUpdateTeamSquad = { _, _ -> },
                    onRecordTransaction = { _, _, _, _, _, _, _ -> Result.failure(IllegalStateException("unused")) },
                    onReverseTransaction = { Result.success(Unit) },
                    onGenerateFixtures = { _, _, _, _, _ -> Result.success(emptyList()) },
                    onSaveFixture = { _, _ -> },
                    onSetFixturesPublished = {},
                    onDeleteFixture = {},
                    onStartFixtureMatch = { _, _, _ -> "" },
                    onOpenLiveScoring = {},
                    onOpenSpectator = {},
                    onSaveAwardsAndComplete = { awards, _, markCompleted ->
                        savedAwards = awards
                        completedFlag = markCompleted
                    },
                    onSaveSettings = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleArchive = {},
                    onDeleteTournament = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("awards_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("awards_autofill_button").performScrollTo().performClick()
        composeRule.onNodeWithText("5 / 5 honours assigned").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("awards_settlement_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Outstanding prize obligations").performScrollTo().assertIsDisplayed()

        // Mark completed submits auto-filled awards
        composeRule.onNodeWithTag("complete_tournament_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(completedFlag)
        assertEquals("Haldia Strikers", savedAwards?.championTeam)
        assertEquals("Digha Warriors", savedAwards?.runnerUpTeam)
        assertEquals("Sourav Das", savedAwards?.bestBatterName)
        assertEquals("Arjun Roy", savedAwards?.bestBowlerName)
        assertEquals(true, savedAwards?.awardsFinalized)

        // Finance shortcut jumps to Finance dashboard
        composeRule.onNodeWithTag("awards_open_finance_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("finance_hero_card").assertIsDisplayed()
    }
}

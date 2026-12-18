package com.crichub.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentEngine
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.feature.tournaments.TournamentOrganizerDashboardScreen
import com.crichub.app.ui.theme.CricHubTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TournamentMatchesStandingsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildOverview(
        format: TournamentFormat,
        fixtures: List<TournamentFixture>,
        championTeam: String? = null,
    ): TournamentOverview {
        val teams = listOf("Haldia Strikers", "Digha Warriors", "Tamluk Titans", "Contai Kings")
        val registrations = teams.mapIndexed { idx, name ->
            TournamentRegistration(
                id = "reg-${idx + 1}",
                teamName = name,
                captainName = "Captain ${idx + 1}",
                status = RegistrationStatus.CONFIRMED,
                agreedFeeInr = 3000,
            )
        }
        val summary = TournamentEngine.computeFinancialSummary(
            entryFeeInr = 3000,
            registrations = registrations,
            transactions = emptyList(),
            maxTeams = 8,
        )
        return TournamentOverview(
            entity = TournamentEntity(
                id = "TOUR-${format.name}",
                name = "Purba Medinipur Cup",
                format = format.name,
                ballType = BallType.TENNIS_HARD.name,
                oversPerMatch = 8,
                cityRegion = "Haldia",
                venue = "City Ground",
                startDateLabel = "15 Dec 2026",
                entryFeeInr = 3000,
                prizePoolInr = 25000,
                bannerUrl = null,
                status = TournamentStatus.ONGOING.name,
                visibility = "PUBLIC",
                rulesSummary = "8 overs tournament",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
            ),
            config = TournamentExtendedConfig(
                maxTeams = 8,
                fixturesPublished = true,
                awards = TournamentAwardsConfig(championTeam = championTeam),
            ),
            format = format,
            ballType = BallType.TENNIS_HARD,
            status = TournamentStatus.ONGOING,
            category = TournamentCategory.VILLAGE,
            teams = teams,
            fixtures = fixtures,
            expenses = emptyList(),
            registrations = registrations,
            transactions = emptyList(),
            financialSummary = summary,
        )
    }

    private fun setDashboardContent(
        overview: TournamentOverview,
        initialTab: String,
    ) {
        composeRule.setContent {
            CricHubTheme {
                TournamentOrganizerDashboardScreen(
                    overview = overview,
                    linkedMatches = emptyList(),
                    deliveriesByMatch = emptyMap(),
                    savedTeams = emptyList(),
                    recentTeamIds = emptyList(),
                    incomingRequests = emptyList(),
                    initialTab = initialTab,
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
    }

    @Test
    fun `matches tab shows compact summary counters, hides conflict banner, and filters by status and search`() {
        val fixtures = listOf(
            TournamentFixture(
                id = "fx-done",
                roundName = "League Stage",
                matchNumber = 1,
                teamAName = "Haldia Strikers",
                teamBName = "Digha Warriors",
                dateLabel = "15 Dec 2026",
                timeSlotLabel = "08:00 AM",
                venue = "City Ground",
                linkedMatchId = "match-1",
                teamAScore = "92/4 (8.0)",
                teamBScore = "80/6 (8.0)",
                winnerName = "Haldia Strikers",
                resultSummary = "Haldia Strikers won by 12 runs",
                isCompleted = true,
            ),
            TournamentFixture(
                id = "fx-live",
                roundName = "League Stage",
                matchNumber = 2,
                teamAName = "Tamluk Titans",
                teamBName = "Contai Kings",
                dateLabel = "15 Dec 2026",
                timeSlotLabel = "10:30 AM",
                venue = "City Ground",
                linkedMatchId = "match-2",
                isCompleted = false,
            ),
            TournamentFixture(
                id = "fx-c1",
                roundName = "League Stage",
                matchNumber = 3,
                teamAName = "Haldia Strikers",
                teamBName = "Contai Kings",
                dateLabel = "16 Dec 2026",
                timeSlotLabel = "08:00 AM",
                venue = "City Ground",
                isCompleted = false,
            ),
            TournamentFixture(
                id = "fx-c2",
                roundName = "League Stage",
                matchNumber = 4,
                teamAName = "Digha Warriors",
                teamBName = "Tamluk Titans",
                dateLabel = "16 Dec 2026",
                timeSlotLabel = "08:00 AM",
                venue = "City Ground",
                isCompleted = false,
            ),
        )
        setDashboardContent(
            overview = buildOverview(TournamentFormat.LEAGUE, fixtures),
            initialTab = "MATCHES",
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("matches_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("8 teams · 4 matches · 1 day").assertIsDisplayed()
        composeRule.onNodeWithTag("counter_live").assertIsDisplayed()
        composeRule.onNodeWithTag("counter_upcoming").assertIsDisplayed()
        composeRule.onNodeWithTag("counter_done").assertIsDisplayed()
        composeRule.onAllNodesWithTag("matches_conflicts_banner").assertCountEquals(0)
        composeRule.onAllNodesWithTag("matches_live_spotlight_fx-live").assertCountEquals(0)

        composeRule.onNodeWithTag("view_mode_schedule").performClick()
        composeRule.waitForIdle()

        // Filter to Live only
        composeRule.onNodeWithTag("matches_status_filter_live").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("organizer_fixture_fx-live").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("organizer_fixture_fx-done").assertCountEquals(0)

        // Filter to All and search "Haldia"
        composeRule.onNodeWithTag("matches_status_filter_all").performClick()
        composeRule.onNodeWithTag("matches_search_input").performScrollTo().performTextInput("Haldia")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("organizer_fixture_fx-done").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("organizer_fixture_fx-c1").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("organizer_fixture_fx-live").assertCountEquals(0)
    }

    @Test
    fun `standings defaults to knockout bracket with champion banner for knockout format`() {
        val koFixtures = listOf(
            TournamentFixture(
                id = "ko-sf1",
                roundName = "Semi-Final",
                roundIndex = 1,
                matchNumber = 1,
                teamAName = "Haldia Strikers",
                teamBName = "Digha Warriors",
                teamAScore = "88/3 (8.0)",
                teamBScore = "79/7 (8.0)",
                winnerName = "Haldia Strikers",
                resultSummary = "Haldia Strikers won by 9 runs",
                isCompleted = true,
            ),
            TournamentFixture(
                id = "ko-final",
                roundName = "Final",
                roundIndex = 2,
                matchNumber = 2,
                teamAName = "Haldia Strikers",
                teamBName = "Tamluk Titans",
                teamASourceFixtureId = "ko-sf1",
                teamAScore = "102/4 (8.0)",
                teamBScore = "96/8 (8.0)",
                winnerName = "Haldia Strikers",
                resultSummary = "Haldia Strikers won by 6 runs",
                isCompleted = true,
            ),
        )
        setDashboardContent(
            overview = buildOverview(TournamentFormat.KNOCKOUT, koFixtures),
            initialTab = "STANDINGS",
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("standings_champion_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("standings_knockout_bracket").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("standings_bracket_match_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("standings_bracket_match_2").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("standings_league_table").assertCountEquals(0)
    }

    @Test
    fun `standings defaults to group tables for group knockout format and league table for league format`() {
        val groupFixtures = listOf(
            TournamentFixture(
                id = "g-1",
                roundName = "Group Stage",
                groupName = "Group A",
                matchNumber = 1,
                teamAName = "Haldia Strikers",
                teamBName = "Digha Warriors",
                winnerName = "Haldia Strikers",
                teamARuns = 90,
                teamABallsFaced = 48,
                teamBRuns = 75,
                teamBBallsFaced = 48,
                isCompleted = true,
            ),
            TournamentFixture(
                id = "g-2",
                roundName = "Group Stage",
                groupName = "Group B",
                matchNumber = 2,
                teamAName = "Tamluk Titans",
                teamBName = "Contai Kings",
                isCompleted = false,
            ),
        )
        setDashboardContent(
            overview = buildOverview(TournamentFormat.GROUP_KNOCKOUT, groupFixtures),
            initialTab = "STANDINGS",
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("standings_groups_container").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Group A Standings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Group B Standings").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `standings defaults to league points table for league format`() {
        val leagueFixtures = listOf(
            TournamentFixture(
                id = "l-1",
                roundName = "League Stage",
                matchNumber = 1,
                teamAName = "Haldia Strikers",
                teamBName = "Digha Warriors",
                winnerName = "Haldia Strikers",
                teamARuns = 95,
                teamABallsFaced = 48,
                teamBRuns = 80,
                teamBBallsFaced = 48,
                isCompleted = true,
            ),
        )
        setDashboardContent(
            overview = buildOverview(TournamentFormat.LEAGUE, leagueFixtures),
            initialTab = "STANDINGS",
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("standings_league_table").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("League Points Table").performScrollTo().assertIsDisplayed()
    }
}

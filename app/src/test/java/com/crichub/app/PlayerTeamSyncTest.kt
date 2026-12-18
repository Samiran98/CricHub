package com.crichub.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.PlayerProfileEntity
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.CricHubRepository
import com.crichub.app.core.sync.PlayerEditTarget
import com.crichub.app.core.sync.TeamPlayerItem
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.PlayerRole
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.feature.teams.TeamsScreen
import com.crichub.app.ui.theme.CricHubTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayerTeamSyncTest {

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
    fun `saveTeam creates 11 default players when created with empty roster or captain only`() = runTest {
        val (db, repo) = createRepo()
        try {
            val emptyTeamId = repo.saveTeam(
                name = "Garbeta Royals",
                shortName = "",
                city = "Garbeta",
                captainName = "",
                players = emptyList(),
            )
            val emptyTeam = db.teamDao().getTeamById(emptyTeamId)
            assertNotNull(emptyTeam)
            val defaultPlayers = CricHubJson.decodePlayers(emptyTeam!!.playersJson)
            assertEquals(11, defaultPlayers.size)
            assertEquals("GR Player 1", defaultPlayers.first().name)
            assertEquals("GR Player 11", defaultPlayers.last().name)
            assertEquals("${emptyTeamId}_p_1", defaultPlayers.first().id)

            val captainOnlyId = repo.saveTeam(
                name = "Midnapore Stars",
                shortName = "MS",
                city = "Midnapore",
                captainName = "Sourav Das",
                players = listOf(
                    TeamPlayerItem(
                        id = "",
                        name = "Sourav Das",
                        role = PlayerRole.ALL_ROUNDER.name,
                        isGuest = false,
                    ),
                ),
            )
            val captainTeam = db.teamDao().getTeamById(captainOnlyId)!!
            val captainPlayers = CricHubJson.decodePlayers(captainTeam.playersJson)
            assertEquals(11, captainPlayers.size)
            assertEquals("Sourav Das", captainPlayers.first().name)
            assertEquals("MS Player 2", captainPlayers[1].name)
            assertEquals("MS Player 11", captainPlayers.last().name)
        } finally {
            db.close()
        }
    }

    @Test
    fun `CreateEditTeamSheet shows default 11 players hint and supports inline player edit preserving ids`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val cloudinary = CloudinaryMediaRepository(context)
        var capturedPlayers: List<TeamPlayerItem> = emptyList()

        composeRule.setContent {
            CricHubTheme {
                TeamsScreen(
                    teams = emptyList(),
                    onBack = {},
                    onSaveTeam = { _, _, _, _, _, _, players ->
                        capturedPlayers = players
                        "team_ui_1"
                    },
                    onOpenTeamDetail = {},
                    currentAuthUid = "user_1",
                    savedTeamIds = emptySet(),
                    cloudinaryMedia = cloudinary,
                    defaultRegion = "Kharagpur",
                )
            }
        }

        composeRule.onNodeWithTag("create_team_button").performClick()
        composeRule.onNodeWithTag("create_edit_team_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("team_sheet_name_input").performTextInput("Kharagpur XI")

        composeRule.onNodeWithTag("team_sheet_optional_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("team_sheet_default_players_hint").assertIsDisplayed()

        composeRule.onNodeWithTag("team_sheet_add_players_now_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("team_sheet_fill_defaults_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("KX Player 1").fetchSemanticsNodes().isNotEmpty())

        composeRule.onNodeWithContentDescription("Edit KX Player 1").performScrollTo().performClick()
        composeRule.onNodeWithTag("team_sheet_edit_player_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("team_sheet_edit_player_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("team_sheet_edit_player_input").performTextInput("Arjun Sen")
        composeRule.onNodeWithTag("team_sheet_edit_player_save").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("team_sheet_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(11, capturedPlayers.size)
        assertEquals("Arjun Sen", capturedPlayers.first().name)
        assertEquals("KX Player 2", capturedPlayers[1].name)
    }

    @Test
    fun `renaming players from Teams syncs to linked Matches, Deliveries, Tournaments, Awards, and Profile`() = runTest {
        val (db, repo) = createRepo()
        try {
            val permId = "perm_sync_1"
            db.playerDao().upsertPlayer(
                PlayerProfileEntity(
                    id = permId,
                    publicPlayerId = "CH-SYNC01",
                    fullName = "P1 Orig",
                    playingRole = PlayerRole.BATTER.name,
                ),
            )

            val teamAId = repo.saveTeam(
                name = "Garbeta Titans",
                shortName = "GT",
                city = "Garbeta",
                captainName = "P1 Orig",
                players = listOf(
                    TeamPlayerItem(
                        id = "gt_p_1",
                        name = "P1 Orig",
                        role = PlayerRole.BATTER.name,
                        isGuest = false,
                        permanentPlayerId = permId,
                    ),
                    TeamPlayerItem(
                        id = "gt_p_2",
                        name = "GT Player 2",
                        role = PlayerRole.ALL_ROUNDER.name,
                        isGuest = true,
                    ),
                ),
                autoFillDefaultPlayers = false,
            )
            val teamBId = repo.saveTeam(
                name = "Haldia Hawks",
                shortName = "HH",
                city = "Haldia",
                captainName = "HH Player 1",
                players = emptyList(),
            )

            val teamAEntity = db.teamDao().getTeamById(teamAId)!!
            val teamBEntity = db.teamDao().getTeamById(teamBId)!!
            val teamAOpts = CricHubJson.decodePlayers(teamAEntity.playersJson).map {
                TeamPlayerOption(id = it.id, name = it.name, role = it.role, permanentPlayerId = it.permanentPlayerId)
            }
            val teamBOpts = CricHubJson.decodePlayers(teamBEntity.playersJson).map {
                TeamPlayerOption(id = it.id, name = it.name, role = it.role, permanentPlayerId = it.permanentPlayerId)
            }

            // Create tournament & add both existing teams
            val trnId = repo.createTournament(
                name = "Paschim Cup",
                format = TournamentFormat.KNOCKOUT,
                ballType = BallType.TENNIS_HARD,
                oversPerMatch = 6,
                cityRegion = "Garbeta",
                venue = "Club Ground",
                startDateLabel = "Today",
                entryFeeInr = 0,
                prizePoolInr = 0,
                bannerUrl = null,
                teams = emptyList(),
                rulesSummary = "",
                autoGenerateFixtures = false,
            )
            val regA = repo.addTeamToTournament(
                tournamentId = trnId,
                teamSlot = SelectedTeamSlot(
                    teamId = teamAId,
                    name = teamAEntity.name,
                    shortName = teamAEntity.shortName,
                    city = teamAEntity.city,
                    isExisting = true,
                    players = teamAOpts,
                ),
                manualTeamName = "",
                captainName = "P1 Orig",
                captainMobile = "",
                initialStatus = RegistrationStatus.CONFIRMED,
            ).getOrThrow()
            val regB = repo.addTeamToTournament(
                tournamentId = trnId,
                teamSlot = SelectedTeamSlot(
                    teamId = teamBId,
                    name = teamBEntity.name,
                    shortName = teamBEntity.shortName,
                    city = teamBEntity.city,
                    isExisting = true,
                    players = teamBOpts,
                ),
                manualTeamName = "",
                captainName = "HH Player 1",
                captainMobile = "",
                initialStatus = RegistrationStatus.CONFIRMED,
            ).getOrThrow()

            repo.generateAndSaveFixtures(
                tournamentId = trnId,
                format = TournamentFormat.KNOCKOUT,
                startDateLabel = "Today",
                firstTimeSlot = "9:00 AM",
                randomizeSeeding = false,
                publishImmediately = true,
            ).getOrThrow()
            val fixture = CricHubJson.decodeTournamentFixtures(db.tournamentDao().getTournamentById(trnId)!!.fixturesJson).first()
            val trnMatchId = repo.startTournamentFixtureMatch(
                tournamentId = trnId,
                fixtureId = fixture.id,
                tossWinner = teamAEntity.name,
                tossDecision = "BAT",
            )
            repo.recordDelivery(
                matchId = trnMatchId,
                inningsNumber = 1,
                batterName = "P1 Orig",
                nonStrikerName = "GT Player 2",
                bowlerName = "HH Player 1",
                runsOffBat = 4,
            )
            repo.updateTournamentAwardsAndComplete(
                tournamentId = trnId,
                awards = TournamentAwardsConfig(
                    mvpPlayerName = "P1 Orig",
                    mvpPlayerId = permId,
                    bestBatterName = "GT Player 2",
                ),
                prizesDistributed = false,
                markCompleted = false,
            )

            // Also create an independent quick match using teamA & teamB
            val quickMatchId = repo.createMatch(
                title = "Friendly",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = 6,
                playersPerTeam = 11,
                venue = "Ground",
                teamAName = teamAEntity.name,
                teamBName = teamBEntity.name,
                teamAId = teamAId,
                teamBId = teamBId,
                teamASquad = teamAOpts.map { it.name },
                teamBSquad = teamBOpts.map { it.name },
                teamAPlayers = teamAOpts,
                teamBPlayers = teamBOpts,
                initialStriker = "GT Player 2",
                initialNonStriker = "P1 Orig",
                initialBowler = "HH Player 1",
            )
            repo.overridePlayerOfMatch(quickMatchId, "GT Player 2")

            // Rename P1 Orig via renameTeamPlayer and GT Player 2 via saveTeam (Edit Team sheet flow)
            repo.renameTeamPlayer(teamAId, "gt_p_1", "Virat Roy").getOrThrow()
            val latestPlayers = CricHubJson.decodePlayers(db.teamDao().getTeamById(teamAId)!!.playersJson)
            repo.saveTeam(
                teamId = teamAId,
                name = teamAEntity.name,
                shortName = teamAEntity.shortName,
                city = teamAEntity.city,
                captainName = "Virat Roy",
                players = latestPlayers.map { item ->
                    if (item.id == "gt_p_2") item.copy(name = "Rohit Shaw") else item
                },
            )

            // Verify TeamEntity + Permanent profile
            val updatedTeam = db.teamDao().getTeamById(teamAId)!!
            assertEquals("Virat Roy", updatedTeam.captainName)
            assertEquals(listOf("Virat Roy", "Rohit Shaw"), CricHubJson.decodePlayers(updatedTeam.playersJson).map { it.name })
            assertEquals("Virat Roy", db.playerDao().getPlayerById(permId)!!.fullName)

            // Verify both matches (MatchPlayerEntity, squads, openers, PoM, deliveries)
            val trnMps = db.matchPlayerDao().getPlayersForMatch(trnMatchId)
            assertTrue(trnMps.any { it.teamPlayerId == "gt_p_1" && it.displayName == "Virat Roy" })
            assertTrue(trnMps.any { it.teamPlayerId == "gt_p_2" && it.displayName == "Rohit Shaw" })
            val deliveries = db.deliveryDao().getDeliveriesForMatch(trnMatchId)
            assertEquals("Virat Roy", deliveries.single().batterName)
            assertEquals("Rohit Shaw", deliveries.single().nonStrikerName)

            val quickMatch = db.matchDao().getMatchById(quickMatchId)!!
            assertEquals("Rohit Shaw", quickMatch.initialStrikerInnings1)
            assertEquals("Virat Roy", quickMatch.initialNonStrikerInnings1)
            assertEquals("Rohit Shaw", quickMatch.playerOfMatchOverride)
            assertEquals(listOf("Virat Roy", "Rohit Shaw"), CricHubJson.decodeStringList(quickMatch.teamASquadJson).take(2))

            // Verify Tournament registration + awards
            val trnConfig = CricHubJson.decodeTournamentExtendedConfig(db.tournamentDao().getTournamentById(trnId)!!.extendedConfigJson)
            val updatedRegA = trnConfig.registrations.first { it.id == regA.id }
            assertEquals("Virat Roy", updatedRegA.captainName)
            assertEquals(listOf("Virat Roy", "Rohit Shaw"), updatedRegA.squadNames)
            assertEquals(listOf("Virat Roy", "Rohit Shaw"), updatedRegA.squadPlayers.map { it.name })
            assertEquals("Virat Roy", trnConfig.awards.mvpPlayerName)
            assertEquals("Rohit Shaw", trnConfig.awards.bestBatterName)
        } finally {
            db.close()
        }
    }

    @Test
    fun `renaming players from Match syncs back to Team, Tournament, and sibling Match`() = runTest {
        val (db, repo) = createRepo()
        try {
            val teamAId = repo.saveTeam(
                name = "Keshpur Kings",
                shortName = "KK",
                city = "Keshpur",
                captainName = "",
                players = emptyList(),
            )
            val teamA = db.teamDao().getTeamById(teamAId)!!
            val teamAOpts = CricHubJson.decodePlayers(teamA.playersJson).map {
                TeamPlayerOption(id = it.id, name = it.name, role = it.role, permanentPlayerId = it.permanentPlayerId)
            }

            val trnId = repo.createTournament(
                name = "Keshpur Premier",
                format = TournamentFormat.KNOCKOUT,
                ballType = BallType.TENNIS_HARD,
                oversPerMatch = 6,
                cityRegion = "Keshpur",
                venue = "High School",
                startDateLabel = "Today",
                entryFeeInr = 0,
                prizePoolInr = 0,
                bannerUrl = null,
                teams = emptyList(),
                rulesSummary = "",
                autoGenerateFixtures = false,
            )
            val regA = repo.addTeamToTournament(
                tournamentId = trnId,
                teamSlot = SelectedTeamSlot(
                    teamId = teamAId,
                    name = teamA.name,
                    shortName = teamA.shortName,
                    city = teamA.city,
                    isExisting = true,
                    players = teamAOpts,
                ),
                manualTeamName = "",
                captainName = "",
                captainMobile = "",
                initialStatus = RegistrationStatus.CONFIRMED,
            ).getOrThrow()
            // Inline tournament-only team with default treg_ players
            val regB = repo.addTeamToTournament(
                tournamentId = trnId,
                teamSlot = null,
                manualTeamName = "Salboni Challengers",
                captainName = "",
                captainMobile = "",
                initialStatus = RegistrationStatus.CONFIRMED,
                squadNames = (1..11).map { "SC Player $it" },
            ).getOrThrow()

            repo.generateAndSaveFixtures(
                tournamentId = trnId,
                format = TournamentFormat.KNOCKOUT,
                startDateLabel = "Today",
                firstTimeSlot = "9:00 AM",
                randomizeSeeding = false,
                publishImmediately = true,
            ).getOrThrow()
            val fixture = CricHubJson.decodeTournamentFixtures(db.tournamentDao().getTournamentById(trnId)!!.fixturesJson).first()
            val trnMatchId = repo.startTournamentFixtureMatch(
                tournamentId = trnId,
                fixtureId = fixture.id,
                tossWinner = teamA.name,
                tossDecision = "BAT",
            )
            val quickMatchId = repo.createMatch(
                title = "Practice",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = 6,
                playersPerTeam = 11,
                venue = "Ground",
                teamAName = teamA.name,
                teamBName = "Local XI",
                teamAId = teamAId,
                teamASquad = teamAOpts.map { it.name },
                teamBSquad = listOf("Local 1", "Local 2"),
                teamAPlayers = teamAOpts,
            )

            // 1. Rename existing team's 3rd default player from Tournament Match via updatePlayerName
            val trnMps = db.matchPlayerDao().getPlayersForMatch(trnMatchId)
            val targetMpA3 = trnMps.first { it.teamName == teamA.name && it.displayName == "KK Player 3" }
            repo.updatePlayerName(
                target = PlayerEditTarget.MatchParticipant(matchId = trnMatchId, matchPlayerId = targetMpA3.id),
                newName = "Surya Paul",
            ).getOrThrow()

            // 2. Rename inline tournament team's 1st def_ player from Match via renamePlayer
            val scDefault1 = regB.squadNames.first()
            repo.renamePlayer(matchId = trnMatchId, oldName = scDefault1, newName = "Kiran Bose")

            // Assert TeamEntity, Tournament regA, and quickMatchId all received "Surya Paul"
            val updatedTeamPlayers = CricHubJson.decodePlayers(db.teamDao().getTeamById(teamAId)!!.playersJson)
            assertEquals("Surya Paul", updatedTeamPlayers.first { it.id == teamAOpts[2].id }.name)
            val quickMps = db.matchPlayerDao().getPlayersForMatch(quickMatchId)
            assertTrue(quickMps.any { it.teamPlayerId == teamAOpts[2].id && it.displayName == "Surya Paul" })

            val trnConfig = CricHubJson.decodeTournamentExtendedConfig(db.tournamentDao().getTournamentById(trnId)!!.extendedConfigJson)
            val updatedRegA = trnConfig.registrations.first { it.id == regA.id }
            val updatedRegB = trnConfig.registrations.first { it.id == regB.id }
            assertTrue(updatedRegA.squadNames.contains("Surya Paul"))
            assertTrue(updatedRegB.squadNames.contains("Kiran Bose"))
            assertTrue(updatedRegB.squadPlayers.any { it.name == "Kiran Bose" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `renaming players from Tournament syncs to Team, started Matches, and sibling Tournaments`() = runTest {
        val (db, repo) = createRepo()
        try {
            val teamAId = repo.saveTeam(
                name = "Chandrakona United",
                shortName = "CU",
                city = "Chandrakona",
                captainName = "",
                players = emptyList(),
            )
            val teamBId = repo.saveTeam(
                name = "Ghatal XI",
                shortName = "GXI",
                city = "Ghatal",
                captainName = "",
                players = emptyList(),
            )
            val teamA = db.teamDao().getTeamById(teamAId)!!
            val teamB = db.teamDao().getTeamById(teamBId)!!
            val teamAOpts = CricHubJson.decodePlayers(teamA.playersJson).map {
                TeamPlayerOption(id = it.id, name = it.name, role = it.role, permanentPlayerId = it.permanentPlayerId)
            }
            val teamBOpts = CricHubJson.decodePlayers(teamB.playersJson).map {
                TeamPlayerOption(id = it.id, name = it.name, role = it.role, permanentPlayerId = it.permanentPlayerId)
            }

            suspend fun setupTournament(title: String): Pair<String, String> {
                val trnId = repo.createTournament(
                    name = title,
                    format = TournamentFormat.KNOCKOUT,
                    ballType = BallType.TENNIS_HARD,
                    oversPerMatch = 6,
                    cityRegion = "Midnapore",
                    venue = "Town Ground",
                    startDateLabel = "Today",
                    entryFeeInr = 0,
                    prizePoolInr = 0,
                    bannerUrl = null,
                    teams = emptyList(),
                    rulesSummary = "",
                    autoGenerateFixtures = false,
                )
                val regA = repo.addTeamToTournament(
                    tournamentId = trnId,
                    teamSlot = SelectedTeamSlot(
                        teamId = teamAId,
                        name = teamA.name,
                        shortName = teamA.shortName,
                        city = teamA.city,
                        isExisting = true,
                        players = teamAOpts,
                    ),
                    manualTeamName = "",
                    captainName = "",
                    captainMobile = "",
                    initialStatus = RegistrationStatus.CONFIRMED,
                ).getOrThrow()
                repo.addTeamToTournament(
                    tournamentId = trnId,
                    teamSlot = SelectedTeamSlot(
                        teamId = teamBId,
                        name = teamB.name,
                        shortName = teamB.shortName,
                        city = teamB.city,
                        isExisting = true,
                        players = teamBOpts,
                    ),
                    manualTeamName = "",
                    captainName = "",
                    captainMobile = "",
                    initialStatus = RegistrationStatus.CONFIRMED,
                ).getOrThrow()
                return trnId to regA.id
            }

            val (trnA, regAId) = setupTournament("Cup Alpha")
            val (trnB, regBId) = setupTournament("Cup Beta")

            repo.generateAndSaveFixtures(
                tournamentId = trnA,
                format = TournamentFormat.KNOCKOUT,
                startDateLabel = "Today",
                firstTimeSlot = "9:00 AM",
                randomizeSeeding = false,
                publishImmediately = true,
            ).getOrThrow()
            val fxA = CricHubJson.decodeTournamentFixtures(db.tournamentDao().getTournamentById(trnA)!!.fixturesJson).first()
            val matchAId = repo.startTournamentFixtureMatch(trnA, fxA.id, tossWinner = teamA.name, tossDecision = "BAT")

            val quickMatchId = repo.createMatch(
                title = "Warmup",
                matchType = MatchType.QUICK,
                ballType = BallType.TENNIS_HARD,
                overs = 6,
                playersPerTeam = 11,
                venue = "Town Ground",
                teamAName = teamA.name,
                teamBName = teamB.name,
                teamAId = teamAId,
                teamBId = teamBId,
                teamASquad = teamAOpts.map { it.name },
                teamBSquad = teamBOpts.map { it.name },
                teamAPlayers = teamAOpts,
                teamBPlayers = teamBOpts,
            )

            // 1. Inline rename from Tournament A (OrganizerTeamsTab pencil button)
            repo.updatePlayerName(
                target = PlayerEditTarget.TournamentSquadMember(
                    tournamentId = trnA,
                    regId = regAId,
                    teamPlayerId = teamAOpts[3].id,
                ),
                newName = "Subham Das",
            ).getOrThrow()

            // 2. Manage roster save from Tournament B (updateTeamRegistrationSquadOptions)
            val updatedOptsForB = teamAOpts.mapIndexed { idx, opt ->
                when (idx) {
                    3 -> opt.copy(name = "Subham Das")
                    4 -> opt.copy(name = "Debu Ghosh")
                    else -> opt
                }
            }
            repo.updateTeamRegistrationSquadOptions(trnB, regBId, updatedOptsForB)

            // Assert TeamEntity, Tournament A, Tournament B, Match A, and Quick Match all synced
            val syncedTeamNames = CricHubJson.decodePlayers(db.teamDao().getTeamById(teamAId)!!.playersJson).map { it.name }
            assertEquals("Subham Das", syncedTeamNames[3])
            assertEquals("Debu Ghosh", syncedTeamNames[4])

            val trnAConfig = CricHubJson.decodeTournamentExtendedConfig(db.tournamentDao().getTournamentById(trnA)!!.extendedConfigJson)
            val trnBConfig = CricHubJson.decodeTournamentExtendedConfig(db.tournamentDao().getTournamentById(trnB)!!.extendedConfigJson)
            assertEquals("Subham Das", trnAConfig.registrations.first { it.id == regAId }.squadNames[3])
            assertEquals("Debu Ghosh", trnAConfig.registrations.first { it.id == regAId }.squadNames[4])
            assertEquals("Subham Das", trnBConfig.registrations.first { it.id == regBId }.squadNames[3])
            assertEquals("Debu Ghosh", trnBConfig.registrations.first { it.id == regBId }.squadNames[4])

            val matchAMps = db.matchPlayerDao().getPlayersForMatch(matchAId)
            assertTrue(matchAMps.any { it.teamPlayerId == teamAOpts[3].id && it.displayName == "Subham Das" })
            assertTrue(matchAMps.any { it.teamPlayerId == teamAOpts[4].id && it.displayName == "Debu Ghosh" })

            val quickMps = db.matchPlayerDao().getPlayersForMatch(quickMatchId)
            assertTrue(quickMps.any { it.teamPlayerId == teamAOpts[3].id && it.displayName == "Subham Das" })
            assertTrue(quickMps.any { it.teamPlayerId == teamAOpts[4].id && it.displayName == "Debu Ghosh" })
        } finally {
            db.close()
        }
    }
}

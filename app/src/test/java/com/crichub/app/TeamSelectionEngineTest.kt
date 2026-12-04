package com.crichub.app

import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.QuickMatchDraft
import com.crichub.app.domain.scoring.SelectedTeamSlot
import com.crichub.app.domain.scoring.StandardMatchDraft
import com.crichub.app.domain.scoring.TeamCandidate
import com.crichub.app.domain.scoring.TeamPlayerOption
import com.crichub.app.domain.scoring.TeamSelectionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamSelectionEngineTest {

    private fun sampleCandidate(
        id: String,
        name: String,
        shortName: String = "",
        city: String = "Howrah",
        playerCount: Int = 11,
        updatedAtMillis: Long = 100L,
    ): TeamCandidate = TeamCandidate(
        id = id,
        name = name,
        shortName = shortName.ifBlank { TeamSelectionEngine.deriveShortName(name) },
        city = city,
        players = (1..playerCount).map { idx ->
            TeamPlayerOption(
                id = "${id}_p$idx",
                name = "$name Player $idx",
                role = "ALL_ROUNDER",
                permanentPlayerId = "perm_${id}_$idx",
            )
        },
        updatedAtMillis = updatedAtMillis,
    )

    @Test
    fun `1_selecting_existing_team_retains_permanent_id_and_registered_players`() {
        val belur = sampleCandidate(id = "team_belur", name = "Belur Warriors", playerCount = 12)
        val result = TeamSelectionEngine.selectExistingTeam(belur, opposingSlot = null)

        assertTrue(result.isSuccess)
        val slot = result.getOrThrow()
        assertEquals("team_belur", slot.teamId)
        assertTrue(slot.isExisting)
        assertTrue(slot.isSavedToMyTeams)
        assertEquals(12, slot.players.size)
        assertEquals("perm_team_belur_1", slot.players.first().permanentPlayerId)

        val squad = TeamSelectionEngine.buildInitialSquadNames(slot, "Opponent", isTeamA = true, squadSize = 11)
        assertEquals(12, squad.size)
        assertEquals("Belur Warriors Player 1", squad.first())
    }

    @Test
    fun `2_searching_and_filtering_ranks_recent_first_and_normalizes_whitespace_case`() {
        val t1 = sampleCandidate(id = "t1", name = "Belur Warriors", city = "Howrah", updatedAtMillis = 100L)
        val t2 = sampleCandidate(id = "t2", name = "Royal Strikers", city = "Kolkata", updatedAtMillis = 500L)
        val t3 = sampleCandidate(id = "t3", name = "Howrah Blasters", city = "Belur", updatedAtMillis = 300L)

        val allResult = TeamSelectionEngine.filterAndRankTeams(
            query = "",
            allTeams = listOf(t1, t2, t3),
            recentTeamIds = listOf("t3", "t1"),
        )
        assertEquals(listOf("t3", "t1"), allResult.recentTeams.map { it.id })
        assertEquals(listOf("t2"), allResult.otherMatchingTeams.map { it.id })
        assertFalse(allResult.canCreateInline)

        val queryResult = TeamSelectionEngine.filterAndRankTeams(
            query = "  belur   warriors ",
            allTeams = listOf(t1, t2, t3),
            recentTeamIds = listOf("t3", "t1"),
        )
        assertEquals("belur warriors", queryResult.normalizedQuery)
        assertTrue(queryResult.hasExactNameMatch)
        assertEquals(listOf("t1"), queryResult.recentTeams.map { it.id })
        assertTrue(queryResult.otherMatchingTeams.isEmpty())
        assertTrue(queryResult.canCreateInline)
    }

    @Test
    fun `3_creating_new_team_inline_builds_temporary_id_and_default_squad`() {
        val result = TeamSelectionEngine.createInlineNewTeam(
            rawName = "  Bengal   Titans ",
            opposingSlot = null,
            isTeamA = true,
            squadSize = 11,
        )

        assertTrue(result.isSuccess)
        val slot = result.getOrThrow()
        assertEquals("Bengal Titans", slot.name)
        assertTrue(slot.teamId.startsWith("tmp_team_"))
        assertFalse(slot.isExisting)
        assertFalse(slot.isSavedToMyTeams)
        assertEquals(11, slot.players.size)
        assertTrue(slot.players.all { it.permanentPlayerId == null })

        // Empty team name rejected
        val emptyResult = TeamSelectionEngine.createInlineNewTeam(
            rawName = "   ",
            opposingSlot = null,
            isTeamA = true,
            squadSize = 11,
        )
        assertTrue(emptyResult.isFailure)
    }

    @Test
    fun `4_existing_vs_existing_combination_succeeds_with_distinct_ids`() {
        val tA = sampleCandidate(id = "team_a", name = "Belur Warriors")
        val tB = sampleCandidate(id = "team_b", name = "Royal Strikers")

        val slotA = TeamSelectionEngine.selectExistingTeam(tA, null).getOrThrow()
        val slotB = TeamSelectionEngine.selectExistingTeam(tB, slotA).getOrThrow()

        assertTrue(slotA.isExisting && slotB.isExisting)
        assertNotEquals(slotA.teamId, slotB.teamId)
    }

    @Test
    fun `5_new_vs_new_combination_keeps_unique_ids_even_with_similar_names`() {
        val slotA = TeamSelectionEngine.createInlineNewTeam("Sunday XI", null, isTeamA = true, squadSize = 8).getOrThrow()
        val slotB = TeamSelectionEngine.createInlineNewTeam("Sunday XI", slotA, isTeamA = false, squadSize = 8).getOrThrow()

        assertFalse(slotA.isExisting)
        assertFalse(slotB.isExisting)
        assertNotEquals(slotA.teamId, slotB.teamId)
    }

    @Test
    fun `6_existing_vs_new_and_new_vs_existing_combinations_work_cleanly`() {
        val saved = sampleCandidate(id = "team_saved", name = "Liluah Legends")

        // Existing vs New
        val slotA1 = TeamSelectionEngine.selectExistingTeam(saved, null).getOrThrow()
        val slotB1 = TeamSelectionEngine.createInlineNewTeam("Guest XI", slotA1, isTeamA = false, squadSize = 11).getOrThrow()
        assertTrue(slotA1.isExisting)
        assertFalse(slotB1.isExisting)
        assertNotEquals(slotA1.teamId, slotB1.teamId)

        // New vs Existing
        val slotA2 = TeamSelectionEngine.createInlineNewTeam("Park Strikers", null, isTeamA = true, squadSize = 11).getOrThrow()
        val slotB2 = TeamSelectionEngine.selectExistingTeam(saved, slotA2).getOrThrow()
        assertFalse(slotA2.isExisting)
        assertTrue(slotB2.isExisting)
        assertNotEquals(slotA2.teamId, slotB2.teamId)
    }

    @Test
    fun `7_prevents_same_team_id_from_playing_against_itself`() {
        val saved = sampleCandidate(id = "team_dup", name = "Howrah Kings")
        val slotA = TeamSelectionEngine.selectExistingTeam(saved, null).getOrThrow()

        val duplicateAttempt = TeamSelectionEngine.selectExistingTeam(saved, slotA)
        assertTrue(duplicateAttempt.isFailure)

        val inlineCollision = TeamSelectionEngine.createInlineNewTeam(
            rawName = "Other",
            opposingSlot = slotA,
            isTeamA = false,
            squadSize = 11,
            generatedTeamId = slotA.teamId,
        )
        assertTrue(inlineCollision.isFailure)
    }

    @Test
    fun `8_changing_selected_team_resets_squad_without_retaining_old_players`() {
        val oldTeam = sampleCandidate(id = "old", name = "Old Stars", playerCount = 6)
        val newTeam = sampleCandidate(id = "new", name = "Fresh Titans", playerCount = 9)

        val firstSlot = TeamSelectionEngine.selectExistingTeam(oldTeam, null).getOrThrow()
        val firstSquad = TeamSelectionEngine.buildInitialSquadNames(firstSlot, "Opp", true, 11)
        assertEquals(6, firstSquad.size)
        assertTrue(firstSquad.all { it.startsWith("Old Stars") })

        val secondSlot = TeamSelectionEngine.selectExistingTeam(newTeam, null).getOrThrow()
        val secondSquad = TeamSelectionEngine.buildInitialSquadNames(secondSlot, "Opp", true, 11)
        assertEquals(9, secondSquad.size)
        assertTrue(secondSquad.none { it.startsWith("Old Stars") })
        assertTrue(secondSquad.all { it.startsWith("Fresh Titans") })
    }

    @Test
    fun `9_idempotent_save_to_my_teams_and_identical_name_separation`() {
        val existingNamed = sampleCandidate(id = "team_existing_bt", name = "Bengal Titans")

        // Typing identical name still surfaces existing match AND allows creating separate new team
        val filter = TeamSelectionEngine.filterAndRankTeams(
            query = "Bengal Titans",
            allTeams = listOf(existingNamed),
            recentTeamIds = emptyList(),
        )
        assertTrue(filter.hasExactNameMatch)
        assertTrue(filter.canCreateInline)

        val tempSlot = TeamSelectionEngine.createInlineNewTeam(
            rawName = "Bengal Titans",
            opposingSlot = null,
            isTeamA = true,
            squadSize = 11,
            generatedTeamId = "tmp_team_abc123",
        ).getOrThrow()
        assertNotEquals(existingNamed.id, tempSlot.teamId)

        // Promoting temporary team produces deterministic permanent ID without duplication
        val permId = TeamSelectionEngine.toPermanentTeamId(tempSlot.teamId)
        assertEquals("team_abc123", permId)
        assertEquals("team_abc123", TeamSelectionEngine.toPermanentTeamId(permId))

        val promoted = TeamSelectionEngine.promoteNewTeamToSaved(tempSlot, permId)
        assertTrue(promoted.isExisting)
        assertTrue(promoted.isSavedToMyTeams)
        assertEquals(permId, promoted.teamId)
        // Re-promoting is a no-op
        assertEquals(promoted, TeamSelectionEngine.promoteNewTeamToSaved(promoted, permId))
    }

    @Test
    fun `10_offline_search_and_inline_creation_work_from_cached_teams`() {
        val cachedTeams = listOf(
            sampleCandidate(id = "cached_1", name = "Offline XI", city = "Bally"),
        )
        val filter = TeamSelectionEngine.filterAndRankTeams(
            query = "Bally",
            allTeams = cachedTeams,
            recentTeamIds = emptyList(),
        )
        assertEquals(1, filter.otherMatchingTeams.size)

        val offlineNew = TeamSelectionEngine.createInlineNewTeam("Bally Juniors", null, isTeamA = false, squadSize = 11)
        assertTrue(offlineNew.isSuccess)
        assertEquals(11, offlineNew.getOrThrow().players.size)
    }

    @Test
    fun `11_draft_persistence_roundtrip_restores_quick_and_standard_selections`() {
        val existing = sampleCandidate(id = "team_1", name = "Belur Warriors")
        val slotA = TeamSelectionEngine.selectExistingTeam(existing, null).getOrThrow()
        val slotB = TeamSelectionEngine.createInlineNewTeam("Guest XI", slotA, isTeamA = false, squadSize = 11).getOrThrow()

        val quickDraft = QuickMatchDraft(
            teamASlot = slotA,
            teamBSlot = slotB,
            teamASquad = slotA.players.map { it.name },
            teamBSquad = slotB.players.map { it.name },
            overs = 10,
            playersPerTeam = 11,
            ballType = BallType.LEATHER,
            venue = "Eden Gardens Practice",
        )
        val encodedQuick = CricHubJson.json.encodeToString(QuickMatchDraft.serializer(), quickDraft)
        val decodedQuick = CricHubJson.json.decodeFromString(QuickMatchDraft.serializer(), encodedQuick)
        assertEquals(quickDraft, decodedQuick)
        assertEquals("team_1", decodedQuick.teamASlot?.teamId)
        assertFalse(decodedQuick.teamBSlot?.isExisting ?: true)

        val stdDraft = StandardMatchDraft(
            title = "Weekend Cup",
            matchType = MatchType.TOURNAMENT,
            teamASlot = slotA,
            teamBSlot = slotB,
            teamASquad = listOf("Player A"),
            teamBSquad = listOf("Player B"),
            overs = 15,
            playersPerTeam = 9,
        )
        val encodedStd = CricHubJson.json.encodeToString(StandardMatchDraft.serializer(), stdDraft)
        val decodedStd = CricHubJson.json.decodeFromString(StandardMatchDraft.serializer(), encodedStd)
        assertEquals(stdDraft, decodedStd)
        assertNotNull(decodedStd.teamASlot)
        assertNull(StandardMatchDraft().teamASlot)
    }

    @Test
    fun `12_default_player_initialization_respects_11_default_and_custom_squad_size_resizing`() {
        val defaultNew = TeamSelectionEngine.createInlineNewTeam("Shibpur Club", null, isTeamA = true, squadSize = 11).getOrThrow()
        assertEquals(11, defaultNew.players.size)

        val resizedTo8 = TeamSelectionEngine.resizeNewTeamSquad(defaultNew, "Opponent", isTeamA = true, newSquadSize = 8)
        assertEquals(8, resizedTo8.players.size)
        assertEquals(defaultNew.teamId, resizedTo8.teamId)

        // Existing team is NOT overwritten by resizeNewTeamSquad
        val existingSlot = TeamSelectionEngine.selectExistingTeam(
            sampleCandidate(id = "e1", name = "Registered XI", playerCount = 14),
            null,
        ).getOrThrow()
        val unchanged = TeamSelectionEngine.resizeNewTeamSquad(existingSlot, "Opponent", isTeamA = true, newSquadSize = 7)
        assertEquals(14, unchanged.players.size)
    }
}

package com.crichub.app.domain.scoring

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class TeamPlayerOption(
    val id: String,
    val name: String,
    val role: String = "ALL_ROUNDER",
    val permanentPlayerId: String? = null,
)

@Serializable
data class TeamCandidate(
    val id: String,
    val name: String,
    val shortName: String = "",
    val city: String = "",
    val logoUrl: String? = null,
    val players: List<TeamPlayerOption> = emptyList(),
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class SelectedTeamSlot(
    val teamId: String,
    val name: String,
    val shortName: String,
    val city: String = "",
    val logoUrl: String? = null,
    val isExisting: Boolean,
    val players: List<TeamPlayerOption> = emptyList(),
    val isSavedToMyTeams: Boolean = isExisting,
)

data class TeamFilterResult(
    val recentTeams: List<TeamCandidate>,
    val otherMatchingTeams: List<TeamCandidate>,
    val normalizedQuery: String,
    val hasExactNameMatch: Boolean,
    val canCreateInline: Boolean,
)

@Serializable
data class QuickMatchDraft(
    val teamASlot: SelectedTeamSlot? = null,
    val teamBSlot: SelectedTeamSlot? = null,
    val teamASquad: List<String> = emptyList(),
    val teamBSquad: List<String> = emptyList(),
    val overs: Int = 6,
    val playersPerTeam: Int = 11,
    val ballType: BallType = BallType.TENNIS_HARD,
    val venue: String = "",
    val matchTitle: String = "",
    val wideRuns: Int = 1,
    val noBallRuns: Int = 1,
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val freeHit: Boolean = true,
    val lastManBatting: Boolean = false,
    val maxOversPerBowler: Int = 0,
    val playingFormat: PlayingFormat = PlayingFormat.SHORT_TO_LONG,
    val playingConditions: PlayingConditions = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG),
    val bannerUrl: String? = null,
)

@Serializable
data class StandardMatchDraft(
    val title: String = "Sunday Premier League",
    val matchType: MatchType = MatchType.STANDARD,
    val ballType: BallType = BallType.TENNIS_HARD,
    val playingFormat: PlayingFormat = PlayingFormat.SHORT_TO_LONG,
    val playingConditions: PlayingConditions = PlayingConditions(format = PlayingFormat.SHORT_TO_LONG),
    val venue: String = "",
    val dateTimeLabel: String = "Sun, 9:00 AM",
    val bannerUrl: String? = null,
    val teamASlot: SelectedTeamSlot? = null,
    val teamBSlot: SelectedTeamSlot? = null,
    val teamASquad: List<String> = emptyList(),
    val teamBSquad: List<String> = emptyList(),
    val overs: Int = 12,
    val ballsPerOver: Int = 6,
    val playersPerTeam: Int = 8,
    val maxOversPerBowler: Int = 3,
    val wideRuns: Int = 1,
    val noBallRuns: Int = 1,
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val freeHit: Boolean = true,
    val lastManBatting: Boolean = false,
)

object TeamSelectionEngine {

    private val whitespaceRegex = Regex("\\s+")

    fun normalizeTeamName(raw: String): String =
        raw.trim().replace(whitespaceRegex, " ")

    fun generateStableLocalTeamId(): String =
        "tmp_team_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    fun toPermanentTeamId(localOrExistingId: String): String {
        val stripped = localOrExistingId
            .removePrefix("tmp_team_")
            .removePrefix("team_")
            .trim()
        return if (stripped.isNotBlank()) "team_$stripped" else "team_${UUID.randomUUID().toString().replace("-", "").take(14)}"
    }

    fun deriveShortName(teamName: String): String {
        val clean = normalizeTeamName(teamName)
        if (clean.isBlank()) return "XI"
        val words = clean.split(" ").filter { it.isNotBlank() }
        return if (words.size >= 2) {
            words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
        } else {
            clean.take(3).uppercase()
        }
    }

    fun filterAndRankTeams(
        query: String,
        allTeams: List<TeamCandidate>,
        recentTeamIds: List<String>,
        excludedTeamId: String? = null,
    ): TeamFilterResult {
        val normalizedQuery = normalizeTeamName(query)
        val filtered = allTeams
            .filter { candidate ->
                normalizedQuery.isBlank() ||
                    candidate.name.contains(normalizedQuery, ignoreCase = true) ||
                    candidate.shortName.contains(normalizedQuery, ignoreCase = true) ||
                    candidate.city.contains(normalizedQuery, ignoreCase = true)
            }

        val recentRank = recentTeamIds.withIndex().associate { (idx, id) -> id to idx }
        val recentTeams = filtered
            .filter { it.id in recentRank }
            .sortedBy { recentRank[it.id] ?: Int.MAX_VALUE }
        val recentSet = recentTeams.map { it.id }.toSet()
        val otherMatchingTeams = filtered
            .filter { it.id !in recentSet }
            .sortedByDescending { it.updatedAtMillis }

        val hasExactNameMatch = normalizedQuery.isNotBlank() && allTeams.any {
            it.id != excludedTeamId && normalizeTeamName(it.name).equals(normalizedQuery, ignoreCase = true)
        }

        return TeamFilterResult(
            recentTeams = recentTeams,
            otherMatchingTeams = otherMatchingTeams,
            normalizedQuery = normalizedQuery,
            hasExactNameMatch = hasExactNameMatch,
            canCreateInline = normalizedQuery.isNotBlank(),
        )
    }

    fun selectExistingTeam(
        candidate: TeamCandidate,
        opposingSlot: SelectedTeamSlot?,
    ): Result<SelectedTeamSlot> {
        if (opposingSlot != null && opposingSlot.teamId == candidate.id) {
            return Result.failure(
                IllegalStateException("${candidate.name} is already selected as the opposing team.")
            )
        }
        return Result.success(
            SelectedTeamSlot(
                teamId = candidate.id,
                name = normalizeTeamName(candidate.name),
                shortName = candidate.shortName.ifBlank { deriveShortName(candidate.name) },
                city = candidate.city,
                logoUrl = candidate.logoUrl,
                isExisting = true,
                players = candidate.players,
                isSavedToMyTeams = true,
            )
        )
    }

    fun createInlineNewTeam(
        rawName: String,
        opposingSlot: SelectedTeamSlot?,
        isTeamA: Boolean,
        squadSize: Int,
        generatedTeamId: String = generateStableLocalTeamId(),
    ): Result<SelectedTeamSlot> {
        val normalized = normalizeTeamName(rawName)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Team name cannot be empty."))
        }
        if (opposingSlot != null && opposingSlot.teamId == generatedTeamId) {
            return Result.failure(IllegalStateException("Opposing teams cannot share the same team ID."))
        }
        val safeCount = squadSize.coerceIn(2, 15)
        val opponentName = opposingSlot?.name?.ifBlank { if (isTeamA) "Team B" else "Team A" }
            ?: if (isTeamA) "Team B" else "Team A"
        val defaultNames = generateMatchSquadForTeam(
            teamName = normalized,
            opponentTeamName = opponentName,
            isTeamA = isTeamA,
            count = safeCount,
        )
        val defaultPlayers = defaultNames.mapIndexed { idx, playerName ->
            TeamPlayerOption(
                id = "${generatedTeamId}_p_${idx + 1}",
                name = playerName,
                role = "ALL_ROUNDER",
                permanentPlayerId = null,
            )
        }
        return Result.success(
            SelectedTeamSlot(
                teamId = generatedTeamId,
                name = normalized,
                shortName = deriveShortName(normalized),
                city = "",
                logoUrl = null,
                isExisting = false,
                players = defaultPlayers,
                isSavedToMyTeams = false,
            )
        )
    }

    fun buildInitialSquadNames(
        slot: SelectedTeamSlot?,
        opponentName: String,
        isTeamA: Boolean,
        squadSize: Int,
    ): List<String> {
        if (slot == null) return emptyList()
        val safeCount = squadSize.coerceIn(2, 15)
        return if (slot.isExisting) {
            val registered = slot.players.map { it.name.trim() }.filter { it.isNotBlank() }
            if (registered.isNotEmpty()) {
                registered
            } else {
                generateMatchSquadForTeam(slot.name, opponentName, isTeamA, safeCount)
            }
        } else {
            val existingDefaults = slot.players.map { it.name.trim() }.filter { it.isNotBlank() }
            if (existingDefaults.size == safeCount) {
                existingDefaults
            } else {
                generateMatchSquadForTeam(slot.name, opponentName, isTeamA, safeCount)
            }
        }
    }

    fun resizeNewTeamSquad(
        slot: SelectedTeamSlot,
        opponentName: String,
        isTeamA: Boolean,
        newSquadSize: Int,
    ): SelectedTeamSlot {
        if (slot.isExisting) return slot
        val safeCount = newSquadSize.coerceIn(2, 15)
        val newNames = generateMatchSquadForTeam(slot.name, opponentName, isTeamA, safeCount)
        val newPlayers = newNames.mapIndexed { idx, name ->
            TeamPlayerOption(
                id = "${slot.teamId}_p_${idx + 1}",
                name = name,
                role = "ALL_ROUNDER",
                permanentPlayerId = null,
            )
        }
        return slot.copy(players = newPlayers)
    }

    fun promoteNewTeamToSaved(
        slot: SelectedTeamSlot,
        permanentTeamId: String = toPermanentTeamId(slot.teamId),
    ): SelectedTeamSlot {
        if (slot.isExisting && slot.isSavedToMyTeams) return slot
        return slot.copy(
            teamId = permanentTeamId,
            isExisting = true,
            isSavedToMyTeams = true,
        )
    }

    /**
     * Maps ordered display [squadNames] back to [TeamPlayerOption] identities from [slot],
     * matching one-to-one by trimmed case-insensitive name so registered team player IDs and
     * permanent CricHub profile links are preserved while ad-hoc match guests stay isolated.
     */
    fun resolveSquadPlayerOptions(
        slot: SelectedTeamSlot?,
        squadNames: List<String>,
        teamPrefix: String,
    ): List<TeamPlayerOption> {
        val candidatePlayers = slot?.players.orEmpty()
        val usedIndices = mutableSetOf<Int>()
        return squadNames.mapIndexedNotNull { idx, rawName ->
            val clean = rawName.trim()
            if (clean.isBlank()) return@mapIndexedNotNull null
            val exactIdx = candidatePlayers.indexOfFirst { cand ->
                candidatePlayers.indexOf(cand) !in usedIndices &&
                    cand.name.trim() == clean
            }.let { firstMatch ->
                if (firstMatch >= 0) firstMatch
                else candidatePlayers.indices.firstOrNull { i ->
                    i !in usedIndices && candidatePlayers[i].name.trim().equals(clean, ignoreCase = true)
                } ?: -1
            }
            if (exactIdx >= 0) {
                usedIndices += exactIdx
                val matched = candidatePlayers[exactIdx]
                matched.copy(name = clean)
            } else {
                TeamPlayerOption(
                    id = "${teamPrefix}_tmp_${idx + 1}_${clean.lowercase().hashCode().toUInt().toString(16)}",
                    name = clean,
                    role = "ALL_ROUNDER",
                    permanentPlayerId = null,
                )
            }
        }
    }
}

package com.crichub.app.domain.scoring

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class BallType(val displayName: String) {
    TENNIS_HARD("Hard Tennis"),
    TENNIS_SOFT("Soft Tennis"),
    LEATHER("Leather Ball"),
    OTHER("Other"),
}

@Serializable
enum class PlayingFormat(
    val code: String,
    val displayName: String,
    val subtitle: String,
    val defaultPitchLengthYards: Int? = null,
    val defaultBowlingStyle: String? = null,
    val defaultRunUp: String? = null,
) {
    SHORT_TO_LONG(
        code = "SHORT_TO_LONG",
        displayName = "Short-to-Long",
        subtitle = "Shorter pitch with standing delivery.",
        defaultPitchLengthYards = 16,
        defaultBowlingStyle = "Standing delivery / Throw",
        defaultRunUp = "No run-up",
    ),
    FULL_FAIR_ACTION(
        code = "FULL_FAIR_ACTION",
        displayName = "Full Fair Action",
        subtitle = "Conventional bowling action with run-up.",
        defaultPitchLengthYards = 22,
        defaultBowlingStyle = "Conventional bowling action",
        defaultRunUp = "Unrestricted run-up",
    ),
    BOX_CRICKET(
        code = "BOX_CRICKET",
        displayName = "Box Cricket",
        subtitle = "Enclosed playing area with configurable rules.",
        defaultPitchLengthYards = 14,
        defaultBowlingStyle = "Controlled delivery",
        defaultRunUp = "Short run-up",
    ),
    CUSTOM(
        code = "CUSTOM",
        displayName = "Custom Format",
        subtitle = "Define your own playing conditions.",
        defaultPitchLengthYards = null,
        defaultBowlingStyle = null,
        defaultRunUp = null,
    ),
    NOT_SPECIFIED(
        code = "NOT_SPECIFIED",
        displayName = "Not specified",
        subtitle = "Playing format not specified",
        defaultPitchLengthYards = null,
        defaultBowlingStyle = null,
        defaultRunUp = null,
    );

    companion object {
        fun fromCode(code: String?): PlayingFormat {
            if (code.isNullOrBlank()) return NOT_SPECIFIED
            return entries.firstOrNull {
                it.name.equals(code, ignoreCase = true) || it.code.equals(code, ignoreCase = true)
            } ?: NOT_SPECIFIED
        }
    }
}

@Serializable
data class PlayingConditions(
    val format: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val customFormatName: String = "",
    val customFormatDescription: String = "",
    val pitchLengthYards: Int? = null,
    val bowlingDeliveryStyle: String = "",
    val runUpRestrictions: String = "",
    val customRules: List<String> = emptyList(),
) {
    val displayFormatLabel: String
        get() = when (format) {
            PlayingFormat.CUSTOM -> customFormatName.trim().ifBlank { format.displayName }
            else -> format.displayName
        }

    val displaySummary: String
        get() = buildList {
            add(displayFormatLabel)
            if (pitchLengthYards != null && pitchLengthYards > 0) add("$pitchLengthYards yds pitch")
            if (bowlingDeliveryStyle.isNotBlank()) add(bowlingDeliveryStyle.trim())
            if (runUpRestrictions.isNotBlank()) add(runUpRestrictions.trim())
        }.joinToString(" · ")
}

@Serializable
enum class MatchType(val displayName: String) {
    QUICK("Quick Match"),
    STANDARD("Standard Match"),
    TOURNAMENT("Tournament"),
}

@Serializable
enum class MatchStatus {
    SCHEDULED,
    LIVE,
    INNINGS_BREAK,
    INTERRUPTED,
    COMPLETED,
    ABANDONED,
}

@Serializable
enum class MatchVisibility {
    PRIVATE,
    PUBLIC,
}

@Serializable
enum class ExtraType {
    NONE,
    WIDE,
    NO_BALL,
    BYE,
    LEG_BYE,
    PENALTY,
}

@Serializable
enum class WicketKind(val displayName: String, val creditsBowler: Boolean, val countsAsTeamWicket: Boolean) {
    BOWLED("Bowled", true, true),
    CAUGHT("Caught", true, true),
    LBW("LBW", true, true),
    RUN_OUT("Run Out", false, true),
    STUMPED("Stumped", true, true),
    HIT_WICKET("Hit Wicket", true, true),
    RETIRED_OUT("Retired Out", false, true),
    RETIRED_HURT("Retired Hurt", false, false),
}

@Serializable
enum class PlayerRole(val label: String) {
    BATTER("Batter"),
    BOWLER("Bowler"),
    ALL_ROUNDER("All-Rounder"),
    WICKETKEEPER("Wicketkeeper"),
}

@Serializable
enum class ProfileOwnershipStatus(val label: String) {
    TEMPORARY("Temporary"),
    UNCLAIMED("Unclaimed Profile"),
    CLAIMED("Claimed Profile"),
}

@Serializable
data class MatchRules(
    val wideRuns: Int = 1,
    val noBallRuns: Int = 1,
    val rebowlWide: Boolean = true,
    val rebowlNoBall: Boolean = true,
    val freeHitOnNoBall: Boolean = true,
    val lastManBatting: Boolean = false,
    val powerplayOvers: Int = 2,
    val declareAllowed: Boolean = true,
    val ballsPerOver: Int = 6,
    val maxOversPerBowler: Int = 0,
)

@Serializable
enum class PlayerOriginType {
    REGISTERED,
    TEMPORARY,
    DEFAULT,
}

data class MatchParticipantInfo(
    val matchPlayerId: String,
    val displayName: String,
    val teamName: String = "",
    val teamId: String? = null,
    val teamPlayerId: String? = null,
    val permanentPlayerId: String? = null,
    val originType: PlayerOriginType = PlayerOriginType.TEMPORARY,
)

@Serializable
data class MatchSetup(
    val matchId: String,
    val title: String,
    val matchType: MatchType = MatchType.QUICK,
    val ballType: BallType = BallType.TENNIS_HARD,
    val overs: Int = 8,
    val playersPerTeam: Int = 11,
    val venue: String = "",
    val scheduledTimeLabel: String = "",
    val bannerUrl: String? = null,
    val teamAName: String,
    val teamBName: String,
    val teamASquad: List<String> = emptyList(),
    val teamBSquad: List<String> = emptyList(),
    val teamAPlayers: List<TeamPlayerOption> = emptyList(),
    val teamBPlayers: List<TeamPlayerOption> = emptyList(),
    val tossWinner: String = "",
    val tossDecision: String = "BAT",
    val battingFirstTeam: String = teamAName,
    val tournamentId: String? = null,
    val rules: MatchRules = MatchRules(),
    val playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val playingConditions: PlayingConditions = PlayingConditions(),
)

@Serializable
data class DeliveryEvent(
    val id: String,
    val matchId: String,
    val inningsNumber: Int,
    val sequence: Int,
    val batterName: String,
    val nonStrikerName: String,
    val bowlerName: String,
    val runsOffBat: Int = 0,
    val extraType: ExtraType = ExtraType.NONE,
    val extraRuns: Int = 0,
    val wicketKind: WicketKind? = null,
    val dismissedBatterName: String? = null,
    val fielderName: String? = null,
    val manualStrikerAfter: String? = null,
    val manualNonStrikerAfter: String? = null,
    val manualBowlerAfter: String? = null,
    val commentaryOverride: String? = null,
    val undone: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val batterMatchPlayerId: String? = null,
    val nonStrikerMatchPlayerId: String? = null,
    val bowlerMatchPlayerId: String? = null,
    val dismissedMatchPlayerId: String? = null,
    val fielderMatchPlayerId: String? = null,
    val manualStrikerAfterMatchPlayerId: String? = null,
    val manualNonStrikerAfterMatchPlayerId: String? = null,
    val manualBowlerAfterMatchPlayerId: String? = null,
)

@Serializable
data class MatchPlayer(
    val id: String = UUID.randomUUID().toString(),
    val matchId: String,
    val teamId: String? = null,
    val teamName: String,
    val teamPlayerId: String? = null,
    val permanentPlayerId: String? = null,
    val displayName: String,
    val role: PlayerRole = PlayerRole.ALL_ROUNDER,
    val isCaptain: Boolean = false,
    val isWicketKeeper: Boolean = false,
    val squadIndex: Int = 0,
    val originType: PlayerOriginType = PlayerOriginType.TEMPORARY,
    val nameUpdatedAtMillis: Long = 0L,
    val lastUpdatedByUid: String? = null,
)

@Serializable
data class PlayerProfile(
    val id: String = UUID.randomUUID().toString(),
    val publicPlayerId: String, // e.g. "CH-8K29F4"
    val fullName: String,
    val nickname: String? = null,
    val photoUrl: String? = null,
    val city: String? = null,
    val district: String? = null,
    val state: String? = null,
    val country: String = "India",
    val playingRole: PlayerRole = PlayerRole.ALL_ROUNDER,
    val battingStyle: String = "Right-handed",
    val bowlingArm: String = "Right-arm",
    val bowlingStyle: String = "Medium",
    val preferredFormat: String = "Tennis Ball",
    val preferredBallType: BallType = BallType.TENNIS_HARD,
    val ownershipStatus: ProfileOwnershipStatus = ProfileOwnershipStatus.UNCLAIMED,
    val associatedUserUid: String? = null,
    val verifiedMobile: String? = null,
    val verifiedEmail: String? = null,
    val dateOfBirth: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Serializable
enum class StatsFormatFilter(val label: String) {
    ALL("All formats"),
    SHORT_TO_LONG("Short-to-Long"),
    FULL_FAIR_ACTION("Full Fair Action"),
    BOX_CRICKET("Box Cricket"),
    CUSTOM("Custom format"),
    TENNIS("Tennis ball"),
    LEATHER("Leather ball"),
    TOURNAMENT("Tournament matches"),
}

data class PlayerMatchHistoryItem(
    val matchId: String,
    val title: String,
    val dateMillis: Long,
    val dateLabel: String,
    val matchType: MatchType,
    val ballType: BallType,
    val playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val teamRepresented: String,
    val opponentTeam: String,
    val battingRuns: Int? = null,
    val battingBalls: Int? = null,
    val wasOut: Boolean = false,
    val bowlingWickets: Int? = null,
    val bowlingRuns: Int? = null,
    val bowlingOvers: String? = null,
    val catches: Int = 0,
    val runOuts: Int = 0,
    val stumpings: Int = 0,
    val isPlayerOfMatch: Boolean = false,
    val resultText: String,
    val isCompleted: Boolean,
)

data class PlayerTeamSummary(
    val teamName: String,
    val teamId: String? = null,
    val matches: Int,
    val runs: Int,
    val wickets: Int,
    val isActiveMembership: Boolean = false,
    val teamRole: String? = null,
)

data class BowlerEligibility(
    val bowlerName: String,
    val legalBallsBowled: Int,
    val oversFormatted: String,
    val completedOvers: Int,
    val maxOversPerBowler: Int,
    val bowledPreviousOver: Boolean,
    val reachedMaxOvers: Boolean,
    val matchPlayerId: String? = null,
) {
    val isEligible: Boolean get() = !reachedMaxOvers && !bowledPreviousOver
    val statusLabel: String?
        get() = when {
            reachedMaxOvers -> "Max $maxOversPerBowler ov reached"
            bowledPreviousOver -> "Bowled last over"
            legalBallsBowled > 0 -> "$oversFormatted ov"
            else -> null
        }
}

data class PlayerCareerStats(
    val playerProfile: PlayerProfile,
    val matchesPlayed: Int = 0,
    val completedMatchesPlayed: Int = 0,
    val ongoingMatchesPlayed: Int = 0,
    val inningsBatated: Int = 0,
    val totalRuns: Int = 0,
    val ballsFaced: Int = 0,
    val highestScore: Int = 0,
    val notOuts: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val ducks: Int = 0,
    val fifties: Int = 0,
    val hundreds: Int = 0,
    val bowlingInnings: Int = 0,
    val legalBallsBowled: Int = 0,
    val oversBowled: Double = 0.0,
    val oversBowledFormatted: String = "0.0",
    val wicketsTaken: Int = 0,
    val runsConceded: Int = 0,
    val maidens: Int = 0,
    val bestBowlingWickets: Int = 0,
    val bestBowlingRuns: Int = 0,
    val threeWicketHauls: Int = 0,
    val fiveWicketHauls: Int = 0,
    val catches: Int = 0,
    val runOuts: Int = 0,
    val stumpings: Int = 0,
    val playerOfMatchCount: Int = 0,
    val tournamentsPlayed: Int = 0,
    val recentBattingForm: List<Int> = emptyList(),
    val recentBowlingForm: List<Int> = emptyList(),
    val teamsRepresented: List<PlayerTeamSummary> = emptyList(),
    val matchHistory: List<PlayerMatchHistoryItem> = emptyList(),
) {
    val battingAverage: Double
        get() {
            val dismissals = (inningsBatated - notOuts).coerceAtLeast(0)
            return if (dismissals == 0) totalRuns.toDouble() else totalRuns.toDouble() / dismissals
        }

    val strikeRate: Double
        get() = if (ballsFaced == 0) 0.0 else (totalRuns * 100.0) / ballsFaced

    val bowlingAverage: Double
        get() = if (wicketsTaken == 0) 0.0 else runsConceded.toDouble() / wicketsTaken

    val economyRate: Double
        get() = if (legalBallsBowled == 0) 0.0 else (runsConceded * 6.0) / legalBallsBowled

    val bowlingStrikeRate: Double
        get() = if (wicketsTaken == 0) 0.0 else legalBallsBowled.toDouble() / wicketsTaken

    val bestBowlingFormatted: String
        get() = if (bestBowlingWickets > 0 || bestBowlingRuns > 0) "$bestBowlingWickets/$bestBowlingRuns" else "—"
}

fun getShortTeamName(teamName: String): String {
    return getSmartShortTeamName(teamName, "Team B")
}

fun getSmartShortTeamName(teamName: String, opponentTeamName: String): String {
    val cleanA = teamName.trim().uppercase()
    val cleanB = opponentTeamName.trim().uppercase()
    if (cleanA == cleanB) {
        return "${cleanA.take(3)}1"
    }

    val wordsA = cleanA.split("\\s+".toRegex()).filter { it.isNotBlank() }
    val wordsB = cleanB.split("\\s+".toRegex()).filter { it.isNotBlank() }

    val initialsA = if (wordsA.size >= 2) {
        wordsA.take(3).map { it.first() }.joinToString("")
    } else {
        cleanA.take(3)
    }

    val initialsB = if (wordsB.size >= 2) {
        wordsB.take(3).map { it.first() }.joinToString("")
    } else {
        cleanB.take(3)
    }

    if (initialsA != initialsB) {
        return initialsA
    }

    // Find first differing character between cleanA and cleanB to use as unique differentiator
    var diffIdx = 0
    while (diffIdx < cleanA.length && diffIdx < cleanB.length && cleanA[diffIdx] == cleanB[diffIdx]) {
        diffIdx++
    }

    val uniqueChar = if (diffIdx < cleanA.length) cleanA[diffIdx] else '1'
    val refined = "$initialsA$uniqueChar".take(4)
    if (refined != initialsB) {
        return refined
    }

    return "${initialsA}A"
}

fun generateDefaultMatchSquad(teamName: String, count: Int = 11): List<String> {
    val shortName = getSmartShortTeamName(teamName, "Team B")
    return (1..count.coerceAtLeast(1)).map { "$shortName Player $it" }
}

fun generateMatchSquadForTeam(teamName: String, opponentTeamName: String, isTeamA: Boolean, count: Int = 11): List<String> {
    val cleanA = teamName.trim().uppercase()
    val cleanB = opponentTeamName.trim().uppercase()
    val shortName = getSmartShortTeamName(teamName, opponentTeamName)
    val finalShort = if (cleanA == cleanB) {
        if (isTeamA) "${cleanA.take(3).ifBlank { "T" }}1" else "${cleanA.take(3).ifBlank { "T" }}2"
    } else {
        val opponentShort = getSmartShortTeamName(opponentTeamName, teamName)
        if (shortName == opponentShort) {
            if (isTeamA) "${shortName}1" else "${shortName}2"
        } else {
            shortName
        }
    }
    return (1..count.coerceAtLeast(1)).map { "$finalShort Player $it" }
}

fun generatePublicPlayerId(): String {
    val allowedChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    val randomPart = (1..6).map { allowedChars.random() }.joinToString("")
    return "CH-$randomPart"
}

data class BatterStat(
    val name: String,
    val runs: Int = 0,
    val ballsFaced: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val outStatus: String = "not out",
    val isOut: Boolean = false,
    val isRetiredHurt: Boolean = false,
    val matchPlayerId: String? = null,
    val permanentPlayerId: String? = null,
) {
    val strikeRate: Double
        get() = if (ballsFaced == 0) 0.0 else (runs * 100.0) / ballsFaced
}

data class BowlerStat(
    val name: String,
    val legalBalls: Int = 0,
    val maidens: Int = 0,
    val runsConceded: Int = 0,
    val wickets: Int = 0,
    val wides: Int = 0,
    val noBalls: Int = 0,
    val ballsPerOver: Int = 6,
    val matchPlayerId: String? = null,
    val permanentPlayerId: String? = null,
) {
    val oversFormatted: String
        get() {
            val bpo = ballsPerOver.coerceAtLeast(1)
            return "${legalBalls / bpo}.${legalBalls % bpo}"
        }

    val economy: Double
        get() {
            val bpo = ballsPerOver.coerceAtLeast(1)
            return if (legalBalls == 0) 0.0 else (runsConceded * bpo.toDouble()) / legalBalls
        }
}

data class ExtrasBreakdown(
    val wides: Int = 0,
    val noBalls: Int = 0,
    val byes: Int = 0,
    val legByes: Int = 0,
    val penalties: Int = 0,
) {
    val total: Int get() = wides + noBalls + byes + legByes + penalties
}

data class FallOfWicket(
    val wicketNumber: Int,
    val scoreAtFall: Int,
    val oversAtFall: String,
    val batterName: String,
    val dismissalText: String,
    val matchPlayerId: String? = null,
)

data class PartnershipStat(
    val batterOne: String,
    val batterTwo: String,
    val runs: Int,
    val balls: Int,
    val batterOneMatchPlayerId: String? = null,
    val batterTwoMatchPlayerId: String? = null,
)

data class BallDisplayItem(
    val deliveryId: String,
    val overNumber: Int,
    val ballInOverLabel: String,
    val shortBadge: String,
    val commentary: String,
    val isWicket: Boolean,
    val isFour: Boolean,
    val isSix: Boolean,
    val isExtra: Boolean,
    val isLegal: Boolean,
    val totalBallRuns: Int,
    val batterName: String = "",
    val nonStrikerName: String = "",
    val bowlerName: String = "",
    val runsOffBat: Int = 0,
    val extraType: ExtraType = ExtraType.NONE,
    val dismissedBatterName: String? = null,
    val dismissalText: String? = null,
    val batterRunsAfterBall: Int = 0,
    val batterBallsAfterBall: Int = 0,
    val bowlerWicketsAfterBall: Int = 0,
    val scoreAfterBall: Int = 0,
    val wicketsAfterBall: Int = 0,
)

data class InningsScoreState(
    val inningsNumber: Int,
    val battingTeamName: String,
    val bowlingTeamName: String,
    val totalRuns: Int,
    val wickets: Int,
    val legalBalls: Int,
    val oversFormatted: String,
    val currentRunRate: Double,
    val extras: ExtrasBreakdown,
    val batters: List<BatterStat>,
    val bowlers: List<BowlerStat>,
    val fallOfWickets: List<FallOfWicket>,
    val currentPartnership: PartnershipStat?,
    val strikerName: String,
    val nonStrikerName: String,
    val currentBowlerName: String,
    val isFreeHitNext: Boolean,
    val needsNextBatter: Boolean,
    val needsNextBowler: Boolean,
    val isCompleted: Boolean,
    val isDeclared: Boolean = false,
    val currentOverBalls: List<BallDisplayItem>,
    val recentBalls: List<BallDisplayItem>,
    val allBallHistory: List<BallDisplayItem>,
    val lastOverBowlerName: String = "",
    val ballsPerOver: Int = 6,
    val strikerMatchPlayerId: String? = null,
    val nonStrikerMatchPlayerId: String? = null,
    val currentBowlerMatchPlayerId: String? = null,
    val lastOverBowlerMatchPlayerId: String? = null,
)

data class PlayerOfMatchCandidate(
    val playerName: String,
    val teamName: String,
    val summary: String,
    val points: Double,
    val matchPlayerId: String? = null,
    val permanentPlayerId: String? = null,
)

data class MatchResultSummary(
    val winnerTeamName: String?,
    val resultText: String,
    val recommendedPlayerOfMatch: PlayerOfMatchCandidate?,
    val topCandidates: List<PlayerOfMatchCandidate>,
)

data class MatchScoreState(
    val setup: MatchSetup,
    val status: MatchStatus,
    val currentInningsNumber: Int,
    val innings1: InningsScoreState,
    val innings2: InningsScoreState?,
    val targetRuns: Int,
    val runsNeeded: Int,
    val ballsRemaining: Int,
    val requiredRunRate: Double,
    val resultSummary: MatchResultSummary?,
    val activePlayerOfMatch: String?,
    val activePlayerOfMatchId: String? = null,
    val activePlayerOfMatchPermanentId: String? = null,
) {
    val activeInnings: InningsScoreState
        get() = if (currentInningsNumber == 2 && innings2 != null) innings2 else innings1
}

@Serializable
data class UserSearchResult(
    val userUid: String,
    val fullName: String,
    val profileImageUrl: String? = null,
    val city: String = "",
)


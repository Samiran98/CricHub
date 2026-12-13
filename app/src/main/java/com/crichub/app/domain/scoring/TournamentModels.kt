package com.crichub.app.domain.scoring

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class TournamentCategory(val label: String) {
    VILLAGE("Local Cricket"),
    CLUB("Club Tournament"),
    TURF("Turf / Box"),
    CORPORATE("Corporate Cup"),
    SCHOOL_COLLEGE("College / School"),
    CUSTOM("Custom"),
}

@Serializable
enum class SquadPolicy(val label: String, val description: String) {
    OPEN_SQUAD(
        label = "Open squad",
        description = "Teams can pick any players on match day.",
    ),
    REGISTERED_SQUAD(
        label = "Fixed squad",
        description = "Teams must submit their player list before playing.",
    ),
    LOCKED_SQUAD(
        label = "Locked squad",
        description = "Player list locks once tournament starts. No new players allowed.",
    ),
}

@Serializable
enum class RegistrationStatus(val label: String) {
    REQUESTED("Pending approval"),
    PENDING_CONFIRMATION("Pending"),
    CONFIRMED("Confirmed"),
    WAITLISTED("Waitlisted"),
    REJECTED("Rejected"),
    WITHDRAWN("Withdrawn"),
}

@Serializable
enum class TeamPaymentStatus(val label: String) {
    UNPAID("Unpaid"),
    ADVANCE_PAID("Advance paid"),
    PARTIAL("Partial"),
    PAID("Paid"),
    WAIVED("Waived"),
    REFUNDED("Refunded"),
}

@Serializable
enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank transfer"),
    OTHER("Other"),
}

@Serializable
enum class TransactionKind(val label: String) {
    ENTRY_PAYMENT("Entry payment"),
    ADVANCE_PAYMENT("Advance payment"),
    WAIVER("Fee waiver"),
    REFUND("Refund"),
    EXPENSE("Expense"),
    SPONSORSHIP("Sponsorship"),
    OTHER_INCOME("Other income"),
    PRIZE_PAYOUT("Prize payout"),
}

@Serializable
enum class PosterAspect(val label: String, val widthPx: Int, val heightPx: Int) {
    PORTRAIT("Portrait 4:5", 1080, 1350),
    LANDSCAPE("Landscape 16:9", 1600, 900),
    SQUARE("Square 1:1", 1080, 1080),
}

@Serializable
enum class PosterTemplateStyle(val label: String) {
    HERITAGE("Heritage"),
    FLOODLIGHTS("Floodlights"),
    CLUB_CLASSIC("Club classic"),
}

@Serializable
data class TournamentLocationConfig(
    val venueName: String = "",
    val areaVillage: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val extraGrounds: List<String> = emptyList(),
) {
    val allGrounds: List<String>
        get() = (listOf(venueName) + extraGrounds)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val shortPlaceLabel: String
        get() = listOf(areaVillage, city, district, state)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
            .joinToString(", ")
}

@Serializable
data class TournamentPrizeConfig(
    val winnerCashInr: Int = 0,
    val winnerTrophy: Boolean = true,
    val winnerExtraLabel: String = "",
    val runnerUpCashInr: Int = 0,
    val runnerUpTrophy: Boolean = true,
    val runnerUpExtraLabel: String = "",
    val enableMvpAward: Boolean = true,
    val enableBestBatterAward: Boolean = true,
    val enableBestBowlerAward: Boolean = true,
    val customAwardLabels: List<String> = emptyList(),
    val prizesDistributed: Boolean = false,
) {
    val totalCashPoolInr: Int
        get() = (winnerCashInr + runnerUpCashInr).coerceAtLeast(0)

    val winnerDisplayText: String
        get() = buildList {
            if (winnerCashInr > 0) add("₹${formatInr(winnerCashInr)}")
            if (winnerTrophy) add("Trophy")
            if (winnerExtraLabel.isNotBlank()) add(winnerExtraLabel.trim())
        }.joinToString(" + ").ifBlank { "Trophy" }

    val runnerUpDisplayText: String
        get() = buildList {
            if (runnerUpCashInr > 0) add("₹${formatInr(runnerUpCashInr)}")
            if (runnerUpTrophy) add("Trophy")
            if (runnerUpExtraLabel.isNotBlank()) add(runnerUpExtraLabel.trim())
        }.joinToString(" + ").ifBlank { "Trophy" }

    val activeAwardLabels: List<String>
        get() = buildList {
            if (enableMvpAward) add("Player of the Tournament")
            if (enableBestBatterAward) add("Best Batter")
            if (enableBestBowlerAward) add("Best Bowler")
            customAwardLabels.map { it.trim() }.filter { it.isNotBlank() }.forEach { add(it) }
        }
}

@Serializable
enum class TournamentRole(val label: String, val description: String) {
    OWNER("Owner", "Full control including staff permissions and deleting the tournament."),
    CO_ORGANIZER("Co-organizer", "Manage teams, fixtures, matches, finances, and tournament details."),
    SCORER("Scorer", "Start eligible matches, record toss, and score live matches."),
    NONE("No access", "No organizer or scoring access."),
}

@Serializable
data class OrganizerMemberRecord(
    val userUid: String,
    val displayName: String,
    val city: String = "",
    val photoUrl: String? = null,
    val role: TournamentRole = TournamentRole.SCORER,
    val assignedAtMillis: Long = System.currentTimeMillis(),
    val assignedByUid: String = "",
)

@Serializable
data class OrganizerAuditEntry(
    val id: String = UUID.randomUUID().toString(),
    val tournamentId: String,
    val action: String,
    val targetUid: String,
    val targetName: String,
    val role: String,
    val actorUid: String,
    val actorName: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Serializable
enum class FixtureSetupMode(val label: String, val subtitle: String) {
    AUTO_GENERATE("Auto-generate fixtures", "Automatically build balanced matchups from confirmed teams."),
    MANUAL("Create fixtures manually", "Add each matchup manually with full control over teams, dates, and progression."),
    AUTO_AND_CUSTOMIZE("Auto-generate & customize", "Start with generated matchups, then edit, reorder, reschedule, or add fixtures."),
}

@Serializable
enum class TournamentScheduleMode(val label: String, val defaultDaysCount: Int) {
    SINGLE_DAY("Single-day tournament", 1),
    TWO_DAY("Two-day tournament", 2),
    THREE_DAY("Three-day tournament", 3),
    CUSTOM_MULTI_DAY("Custom multi-day", 2),
    WEEKLY("Weekly tournament", 4),
}

@Serializable
data class TournamentDayConfig(
    val dayNumber: Int,
    val dateLabel: String,
    val groundNotes: String = "",
)

@Serializable
data class TournamentScheduleConfig(
    val mode: TournamentScheduleMode = TournamentScheduleMode.SINGLE_DAY,
    val days: List<TournamentDayConfig> = emptyList(),
    val autoDistributeTeams: Boolean = false,
)

@Serializable
enum class FixtureSlotType(val label: String) {
    EXISTING_TEAM("Existing team"),
    WINNER_OF_FIXTURE("Winner of match"),
    LOSER_OF_FIXTURE("Loser of match"),
    GROUP_QUALIFIER("Group qualifier"),
    LEAGUE_TOPPER("Table topper"),
    TBD("To be determined"),
}

@Serializable
enum class FixtureStatus(val label: String) {
    SCHEDULED("Scheduled"),
    LIVE("Live"),
    COMPLETED("Completed"),
    POSTPONED("Postponed"),
    ABANDONED("Abandoned"),
    WALKOVER("Walkover"),
    WITHDRAWN("Withdrawn"),
    BYE("Bye"),
}

@Serializable
data class FixtureRuleOverrides(
    val oversQuota: Int? = null,
    val ballsPerOver: Int? = null,
    val wideRuns: Int? = null,
    val noBallRuns: Int? = null,
    val rebowlWide: Boolean? = null,
    val rebowlNoBall: Boolean? = null,
    val freeHitOnNoBall: Boolean? = null,
    val lastManBatting: Boolean? = null,
    val powerplayOvers: Int? = null,
    val maxOversPerBowler: Int? = null,
    val declareAllowed: Boolean? = null,
    val playingFormat: PlayingFormat? = null,
) {
    fun applyTo(base: MatchRules): MatchRules = base.copy(
        wideRuns = wideRuns ?: base.wideRuns,
        noBallRuns = noBallRuns ?: base.noBallRuns,
        rebowlWide = rebowlWide ?: base.rebowlWide,
        rebowlNoBall = rebowlNoBall ?: base.rebowlNoBall,
        freeHitOnNoBall = freeHitOnNoBall ?: base.freeHitOnNoBall,
        lastManBatting = lastManBatting ?: base.lastManBatting,
        powerplayOvers = powerplayOvers ?: base.powerplayOvers,
        declareAllowed = declareAllowed ?: base.declareAllowed,
        ballsPerOver = ballsPerOver ?: base.ballsPerOver,
        maxOversPerBowler = maxOversPerBowler ?: base.maxOversPerBowler,
    )
}

data class FixtureSlotSpec(
    val slotType: FixtureSlotType,
    val teamName: String = "",
    val teamRegId: String? = null,
    val sourceFixtureId: String? = null,
    val groupName: String? = null,
    val position: Int = 1,
)

data class ProgressionConflict(
    val downstreamFixtureId: String,
    val downstreamMatchNumber: Int,
    val downstreamRoundName: String,
    val downstreamStatus: FixtureStatus,
    val affectedSlot: String, // "A" or "B"
    val currentAssignedTeam: String,
    val incomingResolvedTeam: String,
)

enum class ProgressionResolutionAction {
    KEEP_EXISTING_DOWNSTREAM,
    UPDATE_DOWNSTREAM_TEAMS,
    RESET_DOWNSTREAM_TO_SCHEDULED,
}

@Serializable
data class TournamentOrganizerConfig(
    val contactName: String = "",
    val primaryMobile: String = "",
    val secondaryMobile: String = "",
    val whatsappNumber: String = "",
    val organizationName: String = "",
    val email: String = "",
    val publicShowPhone: Boolean = true,
    val publicShowWhatsapp: Boolean = true,
    val publicShowName: Boolean = true,
    val coOrganizerUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
)

@Serializable
data class TournamentPosterConfig(
    val aspect: PosterAspect = PosterAspect.PORTRAIT,
    val template: PosterTemplateStyle = PosterTemplateStyle.HERITAGE,
    val monogram: String = "CH",
    val brandColorHex: String = "#103325",
    val showFee: Boolean = true,
    val showRules: Boolean = true,
    val showGroundArt: Boolean = true,
)

@Serializable
data class TournamentAwardsConfig(
    val championTeam: String? = null,
    val runnerUpTeam: String? = null,
    val mvpPlayerName: String? = null,
    val bestBatterName: String? = null,
    val bestBowlerName: String? = null,
    val customWinners: Map<String, String> = emptyMap(),
    val awardsFinalized: Boolean = false,
    val mvpPlayerId: String? = null,
    val bestBatterPlayerId: String? = null,
    val bestBowlerPlayerId: String? = null,
    val customWinnerPlayerIds: Map<String, String> = emptyMap(),
)

@Serializable
data class TournamentRegistration(
    val id: String = UUID.randomUUID().toString(),
    val teamId: String? = null,
    val teamName: String,
    val shortName: String = "",
    val city: String = "",
    val isExistingTeam: Boolean = false,
    val captainName: String = "",
    val captainMobile: String = "",
    val captainUid: String? = null,
    val captainPlayerId: String? = null,
    val captainPermanentPlayerId: String? = null,
    val status: RegistrationStatus = RegistrationStatus.CONFIRMED,
    val agreedFeeInr: Int = 0,
    val squadNames: List<String> = emptyList(),
    val squadPlayers: List<TeamPlayerOption> = emptyList(),
    val notes: String = "",
    val registeredAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun resolvedSquadPlayers(): List<TeamPlayerOption> {
        if (squadPlayers.isNotEmpty()) return squadPlayers
        return squadNames.mapIndexedNotNull { idx, raw ->
            val clean = raw.trim()
            if (clean.isBlank()) {
                null
            } else {
                TeamPlayerOption(
                    id = "treg_${id}_p_${idx + 1}",
                    name = clean,
                    role = "ALL_ROUNDER",
                    permanentPlayerId = null,
                )
            }
        }
    }
}

@Serializable
data class TournamentTransaction(
    val id: String = UUID.randomUUID().toString(),
    val kind: TransactionKind,
    val amountInr: Int,
    val teamRegId: String? = null,
    val teamName: String? = null,
    val category: String = "",
    val method: PaymentMethod = PaymentMethod.CASH,
    val referenceNote: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val recordedByUid: String? = null,
    val isPlanned: Boolean = false,
    val reversesTxId: String? = null,
)

@Serializable
data class FormatChangeAuditEntry(
    val id: String = UUID.randomUUID().toString(),
    val previousFormat: String,
    val newFormat: String,
    val reason: String = "",
    val changedByUid: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class TournamentExtendedConfig(
    val category: TournamentCategory = TournamentCategory.VILLAGE,
    val description: String = "",
    val endDateLabel: String = "",
    val logoUrl: String? = null,
    val maxTeams: Int = 8,
    val playersPerTeam: Int = 11,
    val advanceRequired: Boolean = false,
    val requiredAdvanceInr: Int = 0,
    val registrationDeadlineLabel: String = "",
    val waitlistEnabled: Boolean = true,
    val squadPolicy: SquadPolicy = SquadPolicy.OPEN_SQUAD,
    val matchRules: MatchRules = MatchRules(),
    val customRules: List<String> = emptyList(),
    val location: TournamentLocationConfig = TournamentLocationConfig(),
    val prizes: TournamentPrizeConfig = TournamentPrizeConfig(),
    val organizer: TournamentOrganizerConfig = TournamentOrganizerConfig(),
    val posterConfig: TournamentPosterConfig = TournamentPosterConfig(),
    val awards: TournamentAwardsConfig = TournamentAwardsConfig(),
    val playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val playingConditions: PlayingConditions = PlayingConditions(),
    val formatAuditLog: List<FormatChangeAuditEntry> = emptyList(),
    val fixturesPublished: Boolean = false,
    val registrationOpen: Boolean = true,
    val archived: Boolean = false,
    val cancelled: Boolean = false,
    val draftStep: Int = 1,
    val registrations: List<TournamentRegistration> = emptyList(),
    val transactions: List<TournamentTransaction> = emptyList(),
    val announcements: List<TournamentAnnouncement> = emptyList(),
    val fixtureSetupMode: FixtureSetupMode = FixtureSetupMode.AUTO_GENERATE,
    val scheduleConfig: TournamentScheduleConfig = TournamentScheduleConfig(),
    val organizerMembers: List<OrganizerMemberRecord> = emptyList(),
    val organizerAuditLog: List<OrganizerAuditEntry> = emptyList(),
)

@Serializable
data class TournamentAnnouncement(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val pinned: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val createdByUid: String? = null,
)

@Serializable
data class PublicTournamentSnapshot(
    val category: TournamentCategory = TournamentCategory.VILLAGE,
    val description: String = "",
    val endDateLabel: String = "",
    val logoUrl: String? = null,
    val bannerUrl: String? = null,
    val maxTeams: Int = 8,
    val playersPerTeam: Int = 11,
    val advanceRequired: Boolean = false,
    val requiredAdvanceInr: Int = 0,
    val registrationDeadlineLabel: String = "",
    val waitlistEnabled: Boolean = true,
    val squadPolicy: SquadPolicy = SquadPolicy.OPEN_SQUAD,
    val matchRules: MatchRules = MatchRules(),
    val customRules: List<String> = emptyList(),
    val location: TournamentLocationConfig = TournamentLocationConfig(),
    val prizes: TournamentPrizeConfig = TournamentPrizeConfig(),
    val publicOrganizerName: String = "",
    val publicOrganizerOrg: String = "",
    val publicOrganizerPhone: String? = null,
    val publicOrganizerWhatsapp: String? = null,
    val posterConfig: TournamentPosterConfig = TournamentPosterConfig(),
    val awards: TournamentAwardsConfig = TournamentAwardsConfig(),
    val playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val playingConditions: PlayingConditions = PlayingConditions(),
    val fixturesPublished: Boolean = false,
    val registrationOpen: Boolean = true,
    val fixtures: List<TournamentFixture> = emptyList(),
    val announcements: List<TournamentAnnouncement> = emptyList(),
    val coOrganizerUids: List<String> = emptyList(),
    val scorerUids: List<String> = emptyList(),
    val creatorName: String = "",
    val fixtureSetupMode: FixtureSetupMode = FixtureSetupMode.AUTO_GENERATE,
    val scheduleConfig: TournamentScheduleConfig = TournamentScheduleConfig(),
    val organizerMembers: List<OrganizerMemberRecord> = emptyList(),
)

@Serializable
data class PrivateTournamentLedgerSnapshot(
    val registrations: List<TournamentRegistration> = emptyList(),
    val transactions: List<TournamentTransaction> = emptyList(),
    val organizer: TournamentOrganizerConfig = TournamentOrganizerConfig(),
)

@Serializable
data class TournamentDraft(
    val currentStep: Int = 1,
    val name: String = "",
    val category: TournamentCategory = TournamentCategory.VILLAGE,
    val playingFormat: PlayingFormat = PlayingFormat.NOT_SPECIFIED,
    val pitchLengthYards: Int? = null,
    val bowlingDeliveryStyle: String = "",
    val runUpRestrictions: String = "",
    val customFormatName: String = "",
    val customFormatDescription: String = "",
    val ballType: BallType = BallType.TENNIS_HARD,
    val description: String = "",
    val startDateLabel: String = "",
    val endDateLabel: String = "",
    val venueName: String = "",
    val areaVillage: String = "",
    val city: String = "",
    val district: String = "",
    val state: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val extraGrounds: List<String> = emptyList(),
    val format: TournamentFormat = TournamentFormat.KNOCKOUT,
    val oversPerMatch: Int = 6,
    val playersPerTeam: Int = 11,
    val maxTeams: Int = 8,
    val entryFeeInr: Int = 0,
    val advanceRequired: Boolean = false,
    val requiredAdvanceInr: Int = 0,
    val registrationDeadlineLabel: String = "",
    val waitlistEnabled: Boolean = true,
    val squadPolicy: SquadPolicy = SquadPolicy.OPEN_SQUAD,
    val winnerCashInr: Int = 0,
    val winnerTrophy: Boolean = true,
    val winnerExtraLabel: String = "",
    val runnerUpCashInr: Int = 0,
    val runnerUpTrophy: Boolean = true,
    val runnerUpExtraLabel: String = "",
    val enableMvpAward: Boolean = true,
    val enableBestBatterAward: Boolean = true,
    val enableBestBowlerAward: Boolean = true,
    val customAwardLabels: List<String> = emptyList(),
    val matchRules: MatchRules = MatchRules(),
    val customRules: List<String> = emptyList(),
    val contactName: String = "",
    val primaryMobile: String = "",
    val secondaryMobile: String = "",
    val whatsappNumber: String = "",
    val organizationName: String = "",
    val email: String = "",
    val publicShowPhone: Boolean = true,
    val publicShowWhatsapp: Boolean = true,
    val publicShowName: Boolean = true,
    val bannerUrl: String? = null,
    val posterConfig: TournamentPosterConfig = TournamentPosterConfig(),
    val selectedInitialTeamIds: List<String> = emptyList(),
    val savedAtMillis: Long = System.currentTimeMillis(),
) {
    fun hasUserContent(): Boolean =
        currentStep > 1 ||
            name.isNotBlank() ||
            playingFormat != PlayingFormat.NOT_SPECIFIED ||
            description.isNotBlank() ||
            startDateLabel.isNotBlank() ||
            endDateLabel.isNotBlank() ||
            venueName.isNotBlank() ||
            areaVillage.isNotBlank() ||
            district.isNotBlank() ||
            extraGrounds.isNotEmpty() ||
            customRules.isNotEmpty() ||
            primaryMobile.isNotBlank() ||
            bannerUrl != null ||
            selectedInitialTeamIds.isNotEmpty()
}

data class TeamFinanceBreakdown(
    val registration: TournamentRegistration,
    val agreedFeeInr: Int,
    val grossReceivedInr: Int,
    val advanceReceivedInr: Int,
    val waivedInr: Int,
    val refundedInr: Int,
    val netReceivedInr: Int,
    val outstandingInr: Int,
    val paymentStatus: TeamPaymentStatus,
)

data class TournamentFinancialSummary(
    val expectedEntryFeesInr: Int,
    val totalCollectedInr: Int,
    val advancePortionInr: Int,
    val totalWaivedInr: Int,
    val totalRefundedInr: Int,
    val outstandingEntryFeesInr: Int,
    val sponsorshipAndIncomeInr: Int,
    val totalExpensesInr: Int,
    val plannedExpensesInr: Int,
    val prizePayoutsInr: Int,
    val availableCashBalanceInr: Int,
    val projectedSurplusDeficitInr: Int,
    val teamBreakdowns: List<TeamFinanceBreakdown>,
    val actualIncomeReceivedInr: Int = totalCollectedInr + sponsorshipAndIncomeInr,
    val plannedSponsorshipAndIncomeInr: Int = 0,
    val configuredPrizePoolInr: Int = 0,
    val outstandingPrizeObligationsInr: Int = 0,
    val nonPrizePlannedExpensesInr: Int = 0,
    val fullCapacityEntryFeesInr: Int = expectedEntryFeesInr,
    val fullCapacityProjectedSurplusDeficitInr: Int = projectedSurplusDeficitInr,
)

data class TournamentBatterStat(
    val playerName: String,
    val teamName: String,
    val matches: Int,
    val innings: Int,
    val runs: Int,
    val balls: Int,
    val highestScore: Int,
    val fours: Int,
    val sixes: Int,
    val fifties: Int,
    val hundreds: Int,
    val playerId: String? = null,
) {
    val strikeRate: Double
        get() = if (balls == 0) 0.0 else (runs * 100.0) / balls
    val average: Double
        get() = if (innings == 0) 0.0 else runs.toDouble() / innings
}

data class TournamentBowlerStat(
    val playerName: String,
    val teamName: String,
    val matches: Int,
    val legalBalls: Int,
    val wickets: Int,
    val runsConceded: Int,
    val bestWickets: Int,
    val bestRuns: Int,
    val ballsPerOver: Int = 6,
    val playerId: String? = null,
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

    val bestBowlingFormatted: String
        get() = "$bestWickets/$bestRuns"
}

data class TournamentFieldingStat(
    val playerName: String,
    val teamName: String,
    val catches: Int,
    val runOuts: Int,
    val stumpings: Int,
    val playerId: String? = null,
) {
    val totalDismissals: Int get() = catches + runOuts + stumpings
}

data class TournamentMvpEntry(
    val playerName: String,
    val teamName: String,
    val runs: Int,
    val wickets: Int,
    val catches: Int,
    val mvpPoints: Double,
    val playerId: String? = null,
)

data class TournamentStatisticsBundle(
    val mostRuns: List<TournamentBatterStat>,
    val highestScores: List<TournamentBatterStat>,
    val bestStrikeRates: List<TournamentBatterStat>,
    val mostFours: List<TournamentBatterStat>,
    val mostSixes: List<TournamentBatterStat>,
    val mostWickets: List<TournamentBowlerStat>,
    val bestBowlingFigures: List<TournamentBowlerStat>,
    val bestEconomies: List<TournamentBowlerStat>,
    val mostCatches: List<TournamentFieldingStat>,
    val mvpStandings: List<TournamentMvpEntry>,
    val recommendedMvp: TournamentMvpEntry?,
    val recommendedBestBatter: TournamentBatterStat?,
    val recommendedBestBowler: TournamentBowlerStat?,
)

data class ScheduleConflict(
    val fixtureAId: String,
    val fixtureBId: String,
    val reason: String,
)

data class StatusTransitionValidation(
    val allowed: Boolean,
    val requiresConfirmation: Boolean = false,
    val message: String? = null,
)

fun formatInr(amount: Int): String {
    val negative = amount < 0
    val digits = kotlin.math.abs(amount).toString()
    if (digits.length <= 3) return if (negative) "-$digits" else digits
    val last3 = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
    val formatted = "$grouped,$last3"
    return if (negative) "-$formatted" else formatted
}

package com.crichub.app.feature.home

import android.content.Context
import com.crichub.app.R
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.common.STALE_LIVE_MATCH_DEFAULT_HOURS
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.common.isStaleLiveMatch
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.feature.shared.CricHubParticipationResolver
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import java.util.Locale

data class HomeLiveTeamScore(
    val name: String,
    val shortName: String = "",
    val logoUrl: String? = null,
    val runs: Int? = null,
    val wickets: Int? = null,
    val overs: String? = null,
    val isBatting: Boolean = false,
)

data class HomeLiveMatchCardModel(
    val matchId: String,
    val matchTitle: String,
    val bannerUrl: String? = null,
    val ballType: BallType = BallType.TENNIS_HARD,
    val tournamentName: String?,
    val venue: String,
    val status: MatchStatus,
    val playingConditions: PlayingConditions,
    val totalOvers: Int,
    val currentInningsNumber: Int,
    val topTeam: HomeLiveTeamScore,
    val bottomTeam: HomeLiveTeamScore,
    val battingTeamName: String,
    val currentRunRateFormatted: String?,
    val targetRuns: Int,
    val runsNeeded: Int?,
    val ballsRemaining: Int?,
    val canScore: Boolean,
    val priorityTier: Int,
    val distanceKm: Double?,
    val updatedAtMillis: Long,
    val requiredRunRateFormatted: String? = null,
    val resultSummary: String? = null,
    val isInactive: Boolean = false,
)

data class HomeBoundaryTournamentCardModel(
    val id: String,
    val name: String,
    val bannerUrl: String?,
    val posterConfig: TournamentPosterConfig?,
    val status: TournamentStatus,
    val playingConditions: PlayingConditions,
    val category: TournamentCategory,
    val format: TournamentFormat,
    val ballType: BallType,
    val oversPerMatch: Int,
    val venue: String,
    val locality: String,
    val distanceKm: Double?,
    val startDateLabel: String,
    val endDateLabel: String,
    val entryFeeInr: Int,
    val winnerPrizeText: String,
    val runnerUpPrizeText: String,
    val confirmedTeamsCount: Int,
    val maxTeams: Int,
    val updatedAtMillis: Long,
    val creatorName: String = "",
    val organizationName: String = "",
    val isBookmarked: Boolean = false,
) {
    val remainingSlots: Int
        get() = (maxTeams - confirmedTeamsCount).coerceAtLeast(0)
}

internal data class ParsedRemoteSummary(
    val runs: Int,
    val wickets: Int,
    val oversFormatted: String,
    val legalBalls: Int,
    val currentRunRate: Double,
)

internal object HomeDashboardMapper {

    private val remoteSummaryRegex = Regex("""^\s*(\d+)\s*/\s*(\d+)\s*\(([^)\s]+)\s*(?:ov|overs)?\)\s*$""", RegexOption.IGNORE_CASE)

    fun parseRemoteInningsSummary(summary: String, ballsPerOver: Int = 6): ParsedRemoteSummary? {
        val match = remoteSummaryRegex.find(summary.trim()) ?: return null
        val runs = match.groupValues[1].toIntOrNull() ?: return null
        val wickets = match.groupValues[2].toIntOrNull() ?: return null
        val oversStr = match.groupValues[3].trim()
        val bpo = ballsPerOver.coerceAtLeast(1)
        val dotParts = oversStr.split('.')
        val completedOvers = dotParts.getOrNull(0)?.toIntOrNull() ?: 0
        val ballsInOver = dotParts.getOrNull(1)?.toIntOrNull() ?: 0
        val legalBalls = (completedOvers * bpo) + ballsInOver.coerceIn(0, bpo - 1)
        val crr = if (legalBalls > 0) (runs * bpo.toDouble()) / legalBalls else 0.0
        return ParsedRemoteSummary(
            runs = runs,
            wickets = wickets,
            oversFormatted = oversStr,
            legalBalls = legalBalls,
            currentRunRate = crr,
        )
    }

    fun buildPrioritizedLiveMatches(
        localMatches: List<MatchOverview>,
        remoteLiveMatches: List<FirestoreMatch>,
        teams: List<TeamEntity>,
        localTournaments: List<TournamentOverview>,
        publicTournaments: List<FirestoreTournament>,
        savedTournamentIds: Set<String>,
        currentAuthUid: String?,
        userLatitude: Double?,
        userLongitude: Double?,
        userRegion: String,
        maxCount: Int = 3,
        staleThresholdHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<HomeLiveMatchCardModel> {
        val teamsById = teams.associateBy { it.id }
        val teamsByNormName = teams.associateBy { normalizeKey(it.name) }
        val userTournamentIds = localTournaments
            .filter { !it.config.archived && (currentAuthUid == null || it.entity.ownerUid == null || it.entity.ownerUid == currentAuthUid) }
            .map { it.entity.id }
            .toSet()
        val tournamentNamesById = buildMap<String, String> {
            publicTournaments.forEach { pt ->
                if (pt.id.isNotBlank() && pt.name.isNotBlank()) put(pt.id, pt.name)
            }
            localTournaments.forEach { lt ->
                if (lt.entity.id.isNotBlank() && lt.entity.name.isNotBlank()) put(lt.entity.id, lt.entity.name)
            }
        }
        val tournamentBannersById = buildMap<String, String> {
            publicTournaments.forEach { pt ->
                val snap = CricHubJson.decodeTournamentPublicSnapshot(pt.publicConfigJson.orEmpty())
                MediaUrlResolver.resolveEffectiveTournamentBanner(pt.bannerUrl, snap?.bannerUrl)
                    ?.let { put(pt.id, it) }
            }
            localTournaments.forEach { lt ->
                MediaUrlResolver.normalizeUrl(lt.entity.bannerUrl)
                    ?.let { put(lt.entity.id, it) }
            }
        }
        val userCoords = if (userLatitude != null && userLongitude != null) {
            userLatitude to userLongitude
        } else {
            TournamentDistanceHelper.knownCoordinatesForPlace(userRegion)
        }
        val regionTokens = userRegion
            .split(",", "·", "-")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 3 }

        val activeStatuses = setOf(MatchStatus.LIVE, MatchStatus.INNINGS_BREAK, MatchStatus.INTERRUPTED)

        fun resolveTeam(id: String?, name: String): TeamEntity? {
            if (!id.isNullOrBlank()) {
                teamsById[id]?.let { return it }
            }
            return teamsByNormName[normalizeKey(name)]
        }

        fun resolveDistance(venue: String?): Double? {
            if (userCoords == null || venue.isNullOrBlank()) return null
            val coords = TournamentDistanceHelper.knownCoordinatesForPlace(venue) ?: return null
            return TournamentDistanceHelper.distanceKm(userCoords.first, userCoords.second, coords.first, coords.second)
        }

        fun resolvePriorityTier(
            canScore: Boolean,
            teamAId: String?,
            teamAName: String,
            teamBId: String?,
            teamBName: String,
            tournamentId: String?,
            venue: String?,
            distanceKm: Double?,
        ): Int {
            if (canScore) return 0
            val involvesMyTeam = resolveTeam(teamAId, teamAName) != null || resolveTeam(teamBId, teamBName) != null
            if (involvesMyTeam) return 1
            val inFollowedTournament = !tournamentId.isNullOrBlank() &&
                (tournamentId in savedTournamentIds || tournamentId in userTournamentIds)
            if (inFollowedTournament) return 2
            val venueLower = venue?.lowercase(Locale.US).orEmpty()
            val matchesRegionText = regionTokens.any { token -> venueLower.contains(token) }
            val isNearby = (distanceKm != null && distanceKm <= 60.0) || matchesRegionText
            return if (isNearby) 3 else 4
        }

        val localModels = localMatches
            .filter {
                it.scoreState.status in activeStatuses &&
                    !isStaleLiveMatch(
                        status = it.scoreState.status,
                        lastActivityAtMillis = it.lastDeliveryAtMillis,
                        thresholdHours = staleThresholdHours,
                        nowMillis = nowMillis,
                    )
            }
            .map { overview ->
                val st = overview.scoreState
                val entity = overview.entity
                val canScore = CricHubParticipationResolver.canUserScoreMatch(
                    match = entity,
                    localTournaments = localTournaments,
                    currentAuthUid = currentAuthUid,
                )
                val teamAEntity = resolveTeam(entity.teamAId, st.setup.teamAName)
                val teamBEntity = resolveTeam(entity.teamBId, st.setup.teamBName)

                val inn1 = st.innings1
                val inn2 = st.innings2
                val activeBattingName = st.activeInnings.battingTeamName
                val teamABatting = normalizeKey(activeBattingName) == normalizeKey(st.setup.teamAName)

                fun scoreForTeam(teamName: String): Triple<Int?, Int?, String?> {
                    val norm = normalizeKey(teamName)
                    return when {
                        normalizeKey(inn1.battingTeamName) == norm ->
                            Triple(inn1.totalRuns, inn1.wickets, inn1.oversFormatted)
                        inn2 != null && normalizeKey(inn2.battingTeamName) == norm ->
                            Triple(inn2.totalRuns, inn2.wickets, inn2.oversFormatted)
                        else -> Triple(null, null, null)
                    }
                }

                val teamAScore = scoreForTeam(st.setup.teamAName)
                val teamBScore = scoreForTeam(st.setup.teamBName)

                val rowA = HomeLiveTeamScore(
                    name = st.setup.teamAName,
                    shortName = teamAEntity?.shortName.orEmpty(),
                    logoUrl = teamAEntity?.logoUrl,
                    runs = teamAScore.first,
                    wickets = teamAScore.second,
                    overs = teamAScore.third,
                    isBatting = teamABatting,
                )
                val rowB = HomeLiveTeamScore(
                    name = st.setup.teamBName,
                    shortName = teamBEntity?.shortName.orEmpty(),
                    logoUrl = teamBEntity?.logoUrl,
                    runs = teamBScore.first,
                    wickets = teamBScore.second,
                    overs = teamBScore.third,
                    isBatting = !teamABatting,
                )
                // Show batting team second in 2nd innings (defending team on top, chasing team below)
                // and batting team first in 1st innings for natural cricket scoreboard scan.
                val (topTeam, bottomTeam) = if (st.currentInningsNumber == 2) {
                    if (rowA.isBatting) rowB to rowA else rowA to rowB
                } else {
                    if (rowA.isBatting) rowA to rowB else rowB to rowA
                }

                val dist = resolveDistance(st.setup.venue)
                val tier = resolvePriorityTier(
                    canScore = canScore,
                    teamAId = entity.teamAId,
                    teamAName = st.setup.teamAName,
                    teamBId = entity.teamBId,
                    teamBName = st.setup.teamBName,
                    tournamentId = entity.tournamentId,
                    venue = st.setup.venue,
                    distanceKm = dist,
                )

                val crrText = if (st.activeInnings.legalBalls > 0 || st.activeInnings.totalRuns > 0) {
                    CricketScoringEngine.formatRate(st.activeInnings.currentRunRate)
                } else {
                    null
                }
                val rrrText = if (st.currentInningsNumber == 2 && st.targetRuns > 0 && st.requiredRunRate > 0) {
                    CricketScoringEngine.formatRate(st.requiredRunRate)
                } else null
                val resSummary = st.resultSummary?.resultText?.takeIf { it.isNotBlank() }

                HomeLiveMatchCardModel(
                    matchId = entity.id,
                    matchTitle = st.setup.title,
                    bannerUrl = MediaUrlResolver.resolveEffectiveMatchBanner(
                        matchBannerUrl = entity.bannerUrl,
                        tournamentBannerUrl = entity.tournamentId?.let { tournamentBannersById[it] },
                    ),
                    ballType = st.setup.ballType,
                    tournamentName = entity.tournamentId?.let { tournamentNamesById[it] },
                    venue = st.setup.venue,
                    status = st.status,
                    playingConditions = st.setup.playingConditions,
                    totalOvers = st.setup.overs,
                    currentInningsNumber = st.currentInningsNumber,
                    topTeam = topTeam,
                    bottomTeam = bottomTeam,
                    battingTeamName = activeBattingName,
                    currentRunRateFormatted = crrText,
                    targetRuns = st.targetRuns,
                    runsNeeded = if (st.currentInningsNumber == 2 && st.targetRuns > 0) st.runsNeeded else null,
                    ballsRemaining = if (st.currentInningsNumber == 2 && st.targetRuns > 0) st.ballsRemaining else null,
                    canScore = canScore,
                    priorityTier = tier,
                    distanceKm = dist,
                    updatedAtMillis = entity.updatedAtMillis,
                    requiredRunRateFormatted = rrrText,
                    resultSummary = resSummary,
                )
            }

        val localIds = localMatches.map { it.entity.id }.toSet()
        val remoteModels = remoteLiveMatches
            .filter { it.id !in localIds }
            .mapNotNull { fm ->
                val status = MatchStatus.entries.firstOrNull { it.name == fm.status } ?: MatchStatus.LIVE
                val remoteActivityAtMillis = fm.updatedAt?.toDate()?.time ?: fm.createdAt?.toDate()?.time ?: 0L
                if (status !in activeStatuses || isStaleLiveMatch(
                        status = status,
                        lastActivityAtMillis = remoteActivityAtMillis,
                        thresholdHours = staleThresholdHours,
                        nowMillis = nowMillis,
                    )
                ) return@mapNotNull null

                val canScore = currentAuthUid != null && (
                    fm.userId == currentAuthUid ||
                        (!fm.tournamentId.isNullOrBlank() &&
                            localTournaments.any {
                                it.entity.id == fm.tournamentId &&
                                    CricHubParticipationResolver.isAuthorizedTournamentManagerOrScorer(it, currentAuthUid)
                            })
                    )
                val teamAEntity = resolveTeam(fm.teamAId, fm.teamAName)
                val teamBEntity = resolveTeam(fm.teamBId, fm.teamBName)

                val parsedCond = fm.playingConditionsJson?.takeIf { it.isNotBlank() }?.let {
                    CricHubJson.decodePlayingConditions(it)
                }?.takeIf { it.format != PlayingFormat.NOT_SPECIFIED }
                    ?: PlayingConditions(format = PlayingFormat.fromCode(fm.playingFormat))

                val bpo = (fm.rules["ballsPerOver"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 6
                val parsed = parseRemoteInningsSummary(fm.inningsSummary, bpo)
                val target = fm.targetRuns.toInt().coerceAtLeast(0)
                val inningsNum = if (target > 0) 2 else 1
                val totalOvers = fm.overs.toInt().coerceAtLeast(1)

                val battingName = fm.battingTeamName.ifBlank { fm.teamAName }
                val teamABatting = normalizeKey(battingName) == normalizeKey(fm.teamAName)
                val otherName = if (teamABatting) fm.teamBName else fm.teamAName

                val battingScoreRow = HomeLiveTeamScore(
                    name = battingName,
                    shortName = (if (teamABatting) teamAEntity else teamBEntity)?.shortName.orEmpty(),
                    logoUrl = (if (teamABatting) teamAEntity else teamBEntity)?.logoUrl,
                    runs = parsed?.runs,
                    wickets = parsed?.wickets,
                    overs = parsed?.oversFormatted,
                    isBatting = true,
                )
                val otherScoreRow = HomeLiveTeamScore(
                    name = otherName,
                    shortName = (if (teamABatting) teamBEntity else teamAEntity)?.shortName.orEmpty(),
                    logoUrl = (if (teamABatting) teamBEntity else teamAEntity)?.logoUrl,
                    runs = if (inningsNum == 2 && target > 0) (target - 1).coerceAtLeast(0) else null,
                    wickets = if (inningsNum == 2 && target > 0) 0 else null,
                    overs = if (inningsNum == 2) "${totalOvers}.0" else null,
                    isBatting = false,
                )

                val (topTeam, bottomTeam) = if (inningsNum == 2) {
                    otherScoreRow to battingScoreRow
                } else {
                    battingScoreRow to otherScoreRow
                }

                val crrText = if (parsed != null && (parsed.legalBalls > 0 || parsed.runs > 0)) {
                    CricketScoringEngine.formatRate(parsed.currentRunRate)
                } else {
                    null
                }
                val runsNeeded = if (inningsNum == 2 && target > 0 && parsed != null) {
                    (target - parsed.runs).coerceAtLeast(0)
                } else {
                    null
                }
                val ballsRemaining = if (inningsNum == 2 && target > 0 && parsed != null) {
                    ((totalOvers * bpo) - parsed.legalBalls).coerceAtLeast(0)
                } else {
                    null
                }
                val rrrText = if (inningsNum == 2 && target > 0 && ballsRemaining != null && ballsRemaining > 0 && runsNeeded != null) {
                    val rrr = (runsNeeded.toDouble() * bpo.toDouble()) / ballsRemaining
                    CricketScoringEngine.formatRate(rrr)
                } else null
                val resSummary = fm.resultText?.takeIf { it.isNotBlank() }

                val dist = resolveDistance(fm.venue)
                val tier = resolvePriorityTier(
                    canScore = canScore,
                    teamAId = fm.teamAId,
                    teamAName = fm.teamAName,
                    teamBId = fm.teamBId,
                    teamBName = fm.teamBName,
                    tournamentId = fm.tournamentId,
                    venue = fm.venue,
                    distanceKm = dist,
                )

                val remoteBallType = BallType.entries.firstOrNull { it.name == fm.ballType } ?: BallType.TENNIS_HARD
                HomeLiveMatchCardModel(
                    matchId = fm.id,
                    matchTitle = fm.title,
                    bannerUrl = MediaUrlResolver.resolveEffectiveMatchBanner(
                        matchBannerUrl = fm.bannerUrl,
                        tournamentBannerUrl = fm.tournamentId?.let { tournamentBannersById[it] },
                    ),
                    ballType = remoteBallType,
                    tournamentName = fm.tournamentId?.let { tournamentNamesById[it] },
                    venue = fm.venue.orEmpty(),
                    status = status,
                    playingConditions = parsedCond,
                    totalOvers = totalOvers,
                    currentInningsNumber = inningsNum,
                    topTeam = topTeam,
                    bottomTeam = bottomTeam,
                    battingTeamName = battingName,
                    currentRunRateFormatted = crrText,
                    targetRuns = target,
                    runsNeeded = runsNeeded,
                    ballsRemaining = ballsRemaining,
                    canScore = canScore,
                    priorityTier = tier,
                    distanceKm = dist,
                    updatedAtMillis = fm.updatedAt?.toDate()?.time ?: 0L,
                    requiredRunRateFormatted = rrrText,
                    resultSummary = resSummary,
                )
            }

        return (localModels + remoteModels)
            .sortedWith(
                compareBy<HomeLiveMatchCardModel> { it.priorityTier }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.updatedAtMillis }
            )
            .take(maxCount)
    }

    fun mapLocalMatchOverviewToLiveCard(
        overview: MatchOverview,
        teams: List<TeamEntity> = emptyList(),
        tournamentName: String? = null,
        tournamentBannerUrl: String? = null,
        currentAuthUid: String? = null,
    ): HomeLiveMatchCardModel? {
        return buildPrioritizedLiveMatches(
            localMatches = listOf(overview),
            remoteLiveMatches = emptyList(),
            teams = teams,
            localTournaments = emptyList(),
            publicTournaments = if (!tournamentName.isNullOrBlank() && !overview.entity.tournamentId.isNullOrBlank()) {
                listOf(
                    FirestoreTournament(
                        id = overview.entity.tournamentId,
                        name = tournamentName,
                        bannerUrl = tournamentBannerUrl,
                    )
                )
            } else {
                emptyList()
            },
            savedTournamentIds = emptySet(),
            currentAuthUid = currentAuthUid,
            userLatitude = null,
            userLongitude = null,
            userRegion = "",
            maxCount = 1,
        ).firstOrNull()?.let { card ->
            if (card.bannerUrl == null && !tournamentBannerUrl.isNullOrBlank()) {
                card.copy(bannerUrl = MediaUrlResolver.normalizeUrl(tournamentBannerUrl))
            } else card
        }
    }

    fun buildPrioritizedBoundaryTournaments(
        localTournaments: List<TournamentOverview>,
        publicTournaments: List<FirestoreTournament>,
        userLatitude: Double?,
        userLongitude: Double?,
        userRegion: String,
        maxCount: Int = 3,
    ): List<HomeBoundaryTournamentCardModel> {
        val userCoords = if (userLatitude != null && userLongitude != null) {
            userLatitude to userLongitude
        } else {
            TournamentDistanceHelper.knownCoordinatesForPlace(userRegion)
        }
        val regionTokens = userRegion
            .split(",", "·", "-")
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.length >= 3 }

        fun distanceOrNull(
            lat: Double?,
            lon: Double?,
            placeCandidates: List<String?>,
        ): Double? {
            if (userCoords == null) return null
            val fallback = if (lat == null || lon == null) {
                TournamentDistanceHelper.knownCoordinatesForPlace(
                    placeCandidates.firstOrNull { !it.isNullOrBlank() }
                )
            } else null
            val targetLat = lat ?: fallback?.first ?: return null
            val targetLon = lon ?: fallback?.second ?: return null
            return TournamentDistanceHelper.distanceKm(userCoords.first, userCoords.second, targetLat, targetLon)
        }

        val localModels = localTournaments
            .filter { t ->
                t.status != TournamentStatus.DRAFT && !t.entity.isDraft && !t.config.archived
            }
            .map { t ->
                val loc = t.config.location
                val venue = loc.venueName.ifBlank { t.entity.venue }
                val locality = loc.shortPlaceLabel.ifBlank { t.entity.cityRegion }
                val dist = distanceOrNull(
                    lat = loc.latitude,
                    lon = loc.longitude,
                    placeCandidates = listOf(loc.city, loc.areaVillage, t.entity.cityRegion, t.entity.venue),
                )
                val resolvedBanner = MediaUrlResolver.normalizeUrl(t.entity.bannerUrl)
                val resolvedCond = t.config.playingConditions.let { cond ->
                    if (cond.format == PlayingFormat.NOT_SPECIFIED && t.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                        cond.copy(format = t.playingFormat)
                    } else cond
                }
                HomeBoundaryTournamentCardModel(
                    id = t.entity.id,
                    name = t.entity.name,
                    bannerUrl = resolvedBanner,
                    posterConfig = t.config.posterConfig,
                    status = t.status,
                    playingConditions = resolvedCond,
                    category = t.category,
                    format = t.format,
                    ballType = t.ballType,
                    oversPerMatch = t.entity.oversPerMatch,
                    venue = venue,
                    locality = locality,
                    distanceKm = dist,
                    startDateLabel = t.entity.startDateLabel,
                    endDateLabel = t.config.endDateLabel,
                    entryFeeInr = t.entity.entryFeeInr,
                    winnerPrizeText = t.config.prizes.winnerDisplayText,
                    runnerUpPrizeText = t.config.prizes.runnerUpDisplayText,
                    confirmedTeamsCount = t.teams.size,
                    maxTeams = t.config.maxTeams.coerceAtLeast(t.teams.size.coerceAtLeast(2)),
                    updatedAtMillis = t.entity.updatedAtMillis,
                    creatorName = t.entity.creatorName.ifBlank { t.config.organizer.contactName },
                    organizationName = t.config.organizer.organizationName,
                )
            }

        val localIds = localTournaments.map { it.entity.id }.toSet()
        val remoteModels = publicTournaments
            .filter { it.id !in localIds }
            .mapNotNull { pt ->
                val status = TournamentStatus.entries.firstOrNull { it.name == pt.status }
                    ?: if (pt.registrationOpen) TournamentStatus.REGISTRATION_OPEN else TournamentStatus.ONGOING
                if (status == TournamentStatus.DRAFT) return@mapNotNull null

                val snap = CricHubJson.decodeTournamentPublicSnapshot(pt.publicConfigJson.orEmpty())
                val category = snap?.category
                    ?: TournamentCategory.entries.firstOrNull { it.name == pt.category }
                    ?: TournamentCategory.VILLAGE
                val format = TournamentFormat.entries.firstOrNull { it.name == pt.format }
                    ?: TournamentFormat.KNOCKOUT
                val ballType = BallType.entries.firstOrNull { it.name == pt.ballType }
                    ?: BallType.TENNIS_HARD
                val playingCond = pt.playingConditionsJson?.takeIf { it.isNotBlank() }?.let {
                    CricHubJson.decodePlayingConditions(it)
                }?.takeIf { it.format != PlayingFormat.NOT_SPECIFIED }
                    ?: snap?.playingConditions?.takeIf { it.format != PlayingFormat.NOT_SPECIFIED }
                    ?: PlayingConditions(
                        format = snap?.playingFormat?.takeIf { it != PlayingFormat.NOT_SPECIFIED }
                            ?: PlayingFormat.fromCode(pt.playingFormat)
                    )

                val venue = snap?.location?.venueName?.takeIf { it.isNotBlank() }
                    ?: pt.venue.orEmpty()
                val locality = snap?.location?.shortPlaceLabel?.takeIf { it.isNotBlank() }
                    ?: pt.cityRegion
                val dist = distanceOrNull(
                    lat = snap?.location?.latitude,
                    lon = snap?.location?.longitude,
                    placeCandidates = listOf(snap?.location?.city, snap?.location?.areaVillage, pt.cityRegion, pt.venue),
                )

                val winnerText = snap?.prizes?.winnerDisplayText ?: run {
                    if (pt.prizePoolInr > 0L) "₹${formatInr(pt.prizePoolInr.toInt())}" else "Trophy"
                }
                val runnerUpText = snap?.prizes?.runnerUpDisplayText ?: "Trophy"
                val maxTeams = (snap?.maxTeams ?: pt.maxTeams.toInt()).coerceAtLeast(pt.teamCount.toInt().coerceAtLeast(2))

                HomeBoundaryTournamentCardModel(
                    id = pt.id,
                    name = pt.name,
                    bannerUrl = MediaUrlResolver.normalizeUrl(pt.bannerUrl)
                        ?: MediaUrlResolver.normalizeUrl(snap?.bannerUrl),
                    posterConfig = snap?.posterConfig,
                    status = status,
                    playingConditions = playingCond,
                    category = category,
                    format = format,
                    ballType = ballType,
                    oversPerMatch = pt.oversPerMatch.toInt().coerceAtLeast(1),
                    venue = venue,
                    locality = locality,
                    distanceKm = dist,
                    startDateLabel = pt.startDateLabel,
                    endDateLabel = snap?.endDateLabel?.takeIf { it.isNotBlank() } ?: pt.endDateLabel,
                    entryFeeInr = pt.entryFeeInr.toInt().coerceAtLeast(0),
                    winnerPrizeText = winnerText,
                    runnerUpPrizeText = runnerUpText,
                    confirmedTeamsCount = pt.teamCount.toInt().coerceAtLeast(0),
                    maxTeams = maxTeams,
                    updatedAtMillis = pt.updatedAt?.toDate()?.time ?: 0L,
                    creatorName = pt.creatorName.ifBlank { snap?.publicOrganizerName.orEmpty() },
                    organizationName = snap?.publicOrganizerOrg.orEmpty(),
                )
            }

        fun statusRank(status: TournamentStatus): Int = when (status) {
            TournamentStatus.REGISTRATION_OPEN -> 0
            TournamentStatus.ONGOING -> 1
            TournamentStatus.COMPLETED -> 2
            TournamentStatus.DRAFT -> 3
        }

        fun hasOpenSlotsRank(item: HomeBoundaryTournamentCardModel): Int =
            if (item.status == TournamentStatus.REGISTRATION_OPEN && item.remainingSlots > 0) 0 else 1

        fun localityMatchRank(item: HomeBoundaryTournamentCardModel): Int {
            if (regionTokens.isEmpty()) return 1
            val combined = "${item.venue} ${item.locality}".lowercase(Locale.US)
            return if (regionTokens.any { combined.contains(it) }) 0 else 1
        }

        return (localModels + remoteModels)
            .sortedWith(
                compareBy<HomeBoundaryTournamentCardModel> { hasOpenSlotsRank(it) }
                    .thenBy { statusRank(it.status) }
                    .thenBy { it.distanceKm ?: Double.MAX_VALUE }
                    .thenBy { localityMatchRank(it) }
                    .thenByDescending { it.updatedAtMillis }
            )
            .take(maxCount)
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
}

internal fun localizedBallTypeName(context: Context, ballType: BallType): String = when (ballType) {
    BallType.TENNIS_HARD -> context.getString(R.string.ball_type_tennis_hard)
    BallType.TENNIS_SOFT -> context.getString(R.string.ball_type_tennis_soft)
    BallType.LEATHER -> context.getString(R.string.ball_type_leather)
    BallType.OTHER -> context.getString(R.string.ball_type_other)
}

internal fun localizedTournamentFormatName(context: Context, format: TournamentFormat): String = when (format) {
    TournamentFormat.LEAGUE -> context.getString(R.string.tournament_format_league)
    TournamentFormat.KNOCKOUT -> context.getString(R.string.tournament_format_knockout)
    TournamentFormat.GROUP_KNOCKOUT -> context.getString(R.string.tournament_format_group_knockout)
    TournamentFormat.CUSTOM -> context.getString(R.string.tournament_category_custom)
}

internal fun localizedTournamentCategoryName(context: Context, category: TournamentCategory): String = when (category) {
    TournamentCategory.VILLAGE -> context.getString(R.string.tournament_category_village)
    TournamentCategory.CLUB -> context.getString(R.string.tournament_category_club)
    TournamentCategory.TURF -> context.getString(R.string.tournament_category_turf)
    TournamentCategory.CORPORATE -> context.getString(R.string.tournament_category_corporate)
    TournamentCategory.SCHOOL_COLLEGE -> context.getString(R.string.tournament_category_school_college)
    TournamentCategory.CUSTOM -> context.getString(R.string.tournament_category_custom)
}

internal fun localizedTournamentStatusName(context: Context, status: TournamentStatus): String = when (status) {
    TournamentStatus.REGISTRATION_OPEN -> context.getString(R.string.tournament_status_open)
    TournamentStatus.ONGOING -> context.getString(R.string.tournament_status_live)
    TournamentStatus.COMPLETED -> context.getString(R.string.tournament_status_completed)
    TournamentStatus.DRAFT -> context.getString(R.string.tournament_status_draft)
}

internal fun localizedMatchStatusName(context: Context, status: MatchStatus): String = when (status) {
    MatchStatus.LIVE -> context.getString(R.string.match_status_live)
    MatchStatus.INNINGS_BREAK -> context.getString(R.string.match_status_break)
    MatchStatus.SCHEDULED -> context.getString(R.string.match_status_upcoming)
    MatchStatus.INTERRUPTED -> context.getString(R.string.match_status_paused)
    MatchStatus.COMPLETED -> context.getString(R.string.match_status_completed)
    MatchStatus.ABANDONED -> context.getString(R.string.match_status_abandoned)
}

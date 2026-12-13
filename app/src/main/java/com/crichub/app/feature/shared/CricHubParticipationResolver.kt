package com.crichub.app.feature.shared

import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.common.STALE_LIVE_MATCH_DEFAULT_HOURS
import com.crichub.app.core.common.TournamentDistanceHelper
import com.crichub.app.core.common.isStaleLiveMatch
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.network.FirestoreMatch
import com.crichub.app.core.network.FirestoreTournament
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.MatchOverview
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayerProfile
import com.crichub.app.domain.scoring.PlayingConditions
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentCategory
import com.crichub.app.domain.scoring.TournamentFormat
import com.crichub.app.domain.scoring.TournamentPosterConfig
import com.crichub.app.domain.scoring.TournamentRole
import com.crichub.app.domain.scoring.TournamentStatus
import com.crichub.app.domain.scoring.formatInr
import com.crichub.app.feature.home.HomeBoundaryTournamentCardModel
import com.crichub.app.feature.home.HomeDashboardMapper
import com.crichub.app.feature.home.HomeLiveMatchCardModel
import com.crichub.app.feature.home.HomeLiveTeamScore
import java.util.Locale

enum class PersonalTournamentRole {
    ORGANIZING,
    PARTICIPATING,
}

data class PersonalTournamentItem(
    val id: String,
    val name: String,
    val category: TournamentCategory,
    val format: TournamentFormat,
    val playingConditions: PlayingConditions,
    val ballType: BallType,
    val oversPerMatch: Int,
    val venue: String,
    val cityRegion: String,
    val startDateLabel: String,
    val endDateLabel: String,
    val bannerUrl: String?,
    val posterConfig: TournamentPosterConfig?,
    val status: TournamentStatus,
    val isDraft: Boolean,
    val isArchived: Boolean,
    val isCreator: Boolean,
    val isManager: Boolean,
    val isParticipating: Boolean,
    val role: PersonalTournamentRole,
    val creatorName: String,
    val organizationName: String,
    val confirmedTeamsCount: Int,
    val maxTeams: Int,
    val upcomingFixtureSummary: String?,
    // Strictly null for participant/public viewers so private organizer financials never leak
    val pendingRegistrationsCount: Int? = null,
    val collectedFeesInr: Int? = null,
    val outstandingFeesInr: Int? = null,
    // Participant-specific metadata
    val participatingTeamName: String? = null,
    val participationStatus: RegistrationStatus? = null,
    val updatedAtMillis: Long = 0L,
    val tournamentRole: TournamentRole = TournamentRole.NONE,
) {
    val canManage: Boolean
        get() = role == PersonalTournamentRole.ORGANIZING
}

enum class PersonalMatchRole {
    CREATOR,
    SCORER,
    MANAGER,
    PARTICIPANT,
}

data class PersonalMatchItem(
    val overview: MatchOverview,
    val tournamentName: String?,
    val roles: Set<PersonalMatchRole>,
    val canScore: Boolean,
    val isDraft: Boolean,
    val isInactive: Boolean = false,
    val updatedAtMillis: Long,
)

data class ExplorePublicMatchItem(
    val card: HomeLiveMatchCardModel,
    val venue: String,
    val tournamentId: String?,
    val tournamentName: String?,
    val scheduledTimeLabel: String,
    val isLive: Boolean,
    val isInactive: Boolean = false,
    val isUpcoming: Boolean,
    val isCompleted: Boolean,
    val updatedAtMillis: Long,
)

object CricHubParticipationResolver {

    fun canUserScoreMatch(
        match: MatchEntity,
        localTournaments: List<TournamentOverview>,
        currentAuthUid: String?,
    ): Boolean {
        if (match.ownerUid == null) return true
        if (currentAuthUid != null && match.ownerUid == currentAuthUid) return true
        if (currentAuthUid != null && !match.tournamentId.isNullOrBlank()) {
            val tournament = localTournaments.firstOrNull { it.entity.id == match.tournamentId }
            if (tournament != null && isAuthorizedTournamentManagerOrScorer(tournament, currentAuthUid)) {
                return true
            }
        }
        return false
    }

    fun resolveTournamentRole(
        tournament: TournamentOverview,
        currentAuthUid: String?,
    ): TournamentRole {
        val ownerUid = tournament.entity.ownerUid
        if (ownerUid == null) return TournamentRole.OWNER
        if (currentAuthUid == null) return TournamentRole.NONE
        if (ownerUid == currentAuthUid) return TournamentRole.OWNER
        val org = tournament.config.organizer
        if (currentAuthUid in org.coOrganizerUids) return TournamentRole.CO_ORGANIZER
        if (currentAuthUid in org.scorerUids) return TournamentRole.SCORER
        val memberRole = tournament.config.organizerMembers.firstOrNull { it.userUid == currentAuthUid }?.role
        return memberRole ?: TournamentRole.NONE
    }

    fun isAuthorizedTournamentManagerOrScorer(
        tournament: TournamentOverview,
        currentAuthUid: String?,
    ): Boolean = resolveTournamentRole(tournament, currentAuthUid) != TournamentRole.NONE

    fun isAuthorizedTournamentOrganizer(
        tournament: TournamentOverview,
        currentAuthUid: String?,
    ): Boolean {
        val role = resolveTournamentRole(tournament, currentAuthUid)
        return role == TournamentRole.OWNER || role == TournamentRole.CO_ORGANIZER
    }

    fun resolvePersonalTournaments(
        localTournaments: List<TournamentOverview>,
        publicTournaments: List<FirestoreTournament>,
        localMatches: List<MatchOverview>,
        matchPlayers: List<MatchPlayerEntity>,
        currentAuthUid: String?,
        selfPlayerProfile: PlayerProfile?,
    ): List<PersonalTournamentItem> {
        val selfPlayerId = selfPlayerProfile?.id
        val matchesById = localMatches.associateBy { it.entity.id }
        val participatingTournamentIdsFromMatches = buildSet {
            if (selfPlayerId != null) {
                matchPlayers.forEach { mp ->
                    if (mp.permanentPlayerId == selfPlayerId) {
                        matchesById[mp.matchId]?.entity?.tournamentId?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
        }
        val playerMatchTeamNameByTournamentId = buildMap<String, String> {
            if (selfPlayerId != null) {
                matchPlayers.forEach { mp ->
                    if (mp.permanentPlayerId == selfPlayerId) {
                        val tId = matchesById[mp.matchId]?.entity?.tournamentId
                        if (!tId.isNullOrBlank() && mp.teamName.isNotBlank() && tId !in this) {
                            put(tId, mp.teamName)
                        }
                    }
                }
            }
        }

        val resolvedById = LinkedHashMap<String, PersonalTournamentItem>()

        localTournaments.forEach { t ->
            val staffRole = resolveTournamentRole(t, currentAuthUid)
            val isCreator = staffRole == TournamentRole.OWNER
            val isCoOrg = staffRole == TournamentRole.CO_ORGANIZER
            val isScorer = staffRole == TournamentRole.SCORER
            val isManager = isCreator || isCoOrg || isScorer

            val matchingReg = t.registrations.firstOrNull { reg ->
                (currentAuthUid != null && reg.captainUid == currentAuthUid) ||
                    (selfPlayerId != null && reg.captainPermanentPlayerId == selfPlayerId) ||
                    (selfPlayerId != null && reg.resolvedSquadPlayers().any { it.permanentPlayerId == selfPlayerId })
            }
            val playedInTournament = t.entity.id in participatingTournamentIdsFromMatches
            val isParticipant = matchingReg != null || playedInTournament

            if (!isManager && !isParticipant) return@forEach

            val role = if (isManager) PersonalTournamentRole.ORGANIZING else PersonalTournamentRole.PARTICIPATING
            val isFinancialManager = isCreator || isCoOrg

            val teamFilterName = matchingReg?.teamName ?: playerMatchTeamNameByTournamentId[t.entity.id]
            val upcomingFixture = t.fixtures
                .filter { !it.isCompleted && !it.isBye && it.teamAName.isNotBlank() && it.teamBName.isNotBlank() }
                .firstOrNull { fx ->
                    role == PersonalTournamentRole.ORGANIZING ||
                        teamFilterName.isNullOrBlank() ||
                        fx.teamAName.equals(teamFilterName, ignoreCase = true) ||
                        fx.teamBName.equals(teamFilterName, ignoreCase = true)
                }
                ?.let { fx ->
                    buildString {
                        append("${fx.teamAName} vs ${fx.teamBName}")
                        if (fx.dateLabel.isNotBlank()) append(" · ${fx.dateLabel}")
                        if (fx.timeSlotLabel.isNotBlank()) append(" ${fx.timeSlotLabel}")
                    }
                }

            val pendingCount = if (isFinancialManager) {
                t.registrations.count {
                    it.status == RegistrationStatus.REQUESTED || it.status == RegistrationStatus.PENDING_CONFIRMATION
                }
            } else null

            val resolvedConditions = t.config.playingConditions.let { cond ->
                if (cond.format == PlayingFormat.NOT_SPECIFIED && t.playingFormat != PlayingFormat.NOT_SPECIFIED) {
                    cond.copy(format = t.playingFormat)
                } else cond
            }

            resolvedById[t.entity.id] = PersonalTournamentItem(
                id = t.entity.id,
                name = t.entity.name,
                category = t.category,
                format = t.format,
                playingConditions = resolvedConditions,
                ballType = t.ballType,
                oversPerMatch = t.entity.oversPerMatch,
                venue = t.entity.venue,
                cityRegion = t.entity.cityRegion,
                startDateLabel = t.entity.startDateLabel,
                endDateLabel = t.config.endDateLabel,
                bannerUrl = t.entity.bannerUrl,
                posterConfig = t.config.posterConfig,
                status = t.status,
                isDraft = t.status == TournamentStatus.DRAFT || t.entity.isDraft,
                isArchived = t.config.archived,
                isCreator = isCreator,
                isManager = isManager,
                isParticipating = isParticipant,
                role = role,
                creatorName = t.entity.creatorName.ifBlank { t.config.organizer.contactName },
                organizationName = t.config.organizer.organizationName,
                confirmedTeamsCount = t.teams.size,
                maxTeams = t.config.maxTeams.coerceAtLeast(t.teams.size.coerceAtLeast(2)),
                upcomingFixtureSummary = upcomingFixture,
                pendingRegistrationsCount = pendingCount,
                collectedFeesInr = if (isFinancialManager) t.financialSummary.totalCollectedInr else null,
                outstandingFeesInr = if (isFinancialManager) t.financialSummary.outstandingEntryFeesInr else null,
                participatingTeamName = teamFilterName,
                participationStatus = matchingReg?.status ?: if (playedInTournament) RegistrationStatus.CONFIRMED else null,
                updatedAtMillis = t.entity.updatedAtMillis,
                tournamentRole = staffRole,
            )
        }

        // Also include public tournaments where user is creator or verified participant in a match
        // (and not yet synced locally), strictly deduplicated by id.
        publicTournaments.forEach { pt ->
            if (pt.id in resolvedById) return@forEach
            val isCreator = currentAuthUid != null && pt.userId == currentAuthUid
            val isCoOrg = currentAuthUid != null && currentAuthUid in pt.coOrganizerUids
            val isScorer = currentAuthUid != null && currentAuthUid in pt.scorerUids
            val isStaff = isCreator || isCoOrg || isScorer
            val playedInTournament = pt.id in participatingTournamentIdsFromMatches
            if (!isStaff && !playedInTournament) return@forEach

            val snap = CricHubJson.decodeTournamentPublicSnapshot(pt.publicConfigJson.orEmpty())
            val status = TournamentStatus.entries.firstOrNull { it.name == pt.status }
                ?: if (pt.registrationOpen) TournamentStatus.REGISTRATION_OPEN else TournamentStatus.ONGOING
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
                ?: PlayingConditions(format = PlayingFormat.fromCode(pt.playingFormat))

            val staffRole = when {
                isCreator -> TournamentRole.OWNER
                isCoOrg -> TournamentRole.CO_ORGANIZER
                isScorer -> TournamentRole.SCORER
                else -> TournamentRole.NONE
            }
            val role = if (isStaff) PersonalTournamentRole.ORGANIZING else PersonalTournamentRole.PARTICIPATING
            resolvedById[pt.id] = PersonalTournamentItem(
                id = pt.id,
                name = pt.name,
                category = category,
                format = format,
                playingConditions = playingCond,
                ballType = ballType,
                oversPerMatch = pt.oversPerMatch.toInt().coerceAtLeast(1),
                venue = snap?.location?.venueName?.ifBlank { null } ?: pt.venue.orEmpty(),
                cityRegion = snap?.location?.shortPlaceLabel?.ifBlank { null } ?: pt.cityRegion,
                startDateLabel = pt.startDateLabel,
                endDateLabel = snap?.endDateLabel?.ifBlank { null } ?: pt.endDateLabel,
                bannerUrl = MediaUrlResolver.normalizeUrl(pt.bannerUrl) ?: MediaUrlResolver.normalizeUrl(snap?.bannerUrl),
                posterConfig = snap?.posterConfig,
                status = status,
                isDraft = status == TournamentStatus.DRAFT,
                isArchived = false,
                isCreator = isCreator,
                isManager = isStaff,
                isParticipating = playedInTournament,
                role = role,
                creatorName = pt.creatorName.ifBlank { snap?.publicOrganizerName.orEmpty() },
                organizationName = snap?.publicOrganizerOrg.orEmpty(),
                confirmedTeamsCount = pt.teamCount.toInt().coerceAtLeast(0),
                maxTeams = (snap?.maxTeams ?: pt.maxTeams.toInt()).coerceAtLeast(2),
                upcomingFixtureSummary = null,
                pendingRegistrationsCount = null,
                collectedFeesInr = null,
                outstandingFeesInr = null,
                participatingTeamName = playerMatchTeamNameByTournamentId[pt.id],
                participationStatus = if (playedInTournament) RegistrationStatus.CONFIRMED else null,
                updatedAtMillis = pt.updatedAt?.toDate()?.time ?: 0L,
                tournamentRole = staffRole,
            )
        }

        return resolvedById.values
            .filterNot { it.isArchived }
            .sortedByDescending { it.updatedAtMillis }
    }

    fun resolvePersonalMatches(
        localMatches: List<MatchOverview>,
        localTournaments: List<TournamentOverview>,
        matchPlayers: List<MatchPlayerEntity>,
        currentAuthUid: String?,
        selfPlayerProfile: PlayerProfile?,
        staleThresholdHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<PersonalMatchItem> {
        val selfPlayerId = selfPlayerProfile?.id
        val tournamentById = localTournaments.associateBy { it.entity.id }
        val playersByMatch = matchPlayers.groupBy { it.matchId }

        return localMatches.mapNotNull { overview ->
            val entity = overview.entity
            val tournament = entity.tournamentId?.let { tournamentById[it] }
            val roles = linkedSetOf<PersonalMatchRole>()

            if (entity.ownerUid == null || (currentAuthUid != null && entity.ownerUid == currentAuthUid)) {
                roles += PersonalMatchRole.CREATOR
            }
            if (currentAuthUid != null && tournament != null) {
                val org = tournament.config.organizer
                if (tournament.entity.ownerUid == currentAuthUid || currentAuthUid in org.coOrganizerUids) {
                    roles += PersonalMatchRole.MANAGER
                }
                if (currentAuthUid in org.scorerUids) {
                    roles += PersonalMatchRole.SCORER
                }
            }
            if (selfPlayerId != null) {
                val participated = playersByMatch[entity.id].orEmpty().any { it.permanentPlayerId == selfPlayerId }
                if (participated) {
                    roles += PersonalMatchRole.PARTICIPANT
                }
            }

            if (roles.isEmpty()) return@mapNotNull null

            val canScore = canUserScoreMatch(entity, localTournaments, currentAuthUid)
            val status = overview.scoreState.status
            val hasOpeningPlayers = entity.initialStrikerInnings1.isNotBlank() && entity.initialBowlerInnings1.isNotBlank()
            val hasNoDeliveries = overview.scoreState.innings1.allBallHistory.isEmpty() &&
                (overview.scoreState.innings2?.allBallHistory?.isEmpty() != false)
            val isDraft = status == MatchStatus.SCHEDULED &&
                (entity.tossWinner.isBlank() || entity.battingFirstTeam.isBlank() || !hasOpeningPlayers) &&
                hasNoDeliveries

            val isInactive = isStaleLiveMatch(
                status = status,
                lastActivityAtMillis = overview.lastDeliveryAtMillis,
                thresholdHours = staleThresholdHours,
                nowMillis = nowMillis,
            )

            PersonalMatchItem(
                overview = overview,
                tournamentName = tournament?.entity?.name,
                roles = roles,
                canScore = canScore,
                isDraft = isDraft,
                isInactive = isInactive,
                updatedAtMillis = entity.updatedAtMillis,
            )
        }.sortedByDescending { it.updatedAtMillis }
    }

    fun resolveExplorePublicMatches(
        localMatches: List<MatchOverview>,
        remotePublicMatches: List<FirestoreMatch>,
        teams: List<TeamEntity>,
        localTournaments: List<TournamentOverview>,
        publicTournaments: List<FirestoreTournament>,
        currentAuthUid: String?,
        userLatitude: Double?,
        userLongitude: Double?,
        userRegion: String,
        staleThresholdHours: Int = STALE_LIVE_MATCH_DEFAULT_HOURS,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<ExplorePublicMatchItem> {
        val teamsById = teams.associateBy { it.id }
        val teamsByNormName = teams.associateBy { normalizeKey(it.name) }
        val tournamentNamesById = buildMap {
            publicTournaments.forEach { pt -> if (pt.id.isNotBlank() && pt.name.isNotBlank()) put(pt.id, pt.name) }
            localTournaments.forEach { lt -> if (lt.entity.id.isNotBlank() && lt.entity.name.isNotBlank()) put(lt.entity.id, lt.entity.name) }
        }
        val userCoords = if (userLatitude != null && userLongitude != null) {
            userLatitude to userLongitude
        } else {
            TournamentDistanceHelper.knownCoordinatesForPlace(userRegion)
        }

        fun resolveTeam(id: String?, name: String): TeamEntity? =
            id?.takeIf { it.isNotBlank() }?.let { teamsById[it] } ?: teamsByNormName[normalizeKey(name)]

        fun resolveDistance(venue: String?): Double? {
            if (userCoords == null || venue.isNullOrBlank()) return null
            val coords = TournamentDistanceHelper.knownCoordinatesForPlace(venue) ?: return null
            return TournamentDistanceHelper.distanceKm(userCoords.first, userCoords.second, coords.first, coords.second)
        }

        val itemsById = LinkedHashMap<String, ExplorePublicMatchItem>()

        // Local matches explicitly marked PUBLIC
        localMatches
            .filter { it.entity.visibility == "PUBLIC" }
            .forEach { overview ->
                val st = overview.scoreState
                val entity = overview.entity
                val canScore = canUserScoreMatch(entity, localTournaments, currentAuthUid)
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
                val hasActivity = inn1.allBallHistory.isNotEmpty() ||
                    (inn2?.allBallHistory?.isNotEmpty() == true) ||
                    st.status != MatchStatus.SCHEDULED

                val rowA = HomeLiveTeamScore(
                    name = st.setup.teamAName,
                    shortName = teamAEntity?.shortName.orEmpty(),
                    logoUrl = teamAEntity?.logoUrl,
                    runs = if (hasActivity) teamAScore.first else null,
                    wickets = if (hasActivity) teamAScore.second else null,
                    overs = if (hasActivity) teamAScore.third else null,
                    isBatting = st.status == MatchStatus.LIVE && teamABatting,
                )
                val rowB = HomeLiveTeamScore(
                    name = st.setup.teamBName,
                    shortName = teamBEntity?.shortName.orEmpty(),
                    logoUrl = teamBEntity?.logoUrl,
                    runs = if (hasActivity) teamBScore.first else null,
                    wickets = if (hasActivity) teamBScore.second else null,
                    overs = if (hasActivity) teamBScore.third else null,
                    isBatting = st.status == MatchStatus.LIVE && !teamABatting,
                )
                val (topTeam, bottomTeam) = if (st.currentInningsNumber == 2) {
                    if (rowA.isBatting) rowB to rowA else rowA to rowB
                } else {
                    if (rowA.isBatting || st.status == MatchStatus.SCHEDULED) rowA to rowB else rowB to rowA
                }

                val crrText = if (hasActivity && (st.activeInnings.legalBalls > 0 || st.activeInnings.totalRuns > 0)) {
                    CricketScoringEngine.formatRate(st.activeInnings.currentRunRate)
                } else null
                val rrrText = if (st.status == MatchStatus.LIVE && st.currentInningsNumber == 2 && st.targetRuns > 0 && st.requiredRunRate > 0) {
                    CricketScoringEngine.formatRate(st.requiredRunRate)
                } else null
                val dist = resolveDistance(st.setup.venue)
                val tournamentName = entity.tournamentId?.let { tournamentNamesById[it] }
                val rawActive = st.status == MatchStatus.LIVE || st.status == MatchStatus.INNINGS_BREAK || st.status == MatchStatus.INTERRUPTED
                val isInactive = isStaleLiveMatch(
                    status = st.status,
                    lastActivityAtMillis = overview.lastDeliveryAtMillis,
                    thresholdHours = staleThresholdHours,
                    nowMillis = nowMillis,
                )
                val isLive = rawActive && !isInactive
                val card = HomeLiveMatchCardModel(
                    matchId = entity.id,
                    matchTitle = st.setup.title,
                    bannerUrl = null,
                    ballType = st.setup.ballType,
                    tournamentName = tournamentName,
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
                    priorityTier = 0,
                    distanceKm = dist,
                    updatedAtMillis = entity.updatedAtMillis,
                    requiredRunRateFormatted = rrrText,
                    resultSummary = st.resultSummary?.resultText?.takeIf { it.isNotBlank() },
                    isInactive = isInactive,
                )
                itemsById[entity.id] = ExplorePublicMatchItem(
                    card = card,
                    venue = st.setup.venue,
                    tournamentId = entity.tournamentId,
                    tournamentName = tournamentName,
                    scheduledTimeLabel = entity.scheduledTimeLabel,
                    isLive = isLive,
                    isInactive = isInactive,
                    isUpcoming = st.status == MatchStatus.SCHEDULED,
                    isCompleted = st.status == MatchStatus.COMPLETED || st.status == MatchStatus.ABANDONED,
                    updatedAtMillis = entity.updatedAtMillis,
                )
            }

        // Remote public matches (deduplicated)
        remotePublicMatches.forEach { fm ->
            if (fm.id in itemsById) return@forEach
            val status = MatchStatus.entries.firstOrNull { it.name == fm.status } ?: MatchStatus.LIVE
            val canScore = currentAuthUid != null && (
                fm.userId == currentAuthUid ||
                    (!fm.tournamentId.isNullOrBlank() &&
                        localTournaments.any { it.entity.id == fm.tournamentId && isAuthorizedTournamentManagerOrScorer(it, currentAuthUid) })
                )
            val teamAEntity = resolveTeam(fm.teamAId, fm.teamAName)
            val teamBEntity = resolveTeam(fm.teamBId, fm.teamBName)
            val parsedCond = fm.playingConditionsJson?.takeIf { it.isNotBlank() }?.let {
                CricHubJson.decodePlayingConditions(it)
            }?.takeIf { it.format != PlayingFormat.NOT_SPECIFIED }
                ?: PlayingConditions(format = PlayingFormat.fromCode(fm.playingFormat))

            val bpo = (fm.rules["ballsPerOver"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 6
            val parsed = HomeDashboardMapper.parseRemoteInningsSummary(fm.inningsSummary, bpo)
            val target = fm.targetRuns.toInt().coerceAtLeast(0)
            val inningsNum = if (target > 0) 2 else 1
            val totalOvers = fm.overs.toInt().coerceAtLeast(1)
            val battingName = fm.battingTeamName.ifBlank { fm.teamAName }
            val teamABatting = normalizeKey(battingName) == normalizeKey(fm.teamAName)
            val otherName = if (teamABatting) fm.teamBName else fm.teamAName

            val remoteActivityAt = fm.updatedAt?.toDate()?.time ?: fm.createdAt?.toDate()?.time ?: 0L
            val rawActive = status == MatchStatus.LIVE || status == MatchStatus.INNINGS_BREAK || status == MatchStatus.INTERRUPTED
            val isInactive = isStaleLiveMatch(
                status = status,
                lastActivityAtMillis = remoteActivityAt,
                thresholdHours = staleThresholdHours,
                nowMillis = nowMillis,
            )
            val isLive = rawActive && !isInactive
            val isUpcoming = status == MatchStatus.SCHEDULED
            val isCompleted = status == MatchStatus.COMPLETED || status == MatchStatus.ABANDONED

            val battingRow = HomeLiveTeamScore(
                name = battingName,
                shortName = (if (teamABatting) teamAEntity else teamBEntity)?.shortName.orEmpty(),
                logoUrl = (if (teamABatting) teamAEntity else teamBEntity)?.logoUrl,
                runs = parsed?.runs,
                wickets = parsed?.wickets,
                overs = parsed?.oversFormatted,
                isBatting = isLive,
            )
            val otherRow = HomeLiveTeamScore(
                name = otherName,
                shortName = (if (teamABatting) teamBEntity else teamAEntity)?.shortName.orEmpty(),
                logoUrl = (if (teamABatting) teamBEntity else teamAEntity)?.logoUrl,
                runs = if (inningsNum == 2 && target > 0) (target - 1).coerceAtLeast(0) else null,
                wickets = if (inningsNum == 2 && target > 0) 0 else null,
                overs = if (inningsNum == 2) "$totalOvers.0" else null,
                isBatting = false,
            )
            val (topTeam, bottomTeam) = if (inningsNum == 2) otherRow to battingRow else battingRow to otherRow

            val crrText = if (parsed != null && (parsed.legalBalls > 0 || parsed.runs > 0)) {
                CricketScoringEngine.formatRate(parsed.currentRunRate)
            } else null
            val runsNeeded = if (inningsNum == 2 && target > 0 && parsed != null) (target - parsed.runs).coerceAtLeast(0) else null
            val ballsRemaining = if (inningsNum == 2 && target > 0 && parsed != null) ((totalOvers * bpo) - parsed.legalBalls).coerceAtLeast(0) else null
            val rrrText = if (inningsNum == 2 && target > 0 && ballsRemaining != null && ballsRemaining > 0 && runsNeeded != null) {
                CricketScoringEngine.formatRate((runsNeeded.toDouble() * bpo.toDouble()) / ballsRemaining)
            } else null
            val remoteBallType = BallType.entries.firstOrNull { it.name == fm.ballType } ?: BallType.TENNIS_HARD
            val dist = resolveDistance(fm.venue)
            val tournamentName = fm.tournamentId?.let { tournamentNamesById[it] }
            val updatedAt = remoteActivityAt

            val card = HomeLiveMatchCardModel(
                matchId = fm.id,
                matchTitle = fm.title,
                bannerUrl = null,
                ballType = remoteBallType,
                tournamentName = tournamentName,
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
                priorityTier = if (isLive) 0 else if (isUpcoming) 1 else if (isInactive) 2 else 3,
                distanceKm = dist,
                updatedAtMillis = updatedAt,
                requiredRunRateFormatted = rrrText,
                resultSummary = fm.resultText?.takeIf { it.isNotBlank() },
                isInactive = isInactive,
            )
            itemsById[fm.id] = ExplorePublicMatchItem(
                card = card,
                venue = fm.venue.orEmpty(),
                tournamentId = fm.tournamentId,
                tournamentName = tournamentName,
                scheduledTimeLabel = "",
                isLive = isLive,
                isInactive = isInactive,
                isUpcoming = isUpcoming,
                isCompleted = isCompleted,
                updatedAtMillis = updatedAt,
            )
        }

        fun statusRank(item: ExplorePublicMatchItem): Int = when {
            item.isLive -> 0
            item.isUpcoming -> 1
            item.isInactive -> 2
            else -> 3
        }

        return itemsById.values.sortedWith(
            compareBy<ExplorePublicMatchItem> { statusRank(it) }
                .thenBy { it.card.distanceKm ?: Double.MAX_VALUE }
                .thenByDescending { it.updatedAtMillis }
        )
    }

    fun resolveExplorePublicTournaments(
        localTournaments: List<TournamentOverview>,
        publicTournaments: List<FirestoreTournament>,
        savedTournamentIds: Set<String>,
        userLatitude: Double?,
        userLongitude: Double?,
        userRegion: String,
    ): List<HomeBoundaryTournamentCardModel> {
        return HomeDashboardMapper.buildPrioritizedBoundaryTournaments(
            localTournaments = localTournaments.filter { it.entity.visibility == "PUBLIC" },
            publicTournaments = publicTournaments,
            userLatitude = userLatitude,
            userLongitude = userLongitude,
            userRegion = userRegion,
            maxCount = Int.MAX_VALUE,
        ).map { model ->
            model.copy(isBookmarked = model.id in savedTournamentIds)
        }
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
}

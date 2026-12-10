package com.crichub.app.core.notifications

import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.MatchPlayerEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.core.sync.TournamentOverview
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.scoring.MatchScoreState
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.RegistrationStatus
import com.crichub.app.domain.scoring.TournamentAwardsConfig
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentFixture
import com.crichub.app.domain.scoring.TournamentRegistration
import com.crichub.app.domain.scoring.TournamentStatus

class DomainNotificationDispatcher(
    private val notificationService: NotificationService?,
    private val localDb: CricHubDatabase,
    private val currentUidProvider: () -> String?,
) {
    suspend fun onMatchCreated(
        match: MatchEntity,
        matchPlayers: List<MatchPlayerEntity>,
    ) {
        val service = notificationService ?: return
        val vsLabel = "${match.teamAName} vs ${match.teamBName}"
        val uid = currentUidProvider()

        if (match.status == MatchStatus.SCHEDULED.name) {
            val timeOrVenue = match.scheduledTimeLabel.ifBlank { match.venue }.ifBlank { "Upcoming fixture" }
            service.emitNotification(
                eventType = NotificationEventType.MATCH_UPCOMING_REMINDER,
                titleKey = "notif_title_match_upcoming",
                titleArgs = listOf(vsLabel),
                fallbackTitle = "Upcoming match: $vsLabel",
                bodyKey = "notif_body_match_upcoming",
                bodyArgs = listOf(timeOrVenue),
                fallbackBody = "Scheduled at $timeOrVenue.",
                entityType = NotificationEntityType.MATCH,
                entityId = match.id,
                secondaryEntityId = match.tournamentId,
                destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                destinationId = match.id,
                dedupKey = "match_upcoming:${match.id}",
            )
        } else if (match.status == MatchStatus.LIVE.name) {
            val sub = match.venue.ifBlank { "${match.overs} overs" }
            service.emitNotification(
                eventType = NotificationEventType.MATCH_STARTED,
                titleKey = "notif_title_match_started",
                titleArgs = listOf(vsLabel),
                fallbackTitle = "Match started: $vsLabel",
                bodyKey = "notif_body_match_started",
                bodyArgs = listOf(sub),
                fallbackBody = "$sub live scoring is now underway.",
                entityType = NotificationEntityType.MATCH,
                entityId = match.id,
                secondaryEntityId = match.tournamentId,
                destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                destinationId = match.id,
                dedupKey = "match_started:${match.id}",
            )
        }

        // Check if current signed-in user's claimed profile is in either match squad
        if (uid != null) {
            val userProfile = localDb.playerDao().getPlayerByUserUid(uid)
            if (userProfile != null) {
                val matchingMp = matchPlayers.firstOrNull { it.permanentPlayerId == userProfile.id }
                if (matchingMp != null) {
                    service.emitNotification(
                        eventType = NotificationEventType.MATCH_UPCOMING_PARTICIPATION,
                        titleKey = "notif_title_match_participation",
                        titleArgs = listOf(vsLabel),
                        fallbackTitle = "You're in the squad: $vsLabel",
                        bodyKey = "notif_body_match_participation",
                        bodyArgs = listOf(matchingMp.teamName, vsLabel),
                        fallbackBody = "Playing for ${matchingMp.teamName} in $vsLabel.",
                        entityType = NotificationEntityType.MATCH,
                        entityId = match.id,
                        secondaryEntityId = userProfile.id,
                        destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                        destinationId = match.id,
                        dedupKey = "match_participation:${match.id}:${userProfile.id}",
                    )
                }
            }
        }
    }

    suspend fun onMatchStatusTransition(
        match: MatchEntity,
        oldStatus: String,
        newStatus: MatchStatus,
        scoreState: MatchScoreState? = null,
        matchPlayers: List<MatchPlayerEntity> = emptyList(),
    ) {
        val service = notificationService ?: return
        val vsLabel = "${match.teamAName} vs ${match.teamBName}"
        if (oldStatus != MatchStatus.LIVE.name && newStatus == MatchStatus.LIVE) {
            val sub = match.venue.ifBlank { "${match.overs} overs" }
            service.emitNotification(
                eventType = NotificationEventType.MATCH_STARTED,
                titleKey = "notif_title_match_started",
                titleArgs = listOf(vsLabel),
                fallbackTitle = "Match started: $vsLabel",
                bodyKey = "notif_body_match_started",
                bodyArgs = listOf(sub),
                fallbackBody = "$sub live scoring is now underway.",
                entityType = NotificationEntityType.MATCH,
                entityId = match.id,
                secondaryEntityId = match.tournamentId,
                destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                destinationId = match.id,
                dedupKey = "match_started:${match.id}",
            )
        } else if (oldStatus != MatchStatus.COMPLETED.name && newStatus == MatchStatus.COMPLETED && scoreState != null) {
            onMatchCompleted(match, scoreState, matchPlayers)
        }
    }

    suspend fun onMatchCompleted(
        match: MatchEntity,
        scoreState: MatchScoreState,
        matchPlayers: List<MatchPlayerEntity>,
    ) {
        val service = notificationService ?: return
        val vsLabel = "${match.teamAName} vs ${match.teamBName}"
        val resultText = scoreState.resultSummary?.resultText?.takeIf { it.isNotBlank() }
            ?: "Match completed"

        service.emitNotification(
            eventType = NotificationEventType.MATCH_RESULT_AVAILABLE,
            titleKey = "notif_title_match_result_available",
            titleArgs = listOf(vsLabel),
            fallbackTitle = "Match result: $vsLabel",
            bodyKey = "notif_body_match_result_available",
            bodyArgs = listOf(resultText),
            fallbackBody = resultText,
            entityType = NotificationEntityType.MATCH,
            entityId = match.id,
            secondaryEntityId = match.tournamentId,
            destinationType = NotificationDestinationType.MATCH_RESULT,
            destinationId = match.id,
            dedupKey = "match_result:${match.id}",
        )

        // Player of the Match alert when claimed profile or match participant wins
        val pomName = scoreState.activePlayerOfMatch?.trim().orEmpty()
        if (pomName.isNotBlank()) {
            val pomPermId = scoreState.activePlayerOfMatchPermanentId
                ?: matchPlayers.firstOrNull { it.displayName.equals(pomName, ignoreCase = true) }?.permanentPlayerId
            val pomProfile = pomPermId?.let { localDb.playerDao().getPlayerById(it) }
            val currentUid = currentUidProvider()
            val shouldNotifyUser = pomProfile?.associatedUserUid == null || pomProfile.associatedUserUid == currentUid
            if (shouldNotifyUser) {
                val destType = if (pomProfile != null && pomProfile.ownershipStatus != "MERGED") {
                    NotificationDestinationType.PLAYER_PROFILE
                } else {
                    NotificationDestinationType.MATCH_RESULT
                }
                val destId = if (destType == NotificationDestinationType.PLAYER_PROFILE) pomProfile!!.id else match.id
                service.emitNotification(
                    eventType = NotificationEventType.PLAYER_OF_THE_MATCH,
                    titleKey = "notif_title_player_of_match",
                    fallbackTitle = "Player of the Match",
                    bodyKey = "notif_body_player_of_match",
                    bodyArgs = listOf(pomName, vsLabel),
                    fallbackBody = "$pomName won Player of the Match in $vsLabel.",
                    entityType = NotificationEntityType.PLAYER,
                    entityId = destId,
                    secondaryEntityId = match.id,
                    destinationType = destType,
                    destinationId = destId,
                    dedupKey = "pom:${match.id}:$pomName",
                )
            }
        }

        // In-match batting/bowling milestones for linked profiles
        val currentUid = currentUidProvider()
        val allBatters = listOfNotNull(scoreState.innings1, scoreState.innings2).flatMap { it.batters }
        val allBowlers = listOfNotNull(scoreState.innings1, scoreState.innings2).flatMap { it.bowlers }
        for (bat in allBatters) {
            if (bat.runs < 50) continue
            val permId = bat.permanentPlayerId
                ?: matchPlayers.firstOrNull { it.id == bat.matchPlayerId }?.permanentPlayerId
                ?: continue
            val profile = localDb.playerDao().getPlayerById(permId) ?: continue
            if (profile.associatedUserUid != null && profile.associatedUserUid != currentUid) continue
            val milestoneLabel = if (bat.runs >= 100) "${bat.runs} runs (Century)" else "${bat.runs} runs (Fifty)"
            val code = if (bat.runs >= 100) "100" else "50"
            service.emitNotification(
                eventType = NotificationEventType.CAREER_MILESTONE,
                titleKey = "notif_title_career_milestone",
                titleArgs = listOf(milestoneLabel),
                fallbackTitle = "Milestone reached: $milestoneLabel",
                bodyKey = "notif_body_career_milestone",
                bodyArgs = listOf(profile.fullName, vsLabel),
                fallbackBody = "${profile.fullName} · $vsLabel",
                entityType = NotificationEntityType.PLAYER,
                entityId = profile.id,
                secondaryEntityId = match.id,
                destinationType = NotificationDestinationType.PLAYER_PROFILE,
                destinationId = profile.id,
                dedupKey = "milestone_bat_${code}:${match.id}:${profile.id}",
            )
        }
        for (bowl in allBowlers) {
            if (bowl.wickets < 3) continue
            val permId = bowl.permanentPlayerId
                ?: matchPlayers.firstOrNull { it.id == bowl.matchPlayerId }?.permanentPlayerId
                ?: continue
            val profile = localDb.playerDao().getPlayerById(permId) ?: continue
            if (profile.associatedUserUid != null && profile.associatedUserUid != currentUid) continue
            val milestoneLabel = if (bowl.wickets >= 5) "${bowl.wickets} wickets (5-for)" else "${bowl.wickets} wickets"
            val code = if (bowl.wickets >= 5) "5w" else "3w"
            service.emitNotification(
                eventType = NotificationEventType.CAREER_MILESTONE,
                titleKey = "notif_title_career_milestone",
                titleArgs = listOf(milestoneLabel),
                fallbackTitle = "Milestone reached: $milestoneLabel",
                bodyKey = "notif_body_career_milestone",
                bodyArgs = listOf(profile.fullName, vsLabel),
                fallbackBody = "${profile.fullName} · $vsLabel",
                entityType = NotificationEntityType.PLAYER,
                entityId = profile.id,
                secondaryEntityId = match.id,
                destinationType = NotificationDestinationType.PLAYER_PROFILE,
                destinationId = profile.id,
                dedupKey = "milestone_bowl_${code}:${match.id}:${profile.id}",
            )
        }
    }

    suspend fun onPlayerOfMatchOverridden(
        match: MatchEntity,
        playerName: String,
        permanentPlayerId: String?,
    ) {
        val service = notificationService ?: return
        val clean = playerName.trim()
        if (clean.isBlank()) return
        val vsLabel = "${match.teamAName} vs ${match.teamBName}"
        val profile = permanentPlayerId?.let { localDb.playerDao().getPlayerById(it) }
        val currentUid = currentUidProvider()
        if (profile?.associatedUserUid != null && profile.associatedUserUid != currentUid) return

        val destType = if (profile != null && profile.ownershipStatus != "MERGED") {
            NotificationDestinationType.PLAYER_PROFILE
        } else {
            NotificationDestinationType.MATCH_RESULT
        }
        val destId = if (destType == NotificationDestinationType.PLAYER_PROFILE) profile!!.id else match.id
        service.emitNotification(
            eventType = NotificationEventType.PLAYER_OF_THE_MATCH,
            titleKey = "notif_title_player_of_match",
            fallbackTitle = "Player of the Match",
            bodyKey = "notif_body_player_of_match",
            bodyArgs = listOf(clean, vsLabel),
            fallbackBody = "$clean won Player of the Match in $vsLabel.",
            entityType = NotificationEntityType.PLAYER,
            entityId = destId,
            secondaryEntityId = match.id,
            destinationType = destType,
            destinationId = destId,
            dedupKey = "pom:${match.id}:$clean",
        )
    }

    suspend fun onTeamMembershipAdded(
        team: TeamEntity,
        playerName: String,
        permanentPlayerId: String,
    ) {
        val service = notificationService ?: return
        val profile = localDb.playerDao().getPlayerById(permanentPlayerId)
        val currentUid = currentUidProvider()
        if (profile?.associatedUserUid != null && profile.associatedUserUid != currentUid) return

        service.emitNotification(
            eventType = NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
            titleKey = "notif_title_team_membership",
            titleArgs = listOf(team.name),
            fallbackTitle = "Squad update: ${team.name}",
            bodyKey = "notif_body_team_membership",
            bodyArgs = listOf(playerName, team.name),
            fallbackBody = "$playerName was added to ${team.name}.",
            entityType = NotificationEntityType.TEAM,
            entityId = team.id,
            secondaryEntityId = permanentPlayerId,
            destinationType = NotificationDestinationType.TEAM_DETAIL,
            destinationId = team.id,
            dedupKey = "team_member:${team.id}:$permanentPlayerId",
        )
    }

    suspend fun onPlayerLinked(
        playerName: String,
        profileId: String,
        contextLabel: String,
        matchId: String?,
    ) {
        val service = notificationService ?: return
        val profile = localDb.playerDao().getPlayerById(profileId)
        val currentUid = currentUidProvider()
        if (profile?.associatedUserUid != null && profile.associatedUserUid != currentUid) return

        service.emitNotification(
            eventType = NotificationEventType.PLAYER_PROFILE_LINKED,
            titleKey = "notif_title_player_linked",
            fallbackTitle = "Player profile linked",
            bodyKey = "notif_body_player_linked",
            bodyArgs = listOf(playerName, contextLabel),
            fallbackBody = "$playerName linked in $contextLabel.",
            entityType = NotificationEntityType.PLAYER,
            entityId = profileId,
            secondaryEntityId = matchId,
            destinationType = NotificationDestinationType.PLAYER_PROFILE,
            destinationId = profileId,
            dedupKey = "player_linked:$profileId:${matchId ?: contextLabel}",
        )
    }

    suspend fun onPlayerClaimSubmitted(
        playerId: String,
        playerName: String,
    ) {
        val service = notificationService ?: return
        service.emitNotification(
            eventType = NotificationEventType.PLAYER_CLAIM_REQUEST,
            titleKey = "notif_title_player_claim_request",
            fallbackTitle = "Profile claim submitted",
            bodyKey = "notif_body_player_claim_request",
            bodyArgs = listOf(playerName),
            fallbackBody = "Claim request recorded for $playerName.",
            entityType = NotificationEntityType.PLAYER,
            entityId = playerId,
            destinationType = NotificationDestinationType.PLAYER_PROFILE,
            destinationId = playerId,
            dedupKey = "player_claim:$playerId:${service.activeRecipientUid()}",
        )
    }

    suspend fun onTournamentSaved(
        previous: TournamentOverview?,
        updated: TournamentOverview,
    ) {
        val service = notificationService ?: return
        val t = updated.entity
        val ext = updated.config
        val isOrg = NotificationTargetingEngine.isUserOrganizerOfTournament(
            activeUid = currentUidProvider(),
            tournamentUserId = t.ownerUid,
            extConfig = ext,
        )

        // Registration opened / closed transition
        if (previous != null && previous.config.registrationOpen != ext.registrationOpen) {
            val ev = if (ext.registrationOpen) {
                NotificationEventType.TOURNAMENT_REGISTRATION_OPENED
            } else {
                NotificationEventType.TOURNAMENT_REGISTRATION_CLOSED
            }
            val titleKey = if (ext.registrationOpen) "notif_title_tournament_reg_opened" else "notif_title_tournament_reg_closed"
            val bodyKey = if (ext.registrationOpen) "notif_body_tournament_reg_opened" else "notif_body_tournament_reg_closed"
            val fallbackTitle = if (ext.registrationOpen) "Registration open: ${t.name}" else "Registration closed: ${t.name}"
            val fallbackBody = if (ext.registrationOpen) "${t.name} is now accepting team entries." else "Team registration for ${t.name} has closed."
            service.emitNotification(
                eventType = ev,
                titleKey = titleKey,
                titleArgs = listOf(t.name),
                fallbackTitle = fallbackTitle,
                bodyKey = bodyKey,
                bodyArgs = listOf(t.name),
                fallbackBody = fallbackBody,
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_TOURNAMENT else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "trn_reg_${ext.registrationOpen}:${t.id}",
            )
        }

        // Reschedule detection
        if (previous != null &&
            (previous.entity.startDateLabel != t.startDateLabel || previous.entity.endDateLabel != t.endDateLabel)
        ) {
            val newRange = listOf(t.startDateLabel, t.endDateLabel).filter { it.isNotBlank() }.joinToString(" - ")
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_RESCHEDULED,
                titleKey = "notif_title_tournament_rescheduled",
                titleArgs = listOf(t.name),
                fallbackTitle = "Tournament rescheduled: ${t.name}",
                bodyKey = "notif_body_tournament_rescheduled",
                bodyArgs = listOf(t.name, newRange.ifBlank { "Updated dates" }),
                fallbackBody = "${t.name} dates updated to $newRange.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_TOURNAMENT else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "trn_resched:${t.id}:$newRange",
            )
        }

        // Fixtures published transition
        if (previous?.config?.fixturesPublished != true && ext.fixturesPublished) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED,
                titleKey = "notif_title_tournament_fixtures_published",
                titleArgs = listOf(t.name),
                fallbackTitle = "Fixtures published: ${t.name}",
                bodyKey = "notif_body_tournament_fixtures_published",
                bodyArgs = listOf(t.name),
                fallbackBody = "Match schedule for ${t.name} is now available.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_FIXTURES else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                destinationTab = "FIXTURES",
                dedupKey = "trn_fix_pub:${t.id}",
            )
        }

        // Cancelled transition
        if (ext.cancelled && previous?.config?.cancelled != true) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_CANCELLED,
                titleKey = "notif_title_tournament_cancelled",
                titleArgs = listOf(t.name),
                fallbackTitle = "Tournament cancelled: ${t.name}",
                bodyKey = "notif_body_tournament_cancelled",
                bodyArgs = listOf(t.name),
                fallbackBody = "${t.name} has been marked cancelled by the organizer.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "trn_cancelled:${t.id}",
            )
        }

        evaluateOrganizerPendingTasksAndFees(updated, isOrg)
    }

    suspend fun onRegistrationUpdated(
        overview: TournamentOverview,
        reg: TournamentRegistration,
        previousStatus: RegistrationStatus?,
    ) {
        val service = notificationService ?: return
        val t = overview.entity
        val ext = overview.config
        val uid = currentUidProvider()
        val isOrg = NotificationTargetingEngine.isUserOrganizerOfTournament(uid, t.ownerUid, ext)

        // Notify requester/captain if this device user is linked to the registration or submitted it locally
        val isParticipantRelevant = (uid != null && reg.captainUid == uid) || isOrg
        if (isParticipantRelevant && reg.status != previousStatus) {
            when (reg.status) {
                RegistrationStatus.CONFIRMED -> service.emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_CONFIRMED,
                    titleKey = "notif_title_tournament_team_confirmed",
                    titleArgs = listOf(reg.teamName),
                    fallbackTitle = "Team confirmed: ${reg.teamName}",
                    bodyKey = "notif_body_tournament_team_confirmed",
                    bodyArgs = listOf(reg.teamName, t.name),
                    fallbackBody = "${reg.teamName} is confirmed for ${t.name}.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = t.id,
                    secondaryEntityId = reg.id,
                    destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_TEAMS else NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = t.id,
                    destinationTab = "TEAMS",
                    dedupKey = "reg_status:${t.id}:${reg.id}:CONFIRMED",
                )
                RegistrationStatus.REJECTED -> service.emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_REJECTED,
                    titleKey = "notif_title_tournament_team_rejected",
                    titleArgs = listOf(reg.teamName),
                    fallbackTitle = "Entry declined: ${reg.teamName}",
                    bodyKey = "notif_body_tournament_team_rejected",
                    bodyArgs = listOf(reg.teamName, t.name),
                    fallbackBody = "${reg.teamName} could not be added to ${t.name}.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = t.id,
                    secondaryEntityId = reg.id,
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = t.id,
                    dedupKey = "reg_status:${t.id}:${reg.id}:REJECTED",
                )
                RegistrationStatus.WAITLISTED -> service.emitNotification(
                    eventType = NotificationEventType.TOURNAMENT_TEAM_WAITLISTED,
                    titleKey = "notif_title_tournament_team_waitlisted",
                    titleArgs = listOf(reg.teamName),
                    fallbackTitle = "Added to waitlist: ${reg.teamName}",
                    bodyKey = "notif_body_tournament_team_waitlisted",
                    bodyArgs = listOf(reg.teamName, t.name),
                    fallbackBody = "${reg.teamName} is on the waitlist for ${t.name}.",
                    entityType = NotificationEntityType.TOURNAMENT,
                    entityId = t.id,
                    secondaryEntityId = reg.id,
                    destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_TEAMS else NotificationDestinationType.PUBLIC_TOURNAMENT,
                    destinationId = t.id,
                    destinationTab = "TEAMS",
                    dedupKey = "reg_status:${t.id}:${reg.id}:WAITLISTED",
                )
                else -> {}
            }
        }

        // Capacity / slots remaining alerts
        val confirmedCount = ext.registrations.count { it.status == RegistrationStatus.CONFIRMED }
        val maxTeams = ext.maxTeams
        val slotsLeft = (maxTeams - confirmedCount).coerceAtLeast(0)
        if (confirmedCount >= maxTeams && isOrg) {
            service.emitNotification(
                eventType = NotificationEventType.ORGANIZER_CAPACITY_REACHED,
                titleKey = "notif_title_organizer_capacity_reached",
                titleArgs = listOf(t.name),
                fallbackTitle = "Registration full: ${t.name}",
                bodyKey = "notif_body_organizer_capacity_reached",
                bodyArgs = listOf(t.name),
                fallbackBody = "${t.name} has reached its maximum team capacity.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = NotificationDestinationType.ORGANIZER_TEAMS,
                destinationId = t.id,
                destinationTab = "TEAMS",
                dedupKey = "org_capacity:${t.id}",
                organizerAuthorizedCheck = true,
            )
        } else if (maxTeams >= 4 && slotsLeft in 1..2 && ext.registrationOpen && !isOrg) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_SLOTS_NEARLY_FULL,
                titleKey = "notif_title_tournament_slots_low",
                titleArgs = listOf(t.name),
                fallbackTitle = "Few slots left: ${t.name}",
                bodyKey = "notif_body_tournament_slots_low",
                bodyArgs = listOf(slotsLeft.toString(), t.name),
                fallbackBody = "Only $slotsLeft team slots remain in ${t.name}.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "slots_low:${t.id}:$slotsLeft",
            )
        }

        evaluateOrganizerPendingTasksAndFees(overview, isOrg)
    }

    suspend fun onLocalParticipationRequestSubmitted(
        tournamentId: String,
        tournamentName: String,
        teamName: String,
        requestId: String,
        tournamentOwnerUid: String?,
        ext: TournamentExtendedConfig,
    ) {
        val service = notificationService ?: return
        val isOrg = NotificationTargetingEngine.isUserOrganizerOfTournament(
            activeUid = currentUidProvider(),
            tournamentUserId = tournamentOwnerUid,
            extConfig = ext,
        )
        if (!isOrg) return

        service.emitNotification(
            eventType = NotificationEventType.ORGANIZER_NEW_PARTICIPATION_REQUEST,
            titleKey = "notif_title_tournament_request_received",
            titleArgs = listOf(teamName),
            fallbackTitle = "New entry request: $teamName",
            bodyKey = "notif_body_tournament_request_received",
            bodyArgs = listOf(teamName, tournamentName),
            fallbackBody = "$teamName requested to join $tournamentName.",
            entityType = NotificationEntityType.TOURNAMENT,
            entityId = tournamentId,
            secondaryEntityId = requestId,
            destinationType = NotificationDestinationType.ORGANIZER_TEAMS,
            destinationId = tournamentId,
            destinationTab = "TEAMS",
            dedupKey = "org_request:${tournamentId}:$requestId",
            organizerAuthorizedCheck = true,
        )
    }

    suspend fun onFixturesUpdated(
        overview: TournamentOverview,
        previousFixtures: List<TournamentFixture>,
        newlyPublished: Boolean,
    ) {
        val service = notificationService ?: return
        val t = overview.entity
        val isOrg = NotificationTargetingEngine.isUserOrganizerOfTournament(
            activeUid = currentUidProvider(),
            tournamentUserId = t.ownerUid,
            extConfig = overview.config,
        )
        if (newlyPublished) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED,
                titleKey = "notif_title_tournament_fixtures_published",
                titleArgs = listOf(t.name),
                fallbackTitle = "Fixtures published: ${t.name}",
                bodyKey = "notif_body_tournament_fixtures_published",
                bodyArgs = listOf(t.name),
                fallbackBody = "Match schedule for ${t.name} is now available.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_FIXTURES else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                destinationTab = "FIXTURES",
                dedupKey = "trn_fix_pub:${t.id}",
            )
            return
        }

        if (overview.config.fixturesPublished && previousFixtures != overview.fixtures) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_FIXTURES_UPDATED,
                titleKey = "notif_title_tournament_fixtures_updated",
                titleArgs = listOf(t.name),
                fallbackTitle = "Fixtures updated: ${t.name}",
                bodyKey = "notif_body_tournament_fixtures_updated",
                bodyArgs = listOf(t.name),
                fallbackBody = "Check the updated match schedule for ${t.name}.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_FIXTURES else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                destinationTab = "FIXTURES",
                dedupKey = "trn_fix_upd:${t.id}:${overview.fixtures.hashCode()}",
            )
        }

        // Check for individual linked match schedule/venue changes
        val prevById = previousFixtures.associateBy { it.id }
        for (fx in overview.fixtures) {
            val prev = prevById[fx.id] ?: continue
            val scheduleChanged = prev.dateLabel != fx.dateLabel ||
                prev.timeSlotLabel != fx.timeSlotLabel ||
                prev.venue != fx.venue
            val linkedMatchId = fx.linkedMatchId ?: continue
            if (scheduleChanged) {
                val vsLabel = "${fx.teamAName} vs ${fx.teamBName}"
                val newSchedule = listOf(fx.dateLabel, fx.timeSlotLabel, fx.venue)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                service.emitNotification(
                    eventType = NotificationEventType.MATCH_SCHEDULE_CHANGED,
                    titleKey = "notif_title_match_schedule_changed",
                    titleArgs = listOf(vsLabel),
                    fallbackTitle = "Schedule updated: $vsLabel",
                    bodyKey = "notif_body_match_schedule_changed",
                    bodyArgs = listOf(newSchedule.ifBlank { "Updated schedule" }),
                    fallbackBody = "Updated fixture time/ground: $newSchedule.",
                    entityType = NotificationEntityType.MATCH,
                    entityId = linkedMatchId,
                    secondaryEntityId = t.id,
                    destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                    destinationId = linkedMatchId,
                    dedupKey = "match_sched:${linkedMatchId}:$newSchedule",
                )
            }
        }
    }

    suspend fun onTournamentAwardsAndCompleted(
        overview: TournamentOverview,
        awards: TournamentAwardsConfig,
        markCompleted: Boolean,
    ) {
        val service = notificationService ?: return
        val t = overview.entity
        val isOrg = NotificationTargetingEngine.isUserOrganizerOfTournament(
            activeUid = currentUidProvider(),
            tournamentUserId = t.ownerUid,
            extConfig = overview.config,
        )
        if (markCompleted) {
            val champ = awards.championTeam.orEmpty().ifBlank { "Completed" }
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_COMPLETED,
                titleKey = "notif_title_tournament_completed",
                titleArgs = listOf(t.name),
                fallbackTitle = "Tournament completed: ${t.name}",
                bodyKey = "notif_body_tournament_completed",
                bodyArgs = listOf(t.name, champ),
                fallbackBody = "${t.name} finished. Champions: $champ.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = if (isOrg) NotificationDestinationType.ORGANIZER_TOURNAMENT else NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "trn_completed:${t.id}",
            )
        }

        val awardEntries = listOfNotNull(
            awards.mvpPlayerName?.takeIf { it.isNotBlank() }?.let { "Player of the Tournament: $it" },
            awards.bestBatterName?.takeIf { it.isNotBlank() }?.let { "Best Batter: $it" },
            awards.bestBowlerName?.takeIf { it.isNotBlank() }?.let { "Best Bowler: $it" },
        )
        for (entry in awardEntries) {
            service.emitNotification(
                eventType = NotificationEventType.TOURNAMENT_AWARD,
                titleKey = "notif_title_tournament_award",
                titleArgs = listOf(entry),
                fallbackTitle = "Tournament award: $entry",
                bodyKey = "notif_body_tournament_award",
                bodyArgs = listOf(entry, t.name),
                fallbackBody = "$entry in ${t.name}.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = t.id,
                dedupKey = "trn_award:${t.id}:$entry",
            )
        }
    }

    private suspend fun evaluateOrganizerPendingTasksAndFees(
        overview: TournamentOverview,
        isOrg: Boolean,
    ) {
        if (!isOrg) return
        val service = notificationService ?: return
        val t = overview.entity
        if (overview.config.archived || overview.config.cancelled || overview.status == TournamentStatus.DRAFT) return

        val dueTotal = overview.financialSummary.outstandingEntryFeesInr
        val dueTeamsCount = overview.financialSummary.teamBreakdowns.count { it.outstandingInr > 0 }
        if (dueTotal > 0 && dueTeamsCount > 0 && overview.status == TournamentStatus.ONGOING) {
            service.emitNotification(
                eventType = NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
                titleKey = "notif_title_organizer_fee_reminder",
                titleArgs = listOf(t.name),
                fallbackTitle = "Entry fee due: ${t.name}",
                bodyKey = "notif_body_organizer_fee_reminder",
                bodyArgs = listOf("₹$dueTotal ($dueTeamsCount teams)", t.name),
                fallbackBody = "₹$dueTotal pending from teams in ${t.name}.",
                entityType = NotificationEntityType.FINANCE,
                entityId = t.id,
                destinationType = NotificationDestinationType.ORGANIZER_FINANCE,
                destinationId = t.id,
                destinationTab = "FINANCE",
                dedupKey = "org_fee_due:${t.id}:$dueTotal",
                organizerAuthorizedCheck = true,
            )
        }

        val confirmedCount = overview.registrations.count { it.status == RegistrationStatus.CONFIRMED }
        if (confirmedCount >= 2 && overview.fixtures.isEmpty() && !overview.config.fixturesPublished) {
            service.emitNotification(
                eventType = NotificationEventType.ORGANIZER_PENDING_TASKS,
                titleKey = "notif_title_organizer_pending_tasks",
                titleArgs = listOf(t.name),
                fallbackTitle = "Pending organizer tasks: ${t.name}",
                bodyKey = "notif_body_organizer_pending_tasks",
                bodyArgs = listOf("$confirmedCount teams confirmed — generate & publish fixtures."),
                fallbackBody = "$confirmedCount teams confirmed — generate & publish fixtures.",
                entityType = NotificationEntityType.TOURNAMENT,
                entityId = t.id,
                destinationType = NotificationDestinationType.ORGANIZER_FIXTURES,
                destinationId = t.id,
                destinationTab = "FIXTURES",
                dedupKey = "org_task_fixtures:${t.id}:$confirmedCount",
                organizerAuthorizedCheck = true,
            )
        }
    }
}

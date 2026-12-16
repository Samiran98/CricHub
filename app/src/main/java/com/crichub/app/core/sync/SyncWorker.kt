package com.crichub.app.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.crichub.app.CricHubApplication
import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.common.CloudinaryMediaRepository
import com.crichub.app.core.common.MediaUrlResolver
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.LocalSyncState
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.notifications.NotificationService
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.CricketScoringEngine
import com.crichub.app.domain.scoring.DeliveryEvent
import com.crichub.app.domain.scoring.ExtraType
import com.crichub.app.domain.scoring.MatchRules
import com.crichub.app.domain.scoring.MatchSetup
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.MatchType
import com.crichub.app.domain.scoring.WicketKind
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val db = CricHubDatabase.getInstance(applicationContext)
        val firestoreRepo = CricHubFirestoreRepository(applicationContext)
        val mediaRepo = CloudinaryMediaRepository(applicationContext)
        val notificationService = (applicationContext as? CricHubApplication)?.container?.notificationService
            ?: NotificationService(
                context = applicationContext,
                localDb = db,
                preferences = AppPreferencesRepository(applicationContext),
                firestoreRepo = firestoreRepo,
            )
        val pendingDao = db.pendingSyncDao()
        val matchDao = db.matchDao()
        val deliveryDao = db.deliveryDao()
        val matchPlayerDao = db.matchPlayerDao()
        val teamDao = db.teamDao()
        val tournamentDao = db.tournamentDao()
        val playerDao = db.playerDao()
        val membershipDao = db.teamMembershipDao()
        val claimDao = db.playerClaimDao()
        val mergeDao = db.playerMergeDao()
        val posterDao = db.tournamentPosterDao()

        val priority = mapOf(
            "PLAYER" to 0,
            "TEAM" to 0,
            "MEMBERSHIP" to 1,
            "TOURNAMENT" to 1,
            "DELETE_TOURNAMENT" to 1,
            "TOURNAMENT_POSTER" to 2,
            "DELETE_TOURNAMENT_POSTER" to 2,
            "MATCH" to 2,
            "DELETE_MATCH" to 2,
            "DELIVERY" to 3,
            "PLAYER_CLAIM" to 4,
            "PLAYER_MERGE" to 4,
        )
        val ops = pendingDao.getAllPending().sortedWith(
            compareBy<com.crichub.app.core.database.PendingSyncOpEntity> { priority[it.entityType] ?: 9 }
                .thenBy { it.createdAtMillis }
        )

        var anyFailure = false
        for (op in ops) {
            val res: kotlin.Result<Unit> = when (op.entityType) {
                "MATCH" -> {
                    val entity = matchDao.getMatchById(op.entityId)
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        syncMatchInternal(
                            entity = entity,
                            uid = uid,
                            matchDao = matchDao,
                            deliveryDao = deliveryDao,
                            matchPlayerDao = matchPlayerDao,
                            pendingDao = pendingDao,
                            mediaRepo = mediaRepo,
                            firestoreRepo = firestoreRepo,
                        )
                    }
                }
                "DELIVERY" -> {
                    val entity = deliveryDao.getDeliveryById(op.entityId)
                    val match = entity?.let { matchDao.getMatchById(it.matchId) }
                    if (entity == null || match == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        // Ensure parent match document is synced to Firestore before attempting to write deliveries
                        val matchSyncRes = if (match.syncState != LocalSyncState.SYNCED.name) {
                            syncMatchInternal(
                                entity = match,
                                uid = uid,
                                matchDao = matchDao,
                                deliveryDao = deliveryDao,
                                matchPlayerDao = matchPlayerDao,
                                pendingDao = pendingDao,
                                mediaRepo = mediaRepo,
                                firestoreRepo = firestoreRepo,
                            )
                        } else {
                            kotlin.Result.success(Unit)
                        }

                        if (matchSyncRes.isFailure) {
                            matchSyncRes
                        } else {
                            syncDeliveryInternal(
                                entity = entity,
                                match = match,
                                firestoreRepo = firestoreRepo,
                                deliveryDao = deliveryDao,
                            )
                        }
                    }
                }
                "TEAM" -> {
                    val entity = teamDao.getTeamById(op.entityId)
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        val players = CricHubJson.decodePlayers(entity.playersJson).map { it.name }
                        val promotedLogo = if (MediaUrlResolver.isLocalUri(entity.logoUrl)) {
                            mediaRepo.promoteLocalUriToCloudIfPossible(entity.logoUrl, folder = "crichub/teams")
                        } else null
                        val effectiveTeam = if (!promotedLogo.isNullOrBlank()) {
                            entity.copy(logoUrl = promotedLogo).also { teamDao.upsertTeam(it) }
                        } else entity
                        firestoreRepo.upsertTeam(
                            teamId = effectiveTeam.id,
                            name = effectiveTeam.name,
                            shortName = effectiveTeam.shortName,
                            city = effectiveTeam.city,
                            captainName = effectiveTeam.captainName,
                            logoUrl = MediaUrlResolver.normalizeUrl(effectiveTeam.logoUrl)
                                ?.takeUnless { MediaUrlResolver.isLocalUri(it) },
                            playerNames = players,
                        ).also { result ->
                            if (result.isSuccess) {
                                teamDao.updateSyncState(entity.id, LocalSyncState.SYNCED.name, uid)
                            }
                        }
                    }
                }
                "TOURNAMENT" -> {
                    val entity = tournamentDao.getTournamentById(op.entityId)
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        val teams = CricHubJson.decodeStringList(entity.teamsJson)
                        val ext = CricHubJson.decodeTournamentExtendedConfig(entity.extendedConfigJson)
                        val fixtures = CricHubJson.decodeTournamentFixtures(entity.fixturesJson)
                        val publicFixtures = if (ext.fixturesPublished) {
                            fixtures.map { fx ->
                                fx.copy(linkedMatchId = fx.linkedMatchId)
                            }
                        } else {
                            emptyList()
                        }
                        val resolvedPlayingFormat = ext.playingFormat.takeIf {
                            it != com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED
                        } ?: ext.playingConditions.format.takeIf {
                            it != com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED
                        } ?: com.crichub.app.domain.scoring.PlayingFormat.fromCode(entity.playingFormat)
                        val resolvedPlayingConditions = if (
                            ext.playingConditions.format == com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED &&
                            resolvedPlayingFormat != com.crichub.app.domain.scoring.PlayingFormat.NOT_SPECIFIED
                        ) {
                            ext.playingConditions.copy(format = resolvedPlayingFormat)
                        } else {
                            ext.playingConditions
                        }
                        val promotedTournamentBanner = if (MediaUrlResolver.isLocalUri(entity.bannerUrl)) {
                            mediaRepo.promoteLocalUriToCloudIfPossible(entity.bannerUrl, folder = "crichub/tournaments")
                        } else null
                        val effectiveTournament = if (!promotedTournamentBanner.isNullOrBlank()) {
                            entity.copy(bannerUrl = promotedTournamentBanner).also { tournamentDao.upsertTournament(it) }
                        } else entity
                        val cloudBannerUrl = MediaUrlResolver.normalizeUrl(effectiveTournament.bannerUrl)
                            ?.takeUnless { MediaUrlResolver.isLocalUri(it) }
                        val resolvedCreatorName = effectiveTournament.creatorName.ifBlank {
                            ext.organizer.contactName
                        }
                        val publicSnapshot = com.crichub.app.domain.scoring.PublicTournamentSnapshot(
                            category = ext.category,
                            description = ext.description,
                            endDateLabel = entity.endDateLabel.ifBlank { ext.endDateLabel },
                            logoUrl = ext.logoUrl,
                            bannerUrl = cloudBannerUrl,
                            maxTeams = ext.maxTeams,
                            playersPerTeam = ext.playersPerTeam,
                            advanceRequired = ext.advanceRequired,
                            requiredAdvanceInr = ext.requiredAdvanceInr,
                            registrationDeadlineLabel = ext.registrationDeadlineLabel,
                            waitlistEnabled = ext.waitlistEnabled,
                            squadPolicy = ext.squadPolicy,
                            matchRules = ext.matchRules,
                            customRules = ext.customRules,
                            location = ext.location,
                            prizes = ext.prizes,
                            publicOrganizerName = if (ext.organizer.publicShowName) ext.organizer.contactName else "",
                            publicOrganizerOrg = ext.organizer.organizationName,
                            publicOrganizerPhone = if (ext.organizer.publicShowPhone) ext.organizer.primaryMobile else null,
                            publicOrganizerWhatsapp = if (ext.organizer.publicShowWhatsapp) {
                                ext.organizer.whatsappNumber.ifBlank { ext.organizer.primaryMobile }
                            } else null,
                            posterConfig = ext.posterConfig,
                            awards = ext.awards,
                            playingFormat = resolvedPlayingFormat,
                            playingConditions = resolvedPlayingConditions,
                            fixturesPublished = ext.fixturesPublished,
                            registrationOpen = ext.registrationOpen,
                            fixtures = publicFixtures,
                            announcements = ext.announcements,
                            coOrganizerUids = ext.organizer.coOrganizerUids,
                            scorerUids = ext.organizer.scorerUids,
                            creatorName = resolvedCreatorName,
                            fixtureSetupMode = ext.fixtureSetupMode,
                            scheduleConfig = ext.scheduleConfig,
                            organizerMembers = ext.organizerMembers,
                            fixtureConfig = ext.fixtureConfig,
                            reentryEvents = ext.reentryEvents,
                        )
                        val publicJson = CricHubJson.json.encodeToString(publicSnapshot)
                        val pubRes = firestoreRepo.upsertTournament(
                            tournamentId = effectiveTournament.id,
                            name = effectiveTournament.name,
                            format = effectiveTournament.format,
                            ballType = effectiveTournament.ballType,
                            oversPerMatch = effectiveTournament.oversPerMatch,
                            cityRegion = effectiveTournament.cityRegion,
                            venue = effectiveTournament.venue,
                            startDateLabel = effectiveTournament.startDateLabel,
                            endDateLabel = effectiveTournament.endDateLabel.ifBlank { ext.endDateLabel },
                            category = effectiveTournament.category,
                            entryFeeInr = effectiveTournament.entryFeeInr,
                            prizePoolInr = effectiveTournament.prizePoolInr,
                            maxTeams = ext.maxTeams,
                            playersPerTeam = ext.playersPerTeam,
                            registrationOpen = ext.registrationOpen,
                            fixturesPublished = ext.fixturesPublished,
                            bannerUrl = MediaUrlResolver.normalizeUrl(effectiveTournament.bannerUrl)
                                ?.takeUnless { MediaUrlResolver.isLocalUri(it) },
                            status = effectiveTournament.status,
                            visibility = if (entity.isDraft || entity.status == "DRAFT") "PRIVATE" else entity.visibility,
                            teamNames = teams,
                            rulesSummary = entity.rulesSummary,
                            publicConfigJson = publicJson,
                            playingFormat = resolvedPlayingFormat.code,
                            playingConditionsJson = CricHubJson.encodePlayingConditions(resolvedPlayingConditions),
                            creatorName = resolvedCreatorName,
                            coOrganizerUids = ext.organizer.coOrganizerUids,
                            scorerUids = ext.organizer.scorerUids,
                        )
                        if (pubRes.isSuccess) {
                            val isOwnerOrCoOrg = entity.ownerUid.isNullOrBlank() ||
                                entity.ownerUid == uid ||
                                uid in ext.organizer.coOrganizerUids
                            if (isOwnerOrCoOrg) {
                                val privateSnapshot = com.crichub.app.domain.scoring.PrivateTournamentLedgerSnapshot(
                                    registrations = ext.registrations,
                                    transactions = ext.transactions,
                                    organizer = ext.organizer,
                                    attendanceRecords = ext.attendanceRecords,
                                    fixtureAuditLog = ext.fixtureAuditLog,
                                )
                                firestoreRepo.upsertTournamentOrganizerLedger(
                                    tournamentId = entity.id,
                                    ledgerJson = CricHubJson.json.encodeToString(privateSnapshot),
                                )
                            }
                            tournamentDao.updateSyncState(entity.id, LocalSyncState.SYNCED.name, entity.ownerUid ?: uid)
                        }
                        pubRes
                    }
                }
                "DELETE_TOURNAMENT" -> {
                    firestoreRepo.deleteTournamentCascade(op.entityId)
                }
                "DELETE_MATCH" -> {
                    firestoreRepo.deleteMatchCascade(op.entityId)
                }
                "PLAYER" -> {
                    val entity = playerDao.getPlayerById(op.entityId)
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        firestoreRepo.upsertPlayerProfile(
                            playerId = entity.id,
                            publicPlayerId = entity.publicPlayerId,
                            fullName = entity.fullName,
                            nickname = entity.nickname,
                            photoUrl = entity.photoUrl,
                            city = entity.city,
                            district = entity.district,
                            state = entity.state,
                            country = entity.country,
                            playingRole = entity.playingRole,
                            battingStyle = entity.battingStyle,
                            bowlingArm = entity.bowlingArm,
                            bowlingStyle = entity.bowlingStyle,
                            preferredFormat = entity.preferredFormat,
                            preferredBallType = entity.preferredBallType,
                            ownershipStatus = entity.ownershipStatus,
                            associatedUserUid = entity.associatedUserUid,
                            verifiedMobile = entity.verifiedMobile,
                            verifiedEmail = entity.verifiedEmail,
                            dateOfBirth = entity.dateOfBirth,
                        ).also { result ->
                            if (result.isSuccess) {
                                playerDao.upsertPlayer(entity.copy(syncState = LocalSyncState.SYNCED.name))
                            }
                        }
                    }
                }
                "MEMBERSHIP" -> {
                    val memberships = op.parentId?.let { membershipDao.getMembershipsForTeam(it) }.orEmpty()
                    val entity = memberships.firstOrNull { it.id == op.entityId }
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        firestoreRepo.upsertTeamMembership(
                            membershipId = entity.id,
                            teamId = entity.teamId,
                            playerId = entity.playerId,
                            teamRole = entity.teamRole,
                            status = entity.status,
                            joinedDateMillis = entity.joinedDateMillis,
                            leftDateMillis = entity.leftDateMillis,
                        )
                    }
                }
                "PLAYER_CLAIM" -> {
                    val claim = claimDao.getClaimById(op.entityId)
                    if (claim == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        firestoreRepo.submitClaimRequest(
                            claimId = claim.id,
                            playerId = claim.playerId,
                            requesterUserUid = claim.requesterUserUid,
                            requesterContact = claim.requesterContact,
                            status = claim.status,
                        )
                    }
                }
                "PLAYER_MERGE" -> {
                    val merge = mergeDao.getMergeById(op.entityId)
                    if (merge == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        firestoreRepo.submitMergeRequest(
                            mergeId = merge.id,
                            canonicalPlayerId = merge.canonicalPlayerId,
                            duplicatePlayerId = merge.duplicatePlayerId,
                            requesterUserUid = merge.requesterUserUid,
                            status = merge.status,
                        )
                    }
                }
                "TOURNAMENT_POSTER" -> {
                    val entity = posterDao.getPosterById(op.entityId)
                    if (entity == null) {
                        kotlin.Result.success(Unit)
                    } else {
                        val promoted = if (MediaUrlResolver.isLocalUri(entity.imageUrl)) {
                            mediaRepo.promotePosterLocalFileToCloudIfPossible(
                                rawUrl = entity.imageUrl,
                                localFilePath = entity.localFilePath,
                            )
                        } else null
                        val effective = if (promoted != null) {
                            entity.copy(
                                imageUrl = promoted.first,
                                cloudinaryPublicId = promoted.second ?: entity.cloudinaryPublicId,
                            ).also { posterDao.upsertPoster(it) }
                        } else entity
                        if (MediaUrlResolver.isLocalUri(effective.imageUrl)) {
                            kotlin.Result.failure(IllegalStateException("Poster cloud upload pending"))
                        } else {
                            firestoreRepo.upsertTournamentPoster(
                                com.crichub.app.core.network.FirestoreTournamentPoster(
                                    id = effective.id,
                                    userId = uid,
                                    tournamentId = effective.tournamentId,
                                    imageUrl = effective.imageUrl,
                                    cloudinaryPublicId = effective.cloudinaryPublicId,
                                    aiProvider = effective.aiProvider,
                                    aiModel = effective.aiModel,
                                    designStyle = effective.designStyle,
                                    language = effective.language,
                                    aspectRatio = effective.aspectRatio,
                                    tournamentDataRevision = effective.tournamentDataRevision,
                                    verificationStatus = effective.verificationStatus,
                                    verificationSummaryJson = effective.verificationSummaryJson.takeIf { it.isNotBlank() },
                                    approved = effective.approved,
                                    customPromptNote = effective.customPromptNote.takeIf { it.isNotBlank() },
                                    createdBy = effective.createdBy.ifBlank { uid },
                                    createdAtMillis = effective.createdAtMillis,
                                )
                            ).also { result ->
                                if (result.isSuccess) {
                                    posterDao.upsertPoster(effective.copy(syncState = LocalSyncState.SYNCED.name))
                                }
                            }
                        }
                    }
                }
                "DELETE_TOURNAMENT_POSTER" -> {
                    val tournamentId = op.parentId
                    if (tournamentId.isNullOrBlank()) {
                        kotlin.Result.success(Unit)
                    } else {
                        firestoreRepo.deleteTournamentPoster(tournamentId, op.entityId)
                    }
                }
                else -> kotlin.Result.success(Unit)
            }

            if (res.isSuccess) {
                pendingDao.deleteById(op.id)
                val wasOfflineQueuedOrRetried = op.retryCount > 0 ||
                    (System.currentTimeMillis() - op.createdAtMillis) >= 20_000L
                if (wasOfflineQueuedOrRetried && op.entityType in setOf("MATCH", "TOURNAMENT")) {
                    val label = when (op.entityType) {
                        "MATCH" -> matchDao.getMatchById(op.entityId)?.title ?: "Offline match"
                        "TOURNAMENT" -> tournamentDao.getTournamentById(op.entityId)?.name ?: "Offline tournament"
                        else -> op.entityType
                    }
                    runCatching {
                        notificationService.emitNotification(
                            eventType = NotificationEventType.SYSTEM_SYNC_SUCCESS,
                            titleKey = "notif_title_sync_success",
                            fallbackTitle = "Offline data synced",
                            bodyKey = "notif_body_sync_success",
                            bodyArgs = listOf(label),
                            fallbackBody = "$label uploaded to the cloud.",
                            entityType = NotificationEntityType.SYNC,
                            entityId = op.entityId,
                            secondaryEntityId = op.entityType,
                            destinationType = if (op.entityType == "MATCH") {
                                NotificationDestinationType.MATCH_LIVE_OR_DETAIL
                            } else {
                                NotificationDestinationType.ORGANIZER_TOURNAMENT
                            },
                            destinationId = op.entityId,
                            dedupKey = "sync_ok:${op.entityType}:${op.entityId}:${op.createdAtMillis}",
                            recipientUid = uid,
                        )
                    }
                }
            } else {
                val err = res.exceptionOrNull()
                val isPermDenied = err is com.google.firebase.firestore.FirebaseFirestoreException &&
                    err.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                val isIdentityOp = op.entityType in setOf("PLAYER", "MEMBERSHIP", "PLAYER_CLAIM", "PLAYER_MERGE")
                if (isPermDenied && isIdentityOp && op.retryCount >= 2) {
                    // Remote Firestore rules may not yet permit auxiliary identity collections; stop infinite retry loop
                    pendingDao.deleteById(op.id)
                } else {
                    anyFailure = true
                    pendingDao.recordFailure(op.id, err?.message)
                    val isImportantFailure = op.retryCount >= 1 || isPermDenied
                    if (isImportantFailure && op.entityType in setOf("MATCH", "TOURNAMENT", "TEAM", "DELIVERY")) {
                        val label = when (op.entityType) {
                            "MATCH" -> matchDao.getMatchById(op.entityId)?.title ?: "Match"
                            "TOURNAMENT" -> tournamentDao.getTournamentById(op.entityId)?.name ?: "Tournament"
                            "TEAM" -> teamDao.getTeamById(op.entityId)?.name ?: "Team"
                            else -> "Scorecard update"
                        }
                        val reason = err?.localizedMessage?.take(80)?.ifBlank { null } ?: "Network or permission error"
                        runCatching {
                            notificationService.emitNotification(
                                eventType = NotificationEventType.SYSTEM_SYNC_FAILURE,
                                titleKey = "notif_title_sync_failure",
                                fallbackTitle = "Sync attention needed",
                                bodyKey = "notif_body_sync_failure",
                                bodyArgs = listOf(label, reason),
                                fallbackBody = "$label failed to sync ($reason). Tap to retry.",
                                entityType = NotificationEntityType.SYNC,
                                entityId = op.entityId,
                                secondaryEntityId = op.entityType,
                                destinationType = NotificationDestinationType.SYNC_RECOVERY,
                                destinationId = op.entityId,
                                dedupKey = "sync_fail:${op.entityType}:${op.entityId}",
                                recipientUid = uid,
                            )
                        }
                    }
                }
            }
        }

        return if (anyFailure) Result.retry() else Result.success()
    }

    private suspend fun syncMatchInternal(
        entity: com.crichub.app.core.database.MatchEntity,
        uid: String,
        matchDao: com.crichub.app.core.database.MatchDao,
        deliveryDao: com.crichub.app.core.database.DeliveryDao,
        matchPlayerDao: com.crichub.app.core.database.MatchPlayerDao,
        pendingDao: com.crichub.app.core.database.PendingSyncDao,
        mediaRepo: CloudinaryMediaRepository,
        firestoreRepo: CricHubFirestoreRepository,
    ): kotlin.Result<Unit> {
        val deliveries = deliveryDao.getDeliveriesForMatch(entity.id).map { it.toDomain() }
        val matchPlayers = matchPlayerDao.getPlayersForMatch(entity.id)
        val participantDirectory = matchPlayers.associate { mp ->
            mp.id to com.crichub.app.domain.scoring.MatchParticipantInfo(
                matchPlayerId = mp.id,
                displayName = mp.displayName,
                teamName = mp.teamName,
                teamId = mp.teamId,
                teamPlayerId = mp.teamPlayerId,
                permanentPlayerId = mp.permanentPlayerId,
                originType = com.crichub.app.domain.scoring.PlayerOriginType.entries.firstOrNull {
                    it.name == mp.originType
                } ?: com.crichub.app.domain.scoring.PlayerOriginType.TEMPORARY,
            )
        }
        val baseSetup = entity.toMatchSetup()
        val setup = if (matchPlayers.isNotEmpty()) {
            baseSetup.copy(
                teamAPlayers = matchPlayers.filter { it.teamName == entity.teamAName }.map { mp ->
                    com.crichub.app.domain.scoring.TeamPlayerOption(
                        id = mp.id,
                        name = mp.displayName,
                        role = mp.playingRole,
                        permanentPlayerId = mp.permanentPlayerId,
                    )
                },
                teamBPlayers = matchPlayers.filter { it.teamName == entity.teamBName }.map { mp ->
                    com.crichub.app.domain.scoring.TeamPlayerOption(
                        id = mp.id,
                        name = mp.displayName,
                        role = mp.playingRole,
                        permanentPlayerId = mp.permanentPlayerId,
                    )
                },
            )
        } else {
            baseSetup
        }
        val state = CricketScoringEngine.computeMatchState(
            setup = setup,
            deliveries = deliveries,
            persistedStatus = MatchStatus.entries.firstOrNull { it.name == entity.status } ?: MatchStatus.LIVE,
            innings1Declared = entity.innings1Declared,
            innings2Declared = entity.innings2Declared,
            initialStrikerInnings1 = entity.initialStrikerInnings1,
            initialNonStrikerInnings1 = entity.initialNonStrikerInnings1,
            initialBowlerInnings1 = entity.initialBowlerInnings1,
            initialStrikerInnings2 = entity.initialStrikerInnings2,
            initialNonStrikerInnings2 = entity.initialNonStrikerInnings2,
            initialBowlerInnings2 = entity.initialBowlerInnings2,
            playerOfMatchOverride = entity.playerOfMatchOverride,
            initialStrikerInnings1MatchPlayerId = entity.initialStrikerInnings1MatchPlayerId,
            initialNonStrikerInnings1MatchPlayerId = entity.initialNonStrikerInnings1MatchPlayerId,
            initialBowlerInnings1MatchPlayerId = entity.initialBowlerInnings1MatchPlayerId,
            initialStrikerInnings2MatchPlayerId = entity.initialStrikerInnings2MatchPlayerId,
            initialNonStrikerInnings2MatchPlayerId = entity.initialNonStrikerInnings2MatchPlayerId,
            initialBowlerInnings2MatchPlayerId = entity.initialBowlerInnings2MatchPlayerId,
            playerOfMatchMatchPlayerId = entity.playerOfMatchMatchPlayerId,
            playerOfMatchPermanentPlayerId = entity.playerOfMatchPermanentPlayerId,
            participantDirectory = participantDirectory,
        )
        val activeInn = state.activeInnings
        val rules = setup.rules
        val rulesMap = mapOf(
            "wideRuns" to rules.wideRuns,
            "noBallRuns" to rules.noBallRuns,
            "rebowlWide" to rules.rebowlWide,
            "rebowlNoBall" to rules.rebowlNoBall,
            "freeHitOnNoBall" to rules.freeHitOnNoBall,
            "lastManBatting" to rules.lastManBatting,
            "powerplayOvers" to rules.powerplayOvers,
            "declareAllowed" to rules.declareAllowed,
            "ballsPerOver" to rules.ballsPerOver,
            "maxOversPerBowler" to rules.maxOversPerBowler,
        )
        val promotedBanner = if (MediaUrlResolver.isLocalUri(entity.bannerUrl)) {
            mediaRepo.promoteLocalUriToCloudIfPossible(entity.bannerUrl, folder = "crichub/matches")
        } else null
        val effectiveMatchEntity = if (!promotedBanner.isNullOrBlank()) {
            entity.copy(bannerUrl = promotedBanner).also { matchDao.upsertMatch(it) }
        } else entity
        val serializedPlayersJson = if (matchPlayers.isNotEmpty()) {
            CricHubJson.encodeRemoteMatchPlayers(
                matchPlayers.map { mp ->
                    RemoteMatchPlayerItem(
                        id = mp.id,
                        teamId = mp.teamId,
                        teamName = mp.teamName,
                        teamPlayerId = mp.teamPlayerId,
                        permanentPlayerId = mp.permanentPlayerId,
                        displayName = mp.displayName,
                        playingRole = mp.playingRole,
                        isCaptain = mp.isCaptain,
                        isWicketKeeper = mp.isWicketKeeper,
                        squadIndex = mp.squadIndex,
                        originType = mp.originType,
                    )
                }
            )
        } else null
        return firestoreRepo.upsertMatch(
            matchId = effectiveMatchEntity.id,
            title = effectiveMatchEntity.title,
            matchType = effectiveMatchEntity.matchType,
            ballType = effectiveMatchEntity.ballType,
            overs = effectiveMatchEntity.overs,
            playersPerTeam = effectiveMatchEntity.playersPerTeam,
            venue = effectiveMatchEntity.venue,
            bannerUrl = MediaUrlResolver.normalizeUrl(effectiveMatchEntity.bannerUrl)
                ?.takeUnless { MediaUrlResolver.isLocalUri(it) },
            teamAName = effectiveMatchEntity.teamAName,
            teamBName = effectiveMatchEntity.teamBName,
            teamAId = entity.teamAId,
            teamBId = entity.teamBId,
            tournamentId = entity.tournamentId,
            status = state.status.name,
            visibility = entity.visibility,
            battingTeamName = activeInn.battingTeamName,
            inningsSummary = "${activeInn.totalRuns}/${activeInn.wickets} (${activeInn.oversFormatted} ov)",
            targetRuns = state.targetRuns,
            currentStriker = activeInn.strikerName,
            currentNonStriker = activeInn.nonStrikerName,
            currentBowler = activeInn.currentBowlerName,
            recentBalls = activeInn.recentBalls.map { it.shortBadge },
            resultText = state.resultSummary?.resultText,
            playerOfMatch = state.activePlayerOfMatch,
            rulesMap = rulesMap,
            playingFormat = entity.playingFormat,
            playingConditionsJson = entity.playingConditionsJson.takeIf { it.isNotBlank() },
            fixtureId = effectiveMatchEntity.fixtureId,
            setupCompleted = effectiveMatchEntity.setupCompleted,
            physicalToss = effectiveMatchEntity.physicalToss,
            activeScorerUid = effectiveMatchEntity.activeScorerUid,
            activeScorerName = effectiveMatchEntity.activeScorerName,
            activeSessionId = effectiveMatchEntity.activeSessionId,
            activeDeviceLabel = effectiveMatchEntity.activeDeviceLabel,
            matchPlayersJson = serializedPlayersJson,
        ).also { result ->
            if (result.isSuccess) {
                matchDao.updateSyncState(entity.id, LocalSyncState.SYNCED.name, uid)
                pendingDao.deleteById("MATCH_${entity.id}")
            }
        }
    }

    private suspend fun syncDeliveryInternal(
        entity: com.crichub.app.core.database.DeliveryEntity,
        match: com.crichub.app.core.database.MatchEntity,
        firestoreRepo: CricHubFirestoreRepository,
        deliveryDao: com.crichub.app.core.database.DeliveryDao,
    ): kotlin.Result<Unit> {
        val rules = match.toMatchSetup().rules
        val extra = ExtraType.entries.firstOrNull { it.name == entity.extraType } ?: ExtraType.NONE
        val isLegal = when (extra) {
            ExtraType.WIDE -> !rules.rebowlWide
            ExtraType.NO_BALL -> !rules.rebowlNoBall
            ExtraType.PENALTY -> false
            else -> true
        }
        val domain = entity.toDomain()
        val bpo = rules.ballsPerOver.coerceAtLeast(1)
        val over = (entity.sequence - 1).coerceAtLeast(0) / bpo
        val ballInOver = ((entity.sequence - 1).coerceAtLeast(0) % bpo) + 1
        val commentary = entity.commentaryOverride?.takeIf { it.isNotBlank() }
            ?: CricketScoringEngine.generateCommentary(domain, over, ballInOver)

        return firestoreRepo.upsertDelivery(
            matchId = entity.matchId,
            deliveryId = entity.id,
            visibility = match.visibility,
            inningsNumber = entity.inningsNumber,
            sequence = entity.sequence,
            overNumber = over,
            ballInOver = ballInOver,
            batterName = entity.batterName,
            nonStrikerName = entity.nonStrikerName,
            bowlerName = entity.bowlerName,
            runsOffBat = entity.runsOffBat,
            extraType = entity.extraType,
            extraRuns = entity.extraRuns,
            legalDelivery = isLegal,
            boundaryFour = entity.runsOffBat == 4,
            boundarySix = entity.runsOffBat == 6,
            wicketKind = entity.wicketKind,
            dismissedBatter = entity.dismissedBatterName,
            fielderName = entity.fielderName,
            commentary = commentary,
            undone = entity.undone,
        ).also { result ->
            if (result.isSuccess) {
                deliveryDao.updateSyncState(entity.id, LocalSyncState.SYNCED.name)
            }
        }
    }

    companion object {
        private const val WORK_NAME = "crichub_cloud_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(WORK_NAME)
            }
        }
    }
}

@Serializable
data class TeamPlayerItem(
    val id: String,
    val name: String,
    val role: String = "ALL_ROUNDER",
    val isGuest: Boolean = false,
    val permanentPlayerId: String? = null,
    val isWicketKeeper: Boolean = false,
)

@Serializable
data class RemoteMatchPlayerItem(
    val id: String,
    val teamId: String? = null,
    val teamName: String,
    val teamPlayerId: String? = null,
    val permanentPlayerId: String? = null,
    val displayName: String,
    val playingRole: String = "ALL_ROUNDER",
    val isCaptain: Boolean = false,
    val isWicketKeeper: Boolean = false,
    val squadIndex: Int = 0,
    val originType: String = "TEMPORARY",
)

object CricHubJson {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decodeStringList(raw: String): List<String> =
        try {
            if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }

    fun encodeStringList(list: List<String>): String = json.encodeToString(list)

    fun decodeRules(raw: String): MatchRules =
        try {
            if (raw.isBlank()) MatchRules() else json.decodeFromString(raw)
        } catch (_: Exception) {
            MatchRules()
        }

    fun encodeRules(rules: MatchRules): String = json.encodeToString(rules)

    fun decodePlayers(raw: String): List<TeamPlayerItem> =
        try {
            if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }

    fun encodePlayers(players: List<TeamPlayerItem>): String = json.encodeToString(players)

    fun decodeTournamentExtendedConfig(raw: String): com.crichub.app.domain.scoring.TournamentExtendedConfig =
        try {
            if (raw.isBlank()) {
                com.crichub.app.domain.scoring.TournamentExtendedConfig()
            } else {
                json.decodeFromString(raw)
            }
        } catch (_: Exception) {
            com.crichub.app.domain.scoring.TournamentExtendedConfig()
        }

    fun encodeTournamentExtendedConfig(config: com.crichub.app.domain.scoring.TournamentExtendedConfig): String =
        json.encodeToString(config)

    fun decodeTournamentFixtures(raw: String): List<com.crichub.app.domain.scoring.TournamentFixture> =
        try {
            if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }

    fun encodeTournamentFixtures(fixtures: List<com.crichub.app.domain.scoring.TournamentFixture>): String =
        json.encodeToString(fixtures)

    fun decodeTournamentExpenses(raw: String): List<com.crichub.app.domain.scoring.TournamentExpenseItem> =
        try {
            if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }

    fun encodeTournamentExpenses(expenses: List<com.crichub.app.domain.scoring.TournamentExpenseItem>): String =
        json.encodeToString(expenses)

    fun decodeTournamentPublicSnapshot(raw: String): com.crichub.app.domain.scoring.PublicTournamentSnapshot? =
        try {
            if (raw.isBlank()) null else json.decodeFromString(raw)
        } catch (_: Exception) {
            null
        }

    fun decodeTournamentDraft(raw: String): com.crichub.app.domain.scoring.TournamentDraft? =
        try {
            if (raw.isBlank()) null else json.decodeFromString(raw)
        } catch (_: Exception) {
            null
        }

    fun decodePlayingConditions(raw: String): com.crichub.app.domain.scoring.PlayingConditions =
        try {
            if (raw.isBlank()) com.crichub.app.domain.scoring.PlayingConditions() else json.decodeFromString(raw)
        } catch (_: Exception) {
            com.crichub.app.domain.scoring.PlayingConditions()
        }

    fun encodePlayingConditions(conditions: com.crichub.app.domain.scoring.PlayingConditions): String =
        json.encodeToString(conditions)

    fun encodeTournamentDraft(draft: com.crichub.app.domain.scoring.TournamentDraft): String =
        json.encodeToString(draft)

    fun encodeRemoteMatchPlayers(players: List<RemoteMatchPlayerItem>): String =
        json.encodeToString(players)

    fun decodeRemoteMatchPlayers(raw: String): List<RemoteMatchPlayerItem> =
        try {
            if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
        } catch (_: Exception) {
            emptyList()
        }

    fun decodePrivateTournamentLedger(raw: String): com.crichub.app.domain.scoring.PrivateTournamentLedgerSnapshot? =
        try {
            if (raw.isBlank()) null else json.decodeFromString(raw)
        } catch (_: Exception) {
            null
        }
}

fun com.crichub.app.core.database.MatchEntity.toMatchSetup(): MatchSetup = MatchSetup(
    matchId = id,
    title = title,
    matchType = MatchType.entries.firstOrNull { it.name == matchType } ?: MatchType.QUICK,
    ballType = BallType.entries.firstOrNull { it.name == ballType } ?: BallType.TENNIS_HARD,
    overs = overs,
    playersPerTeam = playersPerTeam,
    venue = venue,
    scheduledTimeLabel = scheduledTimeLabel,
    bannerUrl = bannerUrl,
    teamAName = teamAName,
    teamBName = teamBName,
    teamASquad = CricHubJson.decodeStringList(teamASquadJson),
    teamBSquad = CricHubJson.decodeStringList(teamBSquadJson),
    tossWinner = tossWinner,
    tossDecision = tossDecision,
    battingFirstTeam = battingFirstTeam,
    tournamentId = tournamentId,
    rules = CricHubJson.decodeRules(rulesJson),
    playingFormat = com.crichub.app.domain.scoring.PlayingFormat.fromCode(playingFormat),
    playingConditions = CricHubJson.decodePlayingConditions(playingConditionsJson),
)

fun com.crichub.app.core.database.DeliveryEntity.toDomain(): DeliveryEvent = DeliveryEvent(
    id = id,
    matchId = matchId,
    inningsNumber = inningsNumber,
    sequence = sequence,
    batterName = batterName,
    nonStrikerName = nonStrikerName,
    bowlerName = bowlerName,
    runsOffBat = runsOffBat,
    extraType = ExtraType.entries.firstOrNull { it.name == extraType } ?: ExtraType.NONE,
    extraRuns = extraRuns,
    wicketKind = wicketKind?.let { raw -> WicketKind.entries.firstOrNull { it.name == raw } },
    dismissedBatterName = dismissedBatterName,
    fielderName = fielderName,
    manualStrikerAfter = manualStrikerAfter,
    manualNonStrikerAfter = manualNonStrikerAfter,
    manualBowlerAfter = manualBowlerAfter,
    commentaryOverride = commentaryOverride,
    undone = undone,
    createdAtMillis = createdAtMillis,
    batterMatchPlayerId = batterMatchPlayerId,
    nonStrikerMatchPlayerId = nonStrikerMatchPlayerId,
    bowlerMatchPlayerId = bowlerMatchPlayerId,
    dismissedMatchPlayerId = dismissedMatchPlayerId,
    fielderMatchPlayerId = fielderMatchPlayerId,
    manualStrikerAfterMatchPlayerId = manualStrikerAfterMatchPlayerId,
    manualNonStrikerAfterMatchPlayerId = manualNonStrikerAfterMatchPlayerId,
    manualBowlerAfterMatchPlayerId = manualBowlerAfterMatchPlayerId,
)


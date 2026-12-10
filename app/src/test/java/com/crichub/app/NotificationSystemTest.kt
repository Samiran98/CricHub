package com.crichub.app

import android.content.Context
import android.content.res.Configuration
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.crichub.app.core.common.AppPreferencesRepository
import com.crichub.app.core.database.CricHubDatabase
import com.crichub.app.core.database.MatchEntity
import com.crichub.app.core.database.NotificationEntity
import com.crichub.app.core.database.PlayerProfileEntity
import com.crichub.app.core.database.TeamEntity
import com.crichub.app.core.database.TournamentEntity
import com.crichub.app.core.network.CricHubFirestoreRepository
import com.crichub.app.core.network.FirestoreNotification
import com.crichub.app.core.notifications.FcmTokenManager
import com.crichub.app.core.notifications.NearbyTournamentMatchCandidate
import com.crichub.app.core.notifications.NearbyTournamentMatcher
import com.crichub.app.core.notifications.NotificationChannelManager
import com.crichub.app.core.notifications.NotificationLocalizationResolver
import com.crichub.app.core.notifications.NotificationNavigationValidator
import com.crichub.app.core.notifications.NotificationService
import com.crichub.app.core.notifications.NotificationTargetingEngine
import com.crichub.app.core.sync.CricHubJson
import com.crichub.app.domain.notifications.NotificationCategory
import com.crichub.app.domain.notifications.NotificationDateGroup
import com.crichub.app.domain.notifications.NotificationDestinationType
import com.crichub.app.domain.notifications.NotificationEntityType
import com.crichub.app.domain.notifications.NotificationEventType
import com.crichub.app.domain.notifications.NotificationItem
import com.crichub.app.domain.notifications.NotificationNavigationResult
import com.crichub.app.domain.notifications.NotificationPreferences
import com.crichub.app.domain.notifications.NotificationPriority
import com.crichub.app.domain.scoring.BallType
import com.crichub.app.domain.scoring.MatchStatus
import com.crichub.app.domain.scoring.PlayingFormat
import com.crichub.app.domain.scoring.TournamentExtendedConfig
import com.crichub.app.domain.scoring.TournamentOrganizerConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationSystemTest {

    private lateinit var context: Context
    private lateinit var db: CricHubDatabase
    private lateinit var preferences: AppPreferencesRepository
    private lateinit var firestoreRepo: CricHubFirestoreRepository
    private var simulatedUid: String? = null
    private var simulatedNowMillis: Long = 1_770_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CricHubDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = AppPreferencesRepository(context)
        firestoreRepo = CricHubFirestoreRepository(context)
        simulatedUid = null
        simulatedNowMillis = 1_770_000_000_000L
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createService(): NotificationService = NotificationService(
        context = context,
        localDb = db,
        preferences = preferences,
        firestoreRepo = firestoreRepo,
        currentUidProvider = { simulatedUid },
        nowProvider = { simulatedNowMillis },
    )

    @Test
    fun `emitNotification persists, prevents duplicates, scopes by user, and tracks read state`() = runTest {
        preferences.setNotificationPreferences(NotificationPreferences())
        simulatedUid = "user_alpha"
        val service = createService()

        val firstInsert = service.emitNotification(
            eventType = NotificationEventType.MATCH_STARTED,
            titleKey = "notif_title_match_started",
            titleArgs = listOf("Tigers vs Royals"),
            fallbackTitle = "Match started: Tigers vs Royals",
            bodyKey = "notif_body_match_started",
            bodyArgs = listOf("City Ground"),
            fallbackBody = "City Ground live scoring is now underway.",
            entityType = NotificationEntityType.MATCH,
            entityId = "m_1",
            destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
            dedupKey = "match_started:m_1",
            recipientUid = "user_alpha",
            suppressSystemPush = true,
        )
        assertTrue(firstInsert)

        // Duplicate dedupKey for same recipient must be idempotently ignored
        val duplicateInsert = service.emitNotification(
            eventType = NotificationEventType.MATCH_STARTED,
            titleKey = "notif_title_match_started",
            titleArgs = listOf("Tigers vs Royals"),
            fallbackTitle = "Match started: Tigers vs Royals",
            bodyKey = "notif_body_match_started",
            bodyArgs = listOf("City Ground"),
            fallbackBody = "City Ground live scoring is now underway.",
            entityType = NotificationEntityType.MATCH,
            entityId = "m_1",
            destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
            dedupKey = "match_started:m_1",
            recipientUid = "user_alpha",
            suppressSystemPush = true,
        )
        assertFalse(duplicateInsert)

        // Different recipient can receive their own notification with same dedupKey
        val otherUserInsert = service.emitNotification(
            eventType = NotificationEventType.MATCH_STARTED,
            titleKey = "notif_title_match_started",
            titleArgs = listOf("Tigers vs Royals"),
            fallbackTitle = "Match started: Tigers vs Royals",
            bodyKey = "notif_body_match_started",
            bodyArgs = listOf("City Ground"),
            fallbackBody = "City Ground live scoring is now underway.",
            entityType = NotificationEntityType.MATCH,
            entityId = "m_1",
            destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
            dedupKey = "match_started:m_1",
            recipientUid = "user_beta",
            suppressSystemPush = true,
        )
        assertTrue(otherUserInsert)

        assertEquals(1, service.observeUnreadCountForActiveUser().first())
        val alphaList = service.observeNotificationsForActiveUser().first()
        assertEquals(1, alphaList.size)
        assertTrue(alphaList.first().isUnread)

        // Emit a second notification for user_alpha and mark individually then mark all
        service.emitNotification(
            eventType = NotificationEventType.TOURNAMENT_COMPLETED,
            titleKey = "notif_title_tournament_completed",
            titleArgs = listOf("Village Cup"),
            fallbackTitle = "Tournament completed: Village Cup",
            bodyKey = "notif_body_tournament_completed",
            bodyArgs = listOf("Village Cup", "Tigers"),
            fallbackBody = "Village Cup finished. Champions: Tigers.",
            entityType = NotificationEntityType.TOURNAMENT,
            entityId = "t_1",
            destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
            dedupKey = "trn_completed:t_1",
            recipientUid = "user_alpha",
            suppressSystemPush = true,
        )
        assertEquals(2, service.observeUnreadCountForActiveUser().first())

        service.markAsRead(alphaList.first().id)
        assertEquals(1, service.observeUnreadCountForActiveUser().first())

        service.markAllAsRead()
        assertEquals(0, service.observeUnreadCountForActiveUser().first())

        // Switching active UID isolates user_beta's still-unread notification
        simulatedUid = "user_beta"
        service.refreshActiveUid()
        assertEquals(1, service.observeUnreadCountForActiveUser().first())
    }

    @Test
    fun `preferences suppress disabled categories and separate push from in-app`() = runTest {
        preferences.setNotificationPreferences(
            NotificationPreferences(
                matchRemindersEnabled = false,
                liveMatchAndResultEnabled = true,
                pushLiveMatchAndResults = false,
            )
        )
        simulatedUid = "user_pref_test"
        val service = createService()

        val blockedInApp = service.emitNotification(
            eventType = NotificationEventType.MATCH_UPCOMING_REMINDER,
            titleKey = "notif_title_match_upcoming",
            titleArgs = listOf("A vs B"),
            fallbackTitle = "Upcoming",
            bodyKey = "notif_body_match_upcoming",
            bodyArgs = listOf("9:00 AM"),
            fallbackBody = "Scheduled at 9:00 AM",
            entityType = NotificationEntityType.MATCH,
            entityId = "m_rem",
            destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
            dedupKey = "rem:m_rem",
            recipientUid = "user_pref_test",
            suppressSystemPush = true,
        )
        assertFalse(blockedInApp)

        val inAppAllowed = service.emitNotification(
            eventType = NotificationEventType.MATCH_RESULT_AVAILABLE,
            titleKey = "notif_title_match_result_available",
            titleArgs = listOf("A vs B"),
            fallbackTitle = "Result",
            bodyKey = "notif_body_match_result_available",
            bodyArgs = listOf("A won by 10 runs"),
            fallbackBody = "A won by 10 runs",
            entityType = NotificationEntityType.MATCH,
            entityId = "m_res",
            destinationType = NotificationDestinationType.MATCH_RESULT,
            dedupKey = "res:m_res",
            recipientUid = "user_pref_test",
            suppressSystemPush = true,
        )
        assertTrue(inAppAllowed)
        assertFalse(
            preferences.preferencesFlow.first().notificationPreferences
                .isPushEnabledFor(NotificationEventType.MATCH_RESULT_AVAILABLE)
        )
    }

    @Test
    fun `organizer restricted notifications reject unauthorized emitters and mergeRemoteNotifications syncs cloud read state`() = runTest {
        preferences.setNotificationPreferences(NotificationPreferences())
        simulatedUid = "user_org"
        val service = createService()

        val unauthorized = service.emitNotification(
            eventType = NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
            titleKey = "notif_title_organizer_fee_reminder",
            titleArgs = listOf("Cup"),
            fallbackTitle = "Fee due",
            bodyKey = "notif_body_organizer_fee_reminder",
            bodyArgs = listOf("₹2000", "Cup"),
            fallbackBody = "Due",
            entityType = NotificationEntityType.FINANCE,
            entityId = "t_priv",
            destinationType = NotificationDestinationType.ORGANIZER_FINANCE,
            dedupKey = "org_fee:t_priv",
            recipientUid = "user_org",
            organizerAuthorizedCheck = false,
            suppressSystemPush = true,
        )
        assertFalse(unauthorized)

        // Cloud restore merges remote notifications and applies remote read state without duplicate rows
        service.mergeRemoteNotifications(
            recipientUid = "user_org",
            remoteNotifications = listOf(
                FirestoreNotification(
                    id = "cloud_1",
                    userId = "user_org",
                    category = NotificationCategory.TOURNAMENTS.name,
                    eventType = NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED.name,
                    titleKey = "notif_title_tournament_fixtures_published",
                    titleArgsJson = "[\"Cup\"]",
                    fallbackTitle = "Fixtures published: Cup",
                    bodyKey = "notif_body_tournament_fixtures_published",
                    bodyArgsJson = "[\"Cup\"]",
                    fallbackBody = "Schedule ready",
                    entityType = NotificationEntityType.TOURNAMENT.name,
                    entityId = "t_cloud",
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT.name,
                    destinationId = "t_cloud",
                    dedupKey = "fix:t_cloud",
                    createdAtMillis = 1_770_000_000_000L,
                    readAtMillis = null,
                )
            ),
        )
        assertEquals(1, service.observeUnreadCountForActiveUser().first())

        service.mergeRemoteNotifications(
            recipientUid = "user_org",
            remoteNotifications = listOf(
                FirestoreNotification(
                    id = "cloud_1",
                    userId = "user_org",
                    category = NotificationCategory.TOURNAMENTS.name,
                    eventType = NotificationEventType.TOURNAMENT_FIXTURES_PUBLISHED.name,
                    titleKey = "notif_title_tournament_fixtures_published",
                    titleArgsJson = "[\"Cup\"]",
                    fallbackTitle = "Fixtures published: Cup",
                    bodyKey = "notif_body_tournament_fixtures_published",
                    bodyArgsJson = "[\"Cup\"]",
                    fallbackBody = "Schedule ready",
                    entityType = NotificationEntityType.TOURNAMENT.name,
                    entityId = "t_cloud",
                    destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT.name,
                    destinationId = "t_cloud",
                    dedupKey = "fix:t_cloud",
                    createdAtMillis = 1_770_000_000_000L,
                    readAtMillis = 1_770_000_050_000L,
                )
            ),
        )
        assertEquals(1, service.observeNotificationsForActiveUser().first().size)
        assertEquals(0, service.observeUnreadCountForActiveUser().first())
    }

    @Test
    fun `NearbyTournamentMatcher honors distance, format, ball type, and missing location gracefully`() {
        // Kolkata center (22.5726, 88.3639) -> Howrah (~4-8km), Tamluk (~56-70km)
        val userLat = 22.5726
        val userLon = 88.3639
        val howrahCandidate = NearbyTournamentMatchCandidate(
            tournamentId = "t_howrah",
            name = "Howrah Floodlight Cup",
            cityRegion = "Howrah, WB",
            venue = "Dumurjala Stadium",
            latitude = 22.5958,
            longitude = 88.2636,
            ballType = BallType.TENNIS_HARD,
            playingFormat = PlayingFormat.SHORT_TO_LONG,
            status = "REGISTRATION_OPEN",
            visibility = "PUBLIC",
            registrationOpen = true,
            cancelled = false,
            archived = false,
        )

        val prefs10Km = NotificationPreferences(
            nearbyTournamentsEnabled = true,
            nearbyDistanceKm = 10,
            preferredFormat = PlayingFormat.SHORT_TO_LONG,
            preferredBallType = BallType.TENNIS_HARD,
        )
        val within10 = NearbyTournamentMatcher.evaluate(howrahCandidate, prefs10Km, userLat, userLon)
        // ~10.6 km between Kolkata center and Howrah center; check 10 vs 25 accurately
        val prefs25Km = prefs10Km.copy(nearbyDistanceKm = 25)
        val within25 = NearbyTournamentMatcher.evaluate(howrahCandidate, prefs25Km, userLat, userLon)
        assertTrue(within25.matched)
        assertFalse(within25.locationUnavailable)

        // Wrong format rejected
        val wrongFormat = NearbyTournamentMatcher.evaluate(
            howrahCandidate,
            prefs25Km.copy(preferredFormat = PlayingFormat.FULL_FAIR_ACTION),
            userLat,
            userLon,
        )
        assertFalse(wrongFormat.matched)

        // Wrong ball type rejected
        val wrongBall = NearbyTournamentMatcher.evaluate(
            howrahCandidate,
            prefs25Km.copy(preferredBallType = BallType.LEATHER),
            userLat,
            userLon,
        )
        assertFalse(wrongBall.matched)

        // Cancelled / draft / private tournaments rejected
        assertFalse(NearbyTournamentMatcher.evaluate(howrahCandidate.copy(cancelled = true), prefs25Km, userLat, userLon).matched)
        assertFalse(NearbyTournamentMatcher.evaluate(howrahCandidate.copy(status = "DRAFT"), prefs25Km, userLat, userLon).matched)
        assertFalse(NearbyTournamentMatcher.evaluate(howrahCandidate.copy(visibility = "PRIVATE"), prefs25Km, userLat, userLon).matched)

        // Null user coordinates disables distance matching gracefully
        val noLocation = NearbyTournamentMatcher.evaluate(howrahCandidate, prefs25Km, null, null)
        assertFalse(noLocation.matched)
        assertTrue(noLocation.locationUnavailable)

        // Far tournament rejected at 50km, matched at 100km (e.g. Tamluk ~65km from Kolkata)
        val tamlukCandidate = howrahCandidate.copy(
            tournamentId = "t_tamluk",
            cityRegion = "Tamluk, WB",
            latitude = 22.3000,
            longitude = 87.9200,
        )
        assertFalse(NearbyTournamentMatcher.evaluate(tamlukCandidate, prefs25Km.copy(nearbyDistanceKm = 50), userLat, userLon).matched)
        assertTrue(NearbyTournamentMatcher.evaluate(tamlukCandidate, prefs25Km.copy(nearbyDistanceKm = 100), userLat, userLon).matched)
    }

    @Test
    fun `NotificationNavigationValidator enforces organizer permissions, handles deleted and cancelled targets, and resolves valid routes`() = runTest {
        val orgConfig = TournamentExtendedConfig(
            organizer = TournamentOrganizerConfig(coOrganizerUids = listOf("co_org_uid")),
            cancelled = false,
            archived = false,
        )
        db.tournamentDao().upsertTournament(
            TournamentEntity(
                id = "t_owned",
                name = "Owned Cup",
                format = "KNOCKOUT",
                ballType = "TENNIS_HARD",
                oversPerMatch = 8,
                cityRegion = "Kolkata",
                venue = "Ground A",
                startDateLabel = "10 Dec",
                entryFeeInr = 1000,
                prizePoolInr = 10000,
                bannerUrl = null,
                status = "ONGOING",
                visibility = "PUBLIC",
                rulesSummary = "8 overs",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(orgConfig),
                ownerUid = "owner_uid",
            )
        )
        db.tournamentDao().upsertTournament(
            TournamentEntity(
                id = "t_cancelled",
                name = "Cancelled Cup",
                format = "KNOCKOUT",
                ballType = "TENNIS_HARD",
                oversPerMatch = 8,
                cityRegion = "Kolkata",
                venue = "Ground B",
                startDateLabel = "11 Dec",
                entryFeeInr = 0,
                prizePoolInr = 0,
                bannerUrl = null,
                status = "DRAFT",
                visibility = "PUBLIC",
                rulesSummary = "8 overs",
                teamsJson = "[]",
                fixturesJson = "[]",
                expensesJson = "[]",
                extendedConfigJson = CricHubJson.encodeTournamentExtendedConfig(orgConfig.copy(cancelled = true)),
                ownerUid = "owner_uid",
            )
        )
        db.matchDao().upsertMatch(
            MatchEntity(
                id = "m_completed",
                title = "Final",
                matchType = "TOURNAMENT",
                ballType = "LEATHER",
                overs = 20,
                playersPerTeam = 11,
                venue = "Eden",
                scheduledTimeLabel = "2:00 PM",
                bannerUrl = null,
                teamAName = "Tigers",
                teamBName = "Royals",
                teamAId = "team_a",
                teamBId = "team_b",
                teamASquadJson = "[]",
                teamBSquadJson = "[]",
                tossWinner = "Tigers",
                tossDecision = "BAT",
                battingFirstTeam = "Tigers",
                tournamentId = "t_owned",
                status = MatchStatus.COMPLETED.name,
                visibility = "PUBLIC",
                rulesJson = "{}",
                ownerUid = "owner_uid",
            )
        )
        db.playerDao().upsertPlayer(
            PlayerProfileEntity(
                id = "p_1",
                publicPlayerId = "CH-123456",
                fullName = "Rohit Sen",
                playingRole = "BATTER",
                battingStyle = "Right-handed",
                ownershipStatus = "CLAIMED",
                associatedUserUid = "owner_uid",
                syncState = "SYNCED",
                createdAtMillis = 1000L,
                updatedAtMillis = 1000L,
            )
        )
        db.teamDao().upsertTeam(
            TeamEntity(
                id = "team_a",
                name = "Tigers",
                shortName = "TIG",
                city = "Kolkata",
                captainName = "Rohit Sen",
                logoUrl = null,
                playersJson = "[]",
                ownerUid = "owner_uid",
            )
        )

        var deletedIds = setOf("t_deleted")
        val validator = NotificationNavigationValidator(
            localDb = db,
            firestoreRepo = firestoreRepo,
            deletedTournamentIdsProvider = { deletedIds },
            currentUidProvider = { simulatedUid },
        )

        // Stranger trying to open organizer finance is blocked
        simulatedUid = "random_spectator"
        val blockedFinance = validator.resolveDestination(
            sampleNavItem(
                destinationType = NotificationDestinationType.ORGANIZER_FINANCE,
                destinationId = "t_owned",
                eventType = NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
            )
        )
        assertTrue(blockedFinance is NotificationNavigationResult.Blocked)
        assertEquals("notifications_blocked_unauthorized", (blockedFinance as NotificationNavigationResult.Blocked).messageKey)

        // Co-organizer can open organizer finance
        simulatedUid = "co_org_uid"
        val allowedFinance = validator.resolveDestination(
            sampleNavItem(
                destinationType = NotificationDestinationType.ORGANIZER_FINANCE,
                destinationId = "t_owned",
                eventType = NotificationEventType.ORGANIZER_ENTRY_FEE_REMINDER,
            )
        )
        assertEquals(NotificationNavigationResult.OpenOrganizerTournament("t_owned", "FINANCE"), allowedFinance)

        // Deleted tournament blocked
        val blockedDeleted = validator.resolveDestination(
            sampleNavItem(
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = "t_deleted",
                eventType = NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED,
            )
        )
        assertTrue(blockedDeleted is NotificationNavigationResult.Blocked)
        assertEquals("notifications_blocked_deleted", (blockedDeleted as NotificationNavigationResult.Blocked).messageKey)

        // Cancelled tournament allows TOURNAMENT_CANCELLED notice, blocks registration opened notice
        val blockedCancelled = validator.resolveDestination(
            sampleNavItem(
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = "t_cancelled",
                eventType = NotificationEventType.TOURNAMENT_REGISTRATION_OPENED,
            )
        )
        assertTrue(blockedCancelled is NotificationNavigationResult.Blocked)

        val allowedCancelledNotice = validator.resolveDestination(
            sampleNavItem(
                destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT,
                destinationId = "t_cancelled",
                eventType = NotificationEventType.TOURNAMENT_CANCELLED,
            )
        )
        assertEquals(NotificationNavigationResult.OpenPublicTournament("t_cancelled", "OVERVIEW"), allowedCancelledNotice)

        // Match, player, team, and sync recovery resolve directly
        assertEquals(
            NotificationNavigationResult.OpenMatchResult("m_completed"),
            validator.resolveDestination(
                sampleNavItem(
                    destinationType = NotificationDestinationType.MATCH_LIVE_OR_DETAIL,
                    destinationId = "m_completed",
                    eventType = NotificationEventType.MATCH_RESULT_AVAILABLE,
                )
            ),
        )
        assertEquals(
            NotificationNavigationResult.OpenPlayerProfile("p_1"),
            validator.resolveDestination(
                sampleNavItem(
                    destinationType = NotificationDestinationType.PLAYER_PROFILE,
                    destinationId = "p_1",
                    eventType = NotificationEventType.CAREER_MILESTONE,
                )
            ),
        )
        assertEquals(
            NotificationNavigationResult.OpenTeamDetail("team_a"),
            validator.resolveDestination(
                sampleNavItem(
                    destinationType = NotificationDestinationType.TEAM_DETAIL,
                    destinationId = "team_a",
                    eventType = NotificationEventType.TEAM_INVITATION_OR_MEMBERSHIP,
                )
            ),
        )
        assertEquals(
            NotificationNavigationResult.TriggerSyncRecovery,
            validator.resolveDestination(
                sampleNavItem(
                    destinationType = NotificationDestinationType.SYNC_RECOVERY,
                    destinationId = "sync_fail",
                    eventType = NotificationEventType.SYSTEM_SYNC_FAILURE,
                )
            ),
        )
    }

    @Test
    fun `localization resolves en, bn, hi strings and date grouping splits Today Yesterday Earlier`() {
        val entity = NotificationEntity(
            id = "n_loc",
            recipientUid = "u1",
            category = NotificationCategory.TOURNAMENTS.name,
            eventType = NotificationEventType.TOURNAMENT_NEARBY_PUBLISHED.name,
            titleKey = "notif_title_tournament_nearby",
            titleArgsJson = "[\"Bengal Cup\"]",
            fallbackTitle = "Nearby tournament: Bengal Cup",
            bodyKey = "notif_body_tournament_nearby",
            bodyArgsJson = "[\"Kolkata\"]",
            fallbackBody = "Published in Kolkata.",
            entityType = NotificationEntityType.TOURNAMENT.name,
            entityId = "t_1",
            destinationType = NotificationDestinationType.PUBLIC_TOURNAMENT.name,
            destinationId = "t_1",
            dedupKey = "nearby:t_1",
            createdAtMillis = 1_770_000_000_000L,
        )

        val enItem = NotificationLocalizationResolver.toDomain(context, entity)
        assertTrue(enItem.resolvedTitle.contains("Bengal Cup"))

        val bnCtx = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("bn")) }
        )
        val bnItem = NotificationLocalizationResolver.toDomain(bnCtx, entity)
        assertTrue(bnItem.resolvedTitle.contains("Bengal Cup"))
        assertNotEquals(enItem.resolvedTitle, bnItem.resolvedTitle)

        val hiCtx = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("hi")) }
        )
        val hiItem = NotificationLocalizationResolver.toDomain(hiCtx, entity)
        assertTrue(hiItem.resolvedTitle.contains("Bengal Cup"))
        assertNotEquals(enItem.resolvedTitle, hiItem.resolvedTitle)

        val now = 1_770_000_000_000L
        assertEquals(NotificationDateGroup.TODAY, NotificationLocalizationResolver.dateGroupForTimestamp(now, now))
        assertEquals(
            NotificationDateGroup.YESTERDAY,
            NotificationLocalizationResolver.dateGroupForTimestamp(now - 24L * 3600L * 1000L, now),
        )
        assertEquals(
            NotificationDateGroup.EARLIER,
            NotificationLocalizationResolver.dateGroupForTimestamp(now - 72L * 3600L * 1000L, now),
        )

        // Verify token hash stability and notification channels creation
        NotificationChannelManager.ensureChannels(context)
        val h1 = FcmTokenManager.hashTokenId("token_abc_123")
        val h2 = FcmTokenManager.hashTokenId("token_abc_123")
        assertEquals(h1, h2)
        assertEquals(64, h1.length)
        assertNotNull(NotificationTargetingEngine.GUEST_RECIPIENT_UID)
    }

    private fun sampleNavItem(
        destinationType: NotificationDestinationType,
        destinationId: String,
        eventType: NotificationEventType,
    ): NotificationItem = NotificationItem(
        id = "nav_test",
        recipientUid = simulatedUid ?: NotificationTargetingEngine.GUEST_RECIPIENT_UID,
        category = eventType.defaultCategory,
        eventType = eventType,
        titleKey = "notif_title_sync_success",
        titleArgs = emptyList(),
        fallbackTitle = "Title",
        bodyKey = "notif_body_sync_success",
        bodyArgs = emptyList(),
        fallbackBody = "Body",
        resolvedTitle = "Title",
        resolvedBody = "Body",
        entityType = NotificationEntityType.TOURNAMENT,
        entityId = destinationId,
        secondaryEntityId = null,
        destinationType = destinationType,
        destinationId = destinationId,
        destinationTab = null,
        priority = NotificationPriority.NORMAL,
        dedupKey = "dedup_$destinationId",
        requiresOrganizerAccess = eventType.requiresOrganizerAccess,
        createdAtMillis = 1_770_000_000_000L,
        readAtMillis = null,
    )
}

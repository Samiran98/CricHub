package com.crichub.app.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MatchEntity::class,
        DeliveryEntity::class,
        TeamEntity::class,
        TournamentEntity::class,
        PendingSyncOpEntity::class,
        PlayerProfileEntity::class,
        TeamMembershipEntity::class,
        MatchPlayerEntity::class,
        PlayerClaimRequestEntity::class,
        PlayerMergeRequestEntity::class,
        PlayerAliasEntity::class,
        PlayerEditAuditEntity::class,
        NotificationEntity::class,
        TournamentPosterEntity::class,
        OrganizerInvitationEntity::class,
    ],
    version = 10,
    exportSchema = false,
)
abstract class CricHubDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao
    abstract fun deliveryDao(): DeliveryDao
    abstract fun teamDao(): TeamDao
    abstract fun tournamentDao(): TournamentDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun playerDao(): PlayerDao
    abstract fun teamMembershipDao(): TeamMembershipDao
    abstract fun matchPlayerDao(): MatchPlayerDao
    abstract fun playerClaimDao(): PlayerClaimDao
    abstract fun playerMergeDao(): PlayerMergeDao
    abstract fun playerAliasDao(): PlayerAliasDao
    abstract fun playerEditAuditDao(): PlayerEditAuditDao
    abstract fun notificationDao(): NotificationDao
    abstract fun tournamentPosterDao(): TournamentPosterDao
    abstract fun organizerInvitationDao(): OrganizerInvitationDao

    companion object {
        @Volatile
        private var INSTANCE: CricHubDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS players (
                        id TEXT NOT NULL PRIMARY KEY,
                        publicPlayerId TEXT NOT NULL,
                        fullName TEXT NOT NULL,
                        nickname TEXT,
                        photoUrl TEXT,
                        city TEXT,
                        district TEXT,
                        state TEXT,
                        country TEXT,
                        playingRole TEXT NOT NULL,
                        battingStyle TEXT NOT NULL,
                        bowlingArm TEXT,
                        bowlingStyle TEXT,
                        preferredFormat TEXT,
                        preferredBallType TEXT,
                        verifiedMobile TEXT,
                        verifiedEmail TEXT,
                        associatedUserUid TEXT,
                        ownershipStatus TEXT NOT NULL,
                        createdByUid TEXT,
                        syncState TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_players_publicPlayerId ON players(publicPlayerId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS team_memberships (
                        id TEXT NOT NULL PRIMARY KEY,
                        teamId TEXT NOT NULL,
                        playerId TEXT NOT NULL,
                        teamRole TEXT NOT NULL,
                        status TEXT NOT NULL,
                        joinedDateMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_team_memberships_teamId_playerId ON team_memberships(teamId, playerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_team_memberships_playerId ON team_memberships(playerId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS match_players (
                        id TEXT NOT NULL PRIMARY KEY,
                        matchId TEXT NOT NULL,
                        teamId TEXT,
                        teamName TEXT NOT NULL,
                        permanentPlayerId TEXT,
                        displayName TEXT NOT NULL,
                        playingRole TEXT NOT NULL,
                        isCaptain INTEGER NOT NULL,
                        isWicketKeeper INTEGER NOT NULL,
                        squadIndex INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_players_matchId_teamName_displayName ON match_players(matchId, teamName, displayName)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS player_claim_requests (
                        id TEXT NOT NULL PRIMARY KEY,
                        playerId TEXT NOT NULL,
                        requesterUserUid TEXT NOT NULL,
                        requesterContact TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS player_merge_requests (
                        id TEXT NOT NULL PRIMARY KEY,
                        canonicalPlayerId TEXT NOT NULL,
                        duplicatePlayerId TEXT NOT NULL,
                        requesterUserUid TEXT NOT NULL,
                        status TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE players ADD COLUMN dateOfBirth TEXT")
                db.execSQL("ALTER TABLE team_memberships ADD COLUMN leftDateMillis INTEGER")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN batterMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN nonStrikerMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN bowlerMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN dismissedMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN fielderMatchPlayerId TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS player_aliases (
                        id TEXT NOT NULL PRIMARY KEY,
                        canonicalPlayerId TEXT NOT NULL,
                        oldPlayerId TEXT NOT NULL,
                        oldPublicPlayerId TEXT NOT NULL,
                        mergedByUid TEXT,
                        mergedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_player_aliases_oldPublicPlayerId ON player_aliases(oldPublicPlayerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_player_aliases_canonicalPlayerId ON player_aliases(canonicalPlayerId)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE matches ADD COLUMN fixtureId TEXT")
                db.execSQL("ALTER TABLE tournaments ADD COLUMN category TEXT NOT NULL DEFAULT 'VILLAGE'")
                db.execSQL("ALTER TABLE tournaments ADD COLUMN endDateLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tournaments ADD COLUMN extendedConfigJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tournaments ADD COLUMN isDraft INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tournaments ADD COLUMN isSavedBookmark INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tournaments ADD COLUMN playingFormat TEXT NOT NULL DEFAULT 'NOT_SPECIFIED'")
                db.execSQL("ALTER TABLE matches ADD COLUMN playingFormat TEXT NOT NULL DEFAULT 'NOT_SPECIFIED'")
                db.execSQL("ALTER TABLE matches ADD COLUMN playingConditionsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE matches ADD COLUMN initialStrikerInnings1MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN initialNonStrikerInnings1MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN initialBowlerInnings1MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN initialStrikerInnings2MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN initialNonStrikerInnings2MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN initialBowlerInnings2MatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN playerOfMatchMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN playerOfMatchPermanentPlayerId TEXT")

                db.execSQL("ALTER TABLE deliveries ADD COLUMN manualStrikerAfterMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN manualNonStrikerAfterMatchPlayerId TEXT")
                db.execSQL("ALTER TABLE deliveries ADD COLUMN manualBowlerAfterMatchPlayerId TEXT")

                db.execSQL("ALTER TABLE match_players ADD COLUMN teamPlayerId TEXT")
                db.execSQL("ALTER TABLE match_players ADD COLUMN originType TEXT NOT NULL DEFAULT 'TEMPORARY'")
                db.execSQL("ALTER TABLE match_players ADD COLUMN nameUpdatedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE match_players ADD COLUMN lastUpdatedByUid TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_players_matchId_teamName ON match_players(matchId, teamName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_players_permanentPlayerId ON match_players(permanentPlayerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_players_teamPlayerId ON match_players(teamPlayerId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS player_edit_audits (
                        id TEXT NOT NULL PRIMARY KEY,
                        actionType TEXT NOT NULL,
                        scopeType TEXT NOT NULL,
                        targetEntityId TEXT NOT NULL,
                        matchId TEXT,
                        teamId TEXT,
                        tournamentId TEXT,
                        permanentPlayerId TEXT,
                        oldDisplayName TEXT NOT NULL,
                        newDisplayName TEXT NOT NULL,
                        actorUid TEXT,
                        timestampMillis INTEGER NOT NULL,
                        notes TEXT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_player_edit_audits_matchId ON player_edit_audits(matchId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_player_edit_audits_permanentPlayerId ON player_edit_audits(permanentPlayerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_player_edit_audits_teamId ON player_edit_audits(teamId)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notifications (
                        id TEXT NOT NULL PRIMARY KEY,
                        recipientUid TEXT NOT NULL,
                        category TEXT NOT NULL,
                        eventType TEXT NOT NULL,
                        titleKey TEXT NOT NULL,
                        titleArgsJson TEXT NOT NULL DEFAULT '[]',
                        fallbackTitle TEXT NOT NULL,
                        bodyKey TEXT NOT NULL,
                        bodyArgsJson TEXT NOT NULL DEFAULT '[]',
                        fallbackBody TEXT NOT NULL,
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        secondaryEntityId TEXT,
                        destinationType TEXT NOT NULL,
                        destinationId TEXT NOT NULL,
                        destinationTab TEXT,
                        priority TEXT NOT NULL DEFAULT 'NORMAL',
                        dedupKey TEXT NOT NULL,
                        requiresOrganizerAccess INTEGER NOT NULL DEFAULT 0,
                        createdAtMillis INTEGER NOT NULL,
                        readAtMillis INTEGER,
                        syncedToCloud INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_notifications_recipientUid_dedupKey ON notifications(recipientUid, dedupKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notifications_recipientUid_createdAtMillis ON notifications(recipientUid, createdAtMillis)")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tournaments ADD COLUMN creatorName TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tournament_posters (
                        id TEXT NOT NULL PRIMARY KEY,
                        tournamentId TEXT NOT NULL,
                        imageUrl TEXT NOT NULL,
                        localFilePath TEXT,
                        cloudinaryPublicId TEXT,
                        aiProvider TEXT NOT NULL,
                        aiModel TEXT NOT NULL,
                        designStyle TEXT NOT NULL,
                        language TEXT NOT NULL,
                        aspectRatio TEXT NOT NULL,
                        tournamentDataRevision TEXT NOT NULL,
                        verificationStatus TEXT NOT NULL,
                        verificationSummaryJson TEXT NOT NULL DEFAULT '{}',
                        approved INTEGER NOT NULL DEFAULT 0,
                        customPromptNote TEXT NOT NULL DEFAULT '',
                        createdBy TEXT NOT NULL DEFAULT '',
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        syncState TEXT NOT NULL DEFAULT 'LOCAL_ONLY'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_tournament_posters_tournamentId_createdAtMillis ON tournament_posters(tournamentId, createdAtMillis)"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE matches ADD COLUMN setupCompleted INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE matches ADD COLUMN physicalToss INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE matches ADD COLUMN activeScorerUid TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN activeScorerName TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN activeSessionId TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN activeDeviceLabel TEXT")
                db.execSQL("ALTER TABLE matches ADD COLUMN lockAcquiredAtMillis INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS organizer_invitations (
                        id TEXT NOT NULL PRIMARY KEY,
                        tournamentId TEXT NOT NULL,
                        tournamentName TEXT NOT NULL,
                        ownerUid TEXT NOT NULL,
                        ownerName TEXT NOT NULL,
                        inviteeUid TEXT NOT NULL,
                        inviteeName TEXT NOT NULL,
                        inviteeCity TEXT NOT NULL DEFAULT '',
                        role TEXT NOT NULL DEFAULT 'SCORER',
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_organizer_invitations_tournamentId ON organizer_invitations(tournamentId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_organizer_invitations_inviteeUid_status ON organizer_invitations(inviteeUid, status)")
            }
        }

        fun getInstance(context: Context): CricHubDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CricHubDatabase::class.java,
                    "crichub_offline.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                    )
                    .build().also { INSTANCE = it }
            }
        }
    }
}

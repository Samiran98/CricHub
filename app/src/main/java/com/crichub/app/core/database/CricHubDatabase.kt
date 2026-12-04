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
    ],
    version = 5,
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

        fun getInstance(context: Context): CricHubDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CricHubDatabase::class.java,
                    "crichub_offline.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build().also { INSTANCE = it }
            }
        }
    }
}


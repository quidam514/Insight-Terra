package com.vasyl.survivalai.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Central registry for explicit SurvivalDatabase migrations.
 *
 * AUDIT-012: Keep migration handling fail-closed and source-controlled instead
 * of allowing destructive fallback.
 */
internal object SurvivalDatabaseMigrations {
    val ALL: Array<Migration> = arrayOf(
        object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `radio_favorites`")
                db.execSQL("DROP TABLE IF EXISTS `radio_recordings`")
            }
        },
        object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `saved_locations` ADD COLUMN `category` TEXT NOT NULL DEFAULT ''",
                )
            }
        },
        object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_peers` (
                        `peerId` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `alias` TEXT,
                        `transportType` TEXT NOT NULL,
                        `publicKeyBytes` BLOB,
                        `firstSeenAtMs` INTEGER NOT NULL,
                        `lastSeenAtMs` INTEGER NOT NULL,
                        `trustState` TEXT NOT NULL,
                        `isNearby` INTEGER NOT NULL,
                        `capabilities` TEXT,
                        PRIMARY KEY(`peerId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_conversations` (
                        `conversationId` TEXT NOT NULL,
                        `peerId` TEXT NOT NULL,
                        `displayLabel` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        `unreadCount` INTEGER NOT NULL,
                        `lastMessagePreview` TEXT,
                        `lastMessageAtMs` INTEGER,
                        `isArchived` INTEGER NOT NULL,
                        `isMuted` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `messageId` TEXT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `recipientId` TEXT,
                        `body` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `receivedAtMs` INTEGER,
                        `status` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `transportType` TEXT,
                        `isRelayed` INTEGER NOT NULL,
                        `hopCount` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `errorMessage` TEXT,
                        FOREIGN KEY(`conversationId`) REFERENCES `mesh_conversations`(`conversationId`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mesh_messages_conversationId` ON `mesh_messages` (`conversationId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mesh_messages_messageId` ON `mesh_messages` (`messageId`)")
            }
        },
        object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_conversations_new` (
                        `conversationId` TEXT NOT NULL,
                        `peerId` TEXT,
                        `conversationType` TEXT NOT NULL DEFAULT 'DIRECT',
                        `threadKey` TEXT,
                        `displayLabel` TEXT NOT NULL,
                        `transportHint` TEXT,
                        `securityMode` TEXT NOT NULL DEFAULT 'PLAINTEXT',
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        `unreadCount` INTEGER NOT NULL,
                        `lastMessagePreview` TEXT,
                        `lastMessageAtMs` INTEGER,
                        `isArchived` INTEGER NOT NULL,
                        `isMuted` INTEGER NOT NULL,
                        PRIMARY KEY(`conversationId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `mesh_conversations_new` (
                        `conversationId`,
                        `peerId`,
                        `conversationType`,
                        `threadKey`,
                        `displayLabel`,
                        `transportHint`,
                        `securityMode`,
                        `createdAtMs`,
                        `updatedAtMs`,
                        `unreadCount`,
                        `lastMessagePreview`,
                        `lastMessageAtMs`,
                        `isArchived`,
                        `isMuted`
                    )
                    SELECT
                        `conversationId`,
                        `peerId`,
                        'DIRECT',
                        NULL,
                        `displayLabel`,
                        'BLE',
                        'PLAINTEXT',
                        `createdAtMs`,
                        `updatedAtMs`,
                        `unreadCount`,
                        `lastMessagePreview`,
                        `lastMessageAtMs`,
                        `isArchived`,
                        `isMuted`
                    FROM `mesh_conversations`
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_messages_backup` AS
                    SELECT * FROM `mesh_messages`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `mesh_messages`")
                db.execSQL("DROP TABLE `mesh_conversations`")
                db.execSQL("ALTER TABLE `mesh_conversations_new` RENAME TO `mesh_conversations`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `messageId` TEXT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `senderId` TEXT NOT NULL,
                        `recipientId` TEXT,
                        `body` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `receivedAtMs` INTEGER,
                        `status` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `transportType` TEXT,
                        `isRelayed` INTEGER NOT NULL,
                        `hopCount` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `errorMessage` TEXT,
                        FOREIGN KEY(`conversationId`) REFERENCES `mesh_conversations`(`conversationId`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `mesh_messages` (
                        `id`,
                        `messageId`,
                        `conversationId`,
                        `senderId`,
                        `recipientId`,
                        `body`,
                        `createdAtMs`,
                        `receivedAtMs`,
                        `status`,
                        `direction`,
                        `transportType`,
                        `isRelayed`,
                        `hopCount`,
                        `retryCount`,
                        `errorMessage`
                    )
                    SELECT
                        `id`,
                        `messageId`,
                        `conversationId`,
                        `senderId`,
                        `recipientId`,
                        `body`,
                        `createdAtMs`,
                        `receivedAtMs`,
                        `status`,
                        `direction`,
                        `transportType`,
                        `isRelayed`,
                        `hopCount`,
                        `retryCount`,
                        `errorMessage`
                    FROM `mesh_messages_backup`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `mesh_messages_backup`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mesh_messages_conversationId` ON `mesh_messages` (`conversationId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mesh_messages_messageId` ON `mesh_messages` (`messageId`)")
            }
        },
        object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `contactState` TEXT NOT NULL DEFAULT 'DISCOVERED'")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `contactColor` TEXT")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `addedVia` TEXT")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `signalRssi` INTEGER")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `signalQuality` TEXT NOT NULL DEFAULT 'Unknown'")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `locationSharingEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `pathTrackingEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `lastLatitude` REAL")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `lastLongitude` REAL")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `lastLocationAccuracyMeters` REAL")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `lastLocationAltitudeMeters` REAL")
                db.execSQL("ALTER TABLE `mesh_peers` ADD COLUMN `lastLocationAtMs` INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mesh_path_points` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `peerId` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `accuracyMeters` REAL,
                        `altitudeMeters` REAL,
                        `capturedAtMs` INTEGER NOT NULL,
                        `receivedAtMs` INTEGER NOT NULL,
                        `isLocalUser` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_mesh_path_points_peerId` ON `mesh_path_points` (`peerId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mesh_path_points_peerId_capturedAtMs` ON `mesh_path_points` (`peerId`, `capturedAtMs`)")
            }
        },
    )
}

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
                db.execSQL("DROP TABLE `mesh_conversations`")
                db.execSQL("ALTER TABLE `mesh_conversations_new` RENAME TO `mesh_conversations`")
            }
        },
    )
}

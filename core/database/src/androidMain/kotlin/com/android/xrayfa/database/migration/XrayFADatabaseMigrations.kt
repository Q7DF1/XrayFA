package com.android.xrayfa.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS Link")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS Node (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                protocolPrefix TEXT NOT NULL,
                address TEXT NOT NULL,
                port INTEGER NOT NULL,
                selected INTEGER NOT NULL,
                remark TEXT,
                subscriptionId INTEGER NOT NULL,
                url TEXT NOT NULL,
                countryISO TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS Link")
        db.execSQL("ALTER TABLE Node ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE Node ADD COLUMN jsonData TEXT")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS Link")
        db.execSQL("ALTER TABLE Node ADD COLUMN isPreNode INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE Node ADD COLUMN isNextNode INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN preNodeId INTEGER NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN nextNodeId INTEGER NOT NULL DEFAULT -1")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Node ADD COLUMN muxSettings TEXT")
        db.execSQL("ALTER TABLE Node ADD COLUMN preNodeId INTEGER")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Subscription ADD COLUMN uploadBytes INTEGER")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN downloadBytes INTEGER")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN totalBytes INTEGER")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN expireEpochSeconds INTEGER")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN webPageUrl TEXT")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN supportUrl TEXT")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN announce TEXT")
        db.execSQL("ALTER TABLE Subscription ADD COLUMN updateIntervalHours INTEGER")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS index_Node_subscriptionId ON Node(subscriptionId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_Node_favorite ON Node(favorite)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_Node_selected ON Node(selected)")
    }
}

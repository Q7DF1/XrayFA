package com.android.xrayfa.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.android.xrayfa.common.IosPlatformConstants
import com.android.xrayfa.database.dao.NodeDao
import com.android.xrayfa.database.dao.SubscriptionDao
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

object IosXrayDatabaseFactory {

    private const val DATABASE_NAME = "xrayfa_database"

    private val migration5To6 = object : Migration(5, 6) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE Node ADD COLUMN muxSettings TEXT")
            connection.execSQL("ALTER TABLE Node ADD COLUMN preNodeId INTEGER")
        }
    }

    private val migration6To7 = object : Migration(6, 7) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN uploadBytes INTEGER")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN downloadBytes INTEGER")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN totalBytes INTEGER")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN expireEpochSeconds INTEGER")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN webPageUrl TEXT")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN supportUrl TEXT")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN announce TEXT")
            connection.execSQL("ALTER TABLE Subscription ADD COLUMN updateIntervalHours INTEGER")
        }
    }

    private val migration4To5 = object : Migration(4, 5) {
        override fun migrate(connection: SQLiteConnection) {
            connection.execSQL("CREATE INDEX IF NOT EXISTS index_Node_subscriptionId ON Node(subscriptionId)")
            connection.execSQL("CREATE INDEX IF NOT EXISTS index_Node_favorite ON Node(favorite)")
            connection.execSQL("CREATE INDEX IF NOT EXISTS index_Node_selected ON Node(selected)")
        }
    }

    private val database: XrayFADatabase by lazy { buildDatabase() }

    fun getDatabase(): XrayFADatabase = database

    fun getNodeDao(): NodeDao = database.NodeDao()

    fun getSubscriptionDao(): SubscriptionDao = database.SubscriptionDao()

    private fun buildDatabase(): XrayFADatabase {
        return Room.databaseBuilder<XrayFADatabase>(
            name = databasePath(),
        )
            .addMigrations(migration4To5, migration5To6, migration6To7)
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun databasePath(): String {
        return "${appGroupOrDocumentsDirectory()}/$DATABASE_NAME"
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun appGroupOrDocumentsDirectory(): String {
        val appGroupDir = NSFileManager.defaultManager
            .containerURLForSecurityApplicationGroupIdentifier(IosPlatformConstants.APP_GROUP_ID)
            ?.path
        if (appGroupDir != null) {
            return appGroupDir
        }
        return NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )!!.path!!
    }
}

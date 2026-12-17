package com.android.xrayfa.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.android.xrayfa.database.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {

    @Query("SELECT * FROM subscription")
    fun getALLSubscriptions(): Flow<List<SubscriptionEntity>>

    @Insert
    suspend fun addSubscription(subscription: SubscriptionEntity): Long

    @Delete
    suspend fun deleteSubscription(subscription: SubscriptionEntity)

    @Update
    suspend fun updateSubscription(subscription: SubscriptionEntity)

    @Query("SELECT * FROM subscription WHERE id = :id")
    fun selectSubscriptionById(id: Int): Flow<SubscriptionEntity?>

    @Query(
        """
        UPDATE Subscription
        SET uploadBytes = :uploadBytes,
            downloadBytes = :downloadBytes,
            totalBytes = :totalBytes,
            expireEpochSeconds = :expireEpochSeconds,
            webPageUrl = :webPageUrl,
            supportUrl = :supportUrl,
            announce = :announce,
            updateIntervalHours = :updateIntervalHours
        WHERE id = :id AND TRIM(url) = :expectedUrl
        """,
    )
    suspend fun updateSubscriptionMetaIfUrlMatches(
        id: Int,
        expectedUrl: String,
        uploadBytes: Long?,
        downloadBytes: Long?,
        totalBytes: Long?,
        expireEpochSeconds: Long?,
        webPageUrl: String?,
        supportUrl: String?,
        announce: String?,
        updateIntervalHours: Int?,
    ): Int
}

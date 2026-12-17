package com.android.xrayfa.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Subscription")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = -1,
    val mark: String,
    val url: String,
    val preNodeId: Int = -1,
    val nextNodeId: Int = -1,
    val isAutoUpdate: Boolean = false,
    val uploadBytes: Long? = null,
    val downloadBytes: Long? = null,
    val totalBytes: Long? = null,
    val expireEpochSeconds: Long? = null,
    val webPageUrl: String? = null,
    val supportUrl: String? = null,
    val announce: String? = null,
    val updateIntervalHours: Int? = null,
)

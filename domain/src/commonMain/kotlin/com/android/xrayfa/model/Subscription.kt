package com.android.xrayfa.model

/**
 * Subscription metadata — platform-neutral domain model.
 * Room [com.android.xrayfa.database.entity.SubscriptionEntity] maps at the app data boundary.
 */
data class Subscription(
    val id: Int = -1,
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
) {
    val hasUserInfo: Boolean
        get() = uploadBytes != null || downloadBytes != null || totalBytes != null || expireEpochSeconds != null

    val usedBytes: Long
        get() = (uploadBytes ?: 0L).coerceAtLeast(0L) + (downloadBytes ?: 0L).coerceAtLeast(0L)

    val hasMetadata: Boolean
        get() = hasUserInfo ||
            !webPageUrl.isNullOrBlank() ||
            !supportUrl.isNullOrBlank() ||
            !announce.isNullOrBlank()

    fun withMeta(meta: SubscriptionMeta): Subscription = copy(
        uploadBytes = meta.userInfo?.upload,
        downloadBytes = meta.userInfo?.download,
        totalBytes = meta.userInfo?.total,
        expireEpochSeconds = meta.userInfo?.expire,
        webPageUrl = meta.profileWebPageUrl?.trim()?.takeIf { it.isNotEmpty() },
        supportUrl = meta.supportUrl?.trim()?.takeIf { it.isNotEmpty() },
        announce = meta.announce?.trim()?.takeIf { it.isNotEmpty() },
        updateIntervalHours = meta.profileUpdateIntervalHours,
    )

    fun clearMeta(): Subscription = copy(
        uploadBytes = null,
        downloadBytes = null,
        totalBytes = null,
        expireEpochSeconds = null,
        webPageUrl = null,
        supportUrl = null,
        announce = null,
        updateIntervalHours = null,
    )
}

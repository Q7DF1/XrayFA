package com.android.xrayfa.network

import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.model.SubscriptionMeta
import com.android.xrayfa.model.SubscriptionUserInfo

object SubscriptionHeaderParser {

    private const val PREFIX_BASE64 = "base64:"

    private const val HEADER_ANNOUNCE = "Announce"
    private const val HEADER_PROFILE_TITLE = "Profile-Title"
    private const val HEADER_PROFILE_UPDATE_INTERVAL = "Profile-Update-Interval"
    private const val HEADER_PROFILE_WEB_PAGE_URL = "Profile-Web-Page-Url"
    private const val HEADER_ROUTING = "Routing"
    private const val HEADER_ROUTING_ENABLE = "Routing-Enable"
    private const val HEADER_SUBSCRIPTION_USERINFO = "Subscription-Userinfo"
    private const val HEADER_SUPPORT_URL = "Support-Url"
    private const val HEADER_X_SERVED_BY = "X-Served-By"

    fun decodeBase64Header(value: String): String {
        val trimmed = value.trim()
        if (!trimmed.startsWith(PREFIX_BASE64, ignoreCase = true)) return trimmed
        return try {
            val encoded = trimmed.substring(PREFIX_BASE64.length).trim()
            Base64Compat.decodeFlexible(encoded).decodeToString()
        } catch (_: Exception) {
            trimmed
        }
    }

    fun parseSubscriptionUserInfo(header: String): SubscriptionUserInfo? {
        return try {
            val map = parseKeyValue(header)
            val upload = map["upload"]?.toLongOrNull()
            val download = map["download"]?.toLongOrNull()
            val total = map["total"]?.toLongOrNull()
            val expire = map["expire"]?.toLongOrNull()
            if (upload == null && download == null && total == null && expire == null) {
                return null
            }
            SubscriptionUserInfo(
                upload = upload ?: 0L,
                download = download ?: 0L,
                total = total ?: 0L,
                expire = expire,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseSubscriptionMeta(headers: Map<String, List<String>>): SubscriptionMeta {
        val lowerHeaders = headers.entries.associate { (k, v) -> k.lowercase() to v }
        fun header(name: String): String? = lowerHeaders[name.lowercase()]?.firstOrNull()

        val userInfoHeader = header(HEADER_SUBSCRIPTION_USERINFO)
        return SubscriptionMeta(
            announce = header(HEADER_ANNOUNCE)?.let(::decodeBase64Header),
            profileTitle = header(HEADER_PROFILE_TITLE)?.let(::decodeBase64Header),
            profileUpdateIntervalHours = header(HEADER_PROFILE_UPDATE_INTERVAL)?.trim()?.toIntOrNull(),
            profileWebPageUrl = header(HEADER_PROFILE_WEB_PAGE_URL),
            routing = header(HEADER_ROUTING),
            routingEnable = header(HEADER_ROUTING_ENABLE)?.trim()?.lowercase()?.toBooleanStrictOrNull(),
            supportUrl = header(HEADER_SUPPORT_URL),
            servedBy = header(HEADER_X_SERVED_BY),
            userInfo = userInfoHeader?.let(::parseSubscriptionUserInfo),
        )
    }

    private fun parseKeyValue(header: String): Map<String, String> =
        header.split(";")
            .map { it.trim() }
            .filter { it.contains("=") }
            .associate {
                val (key, value) = it.split("=", limit = 2)
                key.trim().lowercase() to value.trim()
            }
}

package com.android.xrayfa.model

import com.android.xrayfa.common.utils.UrlCodec
import com.android.xrayfa.common.utils.ShareLinkCleaner
import com.android.xrayfa.config.XDriveForm
import com.android.xrayfa.config.XDriveShareLink
import com.android.xrayfa.config.JsonConfigError
import com.android.xrayfa.config.JsonConfigException

const val JSON_CONFIG_PREFIX = "json-config"
val Node.isJsonConfig: Boolean get() = protocolPrefix == JSON_CONFIG_PREFIX
/** An app-created VLESS node backed by local JSON; global JSON imports stay generic. */
val Node.isManagedXDrive: Boolean get() = isJsonConfig && url.substringAfter("://").substringBefore('?').startsWith("xdrive-")
/** All export paths use this allowlisted projection rather than a local JSON identifier. */
fun Node.configurationShareLink(): String? = when {
    isManagedXDrive -> jsonData?.let { XDriveShareLink.fromJson(it, remark) }
    !isJsonConfig && jsonData == null -> ShareLinkCleaner.cleanUrlForSharing(url)
    else -> null
}
val Node.canShareConfiguration: Boolean get() = configurationShareLink() != null
val Node.requiresXDriveSetup: Boolean
    get() {
        if (!isManagedXDrive) return false
        val form = XDriveForm.fromJson(jsonData.orEmpty())
        return form == null || form.issue() != null
    }
fun Node.requireXDriveReady() {
    if (requiresXDriveSetup) throw JsonConfigException(JsonConfigError.XDRIVE_SETUP_REQUIRED)
}
private fun Node.jsonQueryParam(key: String): String? {
    if (!isJsonConfig) return null
    val query = url.substringAfter('?', "").substringBefore('#')
    if (query.isEmpty()) return null
    return query.split('&').firstNotNullOfOrNull { segment ->
        val idx = segment.indexOf('=')
        if (idx > 0 && segment.substring(0, idx) == key) {
            segment.substring(idx + 1).takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }
}

val Node.jsonInboundTag: String?
    get() = jsonQueryParam("inbound")?.let { runCatching { UrlCodec.decode(it) }.getOrNull() }

val Node.jsonFollowAppRouting: Boolean
    get() = isJsonConfig && !isManagedXDrive && jsonQueryParam("routing") == "app"

val Node.jsonFollowAppDns: Boolean
    get() = !isJsonConfig || isManagedXDrive || jsonQueryParam("dns") != "custom"

fun jsonConfigIdentifier(
    id: String,
    inboundTag: String?,
    followAppRouting: Boolean = false,
    followAppDns: Boolean = true,
): String {
    val params = buildList {
        inboundTag?.takeIf { it.isNotBlank() }?.let { add("inbound=${UrlCodec.encode(it)}") }
        if (followAppRouting) add("routing=app")
        if (!followAppDns) add("dns=custom")
    }
    return "$JSON_CONFIG_PREFIX://$id" + if (params.isEmpty()) "" else "?${params.joinToString("&")}"
}

package com.android.xrayfa.common.utils

import com.android.xrayfa.common.json.AppJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

data class SanitizedShareLink(
    val url: String,
    val strippedAllowInsecure: Boolean,
)

/**
 * Strips legacy TLS-verification-skip parameters (`allowInsecure`, `insecure`,
 * `skip-cert-verify`) from share links during import or sharing.
 */
object ShareLinkCleaner {
    private val LEGACY_INSECURE_TLS_KEYS = setOf("allowinsecure", "insecure", "skip-cert-verify")
    private val TRUTHY_VALUES = setOf("1", "true")

    fun isLegacyInsecureTlsKey(key: String): Boolean =
        key.trim().lowercase() in LEGACY_INSECURE_TLS_KEYS

    /**
     * Strips deprecated TLS-verification-skip parameters (`allowInsecure`, `insecure`,
     * `skip-cert-verify`, case-insensitive) when they are set to a truthy value (`1` or `true`).
     * Xray-core rejects `allowInsecure: true`, so imported links drop these keys and
     * always run with `allowInsecure = false`.
     */
    fun stripLegacyAllowInsecure(url: String): SanitizedShareLink =
        rewriteShareLink(url) { key, value ->
            isLegacyInsecureTlsKey(key) && value.trim().lowercase() in TRUTHY_VALUES
        }

    /**
     * Strips personal-preference / legacy TLS-skip keys so a shared node URL
     * does not leak TLS-verification-skip settings.
     */
    fun cleanUrlForSharing(url: String): String =
        rewriteShareLink(url) { key, value ->
            val normalizedKey = key.trim().lowercase()
            normalizedKey == "allowinsecure" ||
                (normalizedKey in LEGACY_INSECURE_TLS_KEYS && value.trim().lowercase() in TRUTHY_VALUES)
        }.url

    private fun rewriteShareLink(
        rawUrl: String,
        shouldStrip: (key: String, value: String) -> Boolean,
    ): SanitizedShareLink {
        val url = rawUrl.trim()
        return try {
            val scheme = url.substringBefore("://", "").lowercase()
            when (scheme) {
                "vmess" -> rewriteVmess(url, shouldStrip)
                "vless", "trojan", "hysteria2", "hy2" -> rewriteUri(url, shouldStrip)
                else -> SanitizedShareLink(url, strippedAllowInsecure = false)
            }
        } catch (_: Exception) {
            SanitizedShareLink(url, strippedAllowInsecure = false)
        }
    }

    private fun rewriteVmess(
        url: String,
        shouldStrip: (key: String, value: String) -> Boolean,
    ): SanitizedShareLink {
        val schemePrefix = url.substringBefore("://") + "://"
        val encoded = url.substring(schemePrefix.length)
        val decoded = Base64Compat.decodeFlexible(encoded).decodeToString()
        val obj = AppJson.parseToJsonElement(decoded).jsonObject
        var stripped = false
        val cleaned: JsonObject = buildJsonObject {
            obj.forEach { (key, value) ->
                val primitiveValue = (value as? JsonPrimitive)?.content.orEmpty()
                if (shouldStrip(key, primitiveValue)) {
                    stripped = true
                } else {
                    put(key, value)
                }
            }
        }
        if (!stripped) return SanitizedShareLink(url, strippedAllowInsecure = false)
        val cleanedEncoded = Base64Compat.encode(cleaned.toString().encodeToByteArray())
        return SanitizedShareLink("$schemePrefix$cleanedEncoded", strippedAllowInsecure = true)
    }

    private fun rewriteUri(
        url: String,
        shouldStrip: (key: String, value: String) -> Boolean,
    ): SanitizedShareLink {
        val hashIndex = url.indexOf('#')
        val mainPart = if (hashIndex >= 0) url.substring(0, hashIndex) else url
        val fragment = if (hashIndex >= 0) url.substring(hashIndex) else ""

        val queryIndex = mainPart.indexOf('?')
        if (queryIndex < 0) return SanitizedShareLink(url, strippedAllowInsecure = false)

        val base = mainPart.substring(0, queryIndex)
        val query = mainPart.substring(queryIndex + 1)
        var stripped = false
        val keptParams = buildList {
            for (pair in query.split('&')) {
                if (pair.isEmpty()) continue
                val eqIndex = pair.indexOf('=')
                val rawKey = if (eqIndex >= 0) pair.substring(0, eqIndex) else pair
                val rawValue = if (eqIndex >= 0) pair.substring(eqIndex + 1) else ""
                val decodedKey = runCatching { UrlCodec.decode(rawKey) }.getOrDefault(rawKey)
                val decodedValue = runCatching { UrlCodec.decode(rawValue) }.getOrDefault(rawValue)
                if (shouldStrip(decodedKey, decodedValue)) {
                    stripped = true
                } else {
                    add(pair)
                }
            }
        }
        if (!stripped) return SanitizedShareLink(url, strippedAllowInsecure = false)
        val cleanedUrl = if (keptParams.isEmpty()) {
            "$base$fragment"
        } else {
            "$base?${keptParams.joinToString("&")}$fragment"
        }
        return SanitizedShareLink(cleanedUrl, strippedAllowInsecure = true)
    }
}

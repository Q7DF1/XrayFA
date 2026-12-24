package com.android.xrayfa.config

import com.android.xrayfa.common.config.DnsDefaults
import kotlinx.serialization.json.*

enum class JsonConfigError {
    INVALID_JSON,
    TOO_LARGE,
    INVALID_CONFIG,
    MISSING_OUTBOUNDS,
    DUPLICATE_KEY,
    TOO_DEEP,
    INBOUND_REQUIRED,
    CONFLICT,
    EXTERNAL_FILE,
    XDRIVE_SETUP_REQUIRED,
}

class JsonConfigException(
    val reason: JsonConfigError,
    val detail: String? = null,
) : IllegalArgumentException(reason.name)

data class JsonDraftAnalysis(
    val inboundTags: List<String> = emptyList(),
    val canWrapSingleOutbound: Boolean = false,
    val parsed: Boolean = false,
)

data class JsonVpnTransport(
    val nativeTun: Boolean = false,
    val socksPort: Int = 10808,
    val socksUser: String = "",
    val socksCredential: String = "",
    val mtu: Int = 1500,
    val dnsOverHttpsEnabled: Boolean = true,
    val dohServers: List<String> = DnsDefaults.dohServers,
    val udpDnsServers: List<String> = DnsDefaults.udpDnsServers,
    val ipV6Enabled: Boolean = false,
)

object JsonVpnConfig {
    const val MAX_BYTES = 1024 * 1024
    const val VPN_DNS = "198.18.0.1"
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val prettyJson = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }
    private val offsetRegex = Regex("""offset\s+(\d+)""", RegexOption.IGNORE_CASE)
    private val inboundOnlyKeys = setOf("listen", "port", "sniffing", "allocate")
    private val inboundOnlyProtocols = setOf("tun", "dokodemo-door", "mixed")

    private fun fail(reason: JsonConfigError, detail: String? = null): Nothing =
        throw JsonConfigException(reason, detail)

    private fun offsetToLineCol(input: String, offset: Int): String {
        val clamped = offset.coerceIn(0, input.length)
        var line = 1
        var col = 1
        for (idx in 0 until clamped) {
            if (input[idx] == '\n') {
                line++
                col = 1
            } else {
                col++
            }
        }
        return "$line:$col"
    }

    private fun extractOffsetDetail(input: String, message: String?): String? {
        val offset = message?.let { offsetRegex.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() } ?: return null
        return offsetToLineCol(input, offset)
    }

    private fun scanStructure(input: String, rejectDuplicates: Boolean = true) {
        if (input.length > MAX_BYTES || input.encodeToByteArray().size > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        // Track object keys before the JSON tree parser can discard duplicates.
        val scopes = mutableListOf<MutableSet<String>?>()
        var i = 0
        while (i < input.length) {
            when (input[i]) {
                '{', '[' -> {
                    scopes.add(if (input[i] == '{' && rejectDuplicates) mutableSetOf() else null)
                    if (scopes.size > 64) fail(JsonConfigError.TOO_DEEP)
                }
                '}', ']' -> if (scopes.isNotEmpty()) scopes.removeAt(scopes.lastIndex)
                '"' -> {
                    val start = i++
                    while (i < input.length && input[i] != '"') {
                        if (input[i] == '\\') i++
                        i++
                    }
                    if (i >= input.length) fail(JsonConfigError.INVALID_JSON, offsetToLineCol(input, start))
                    if (rejectDuplicates) {
                        var next = i + 1
                        while (next < input.length && input[next].isWhitespace()) next++
                        if (next < input.length && input[next] == ':') {
                            val key = try {
                                Json.decodeFromString<String>(input.substring(start, i + 1))
                            } catch (e: Exception) {
                                fail(JsonConfigError.INVALID_JSON, offsetToLineCol(input, start))
                            }
                            if (scopes.lastOrNull()?.add(key) == false) {
                                fail(JsonConfigError.DUPLICATE_KEY, key.take(64))
                            }
                        }
                    }
                }
            }
            i++
        }
    }

    private fun isOutboundCandidate(obj: JsonObject): Boolean {
        val protocol = obj.string("protocol")?.trim()?.lowercase()?.takeIf(String::isNotBlank) ?: return false
        if (protocol in inboundOnlyProtocols) return false
        if (inboundOnlyKeys.any(obj::containsKey)) return false
        return true
    }

    private fun isManagementInbound(obj: JsonObject): Boolean {
        val protocol = obj.string("protocol")?.trim()?.lowercase()
        val tag = obj.string("tag")?.trim()?.lowercase()
        return protocol == "dokodemo-door" || tag == "api"
    }

    fun inspect(text: String): JsonObject {
        if (text.length > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        val input = text.removePrefix("\uFEFF")
        scanStructure(input, rejectDuplicates = true)
        val root = try {
            Json.parseToJsonElement(input) as? JsonObject
        } catch (e: Exception) {
            fail(JsonConfigError.INVALID_JSON, extractOffsetDetail(input, e.message))
        } ?: fail(JsonConfigError.INVALID_CONFIG)
        val outbounds = root["outbounds"] as? JsonArray ?: fail(JsonConfigError.MISSING_OUTBOUNDS)
        if (outbounds.isEmpty()) fail(JsonConfigError.MISSING_OUTBOUNDS)
        if (outbounds.any { it !is JsonObject || it.string("protocol").isNullOrBlank() }) fail(JsonConfigError.INVALID_CONFIG)
        for (name in listOf("inbounds", "outbounds")) {
            val entries = root[name] as? JsonArray ?: if (root[name] == null) continue else fail(JsonConfigError.INVALID_CONFIG)
            if (entries.any { it !is JsonObject }) fail(JsonConfigError.INVALID_CONFIG)
            val seen = mutableSetOf<String>()
            entries.mapNotNull { (it as JsonObject).string("tag") }.forEach { tag ->
                if (!seen.add(tag)) fail(JsonConfigError.CONFLICT, tag.take(64))
            }
        }
        fun checkFiles(element: JsonElement) {
            when (element) {
                is JsonObject -> element.forEach { (key, value) ->
                    if (key in setOf("certificateFile", "keyFile", "dhparam", "configFile") && value is JsonPrimitive && value.content.isNotBlank()) {
                        fail(JsonConfigError.EXTERNAL_FILE, key)
                    }
                    if (key == "log" && value is JsonObject) {
                        for (logKey in listOf("access", "error")) {
                            if (value.string(logKey)?.let { v -> v.isNotBlank() && v != "none" } == true) {
                                fail(JsonConfigError.EXTERNAL_FILE, "log.$logKey")
                            }
                        }
                    }
                    checkFiles(value)
                }
                is JsonArray -> element.forEach(::checkFiles)
                else -> Unit
            }
        }
        checkFiles(root)
        if (root["routing"] != null && root["routing"] !is JsonObject) fail(JsonConfigError.INVALID_CONFIG)
        if (root["dns"] != null && root["dns"] !is JsonObject) fail(JsonConfigError.INVALID_CONFIG)
        if (root["stats"] != null && root["stats"] !is JsonObject) fail(JsonConfigError.INVALID_CONFIG)
        return root
    }

    fun analyzeDraft(text: String): JsonDraftAnalysis {
        if (text.isBlank() || text.length > MAX_BYTES) return JsonDraftAnalysis()
        val input = text.removePrefix("\uFEFF")
        return runCatching {
            scanStructure(input, rejectDuplicates = false)
            when (val element = Json.parseToJsonElement(input)) {
                is JsonObject -> {
                    val tags = (element["inbounds"] as? JsonArray).orEmpty()
                        .mapNotNull { it as? JsonObject }
                        .filterNot(::isManagementInbound)
                        .mapNotNull { it.string("tag")?.takeIf(String::isNotBlank) }
                        .distinct()
                    val wrappable = !element.containsKey("outbounds") && isOutboundCandidate(element)
                    JsonDraftAnalysis(inboundTags = tags, canWrapSingleOutbound = wrappable, parsed = true)
                }
                is JsonArray -> {
                    val wrappable = element.isNotEmpty() && element.all { it is JsonObject && isOutboundCandidate(it) }
                    JsonDraftAnalysis(canWrapSingleOutbound = wrappable, parsed = true)
                }
                else -> JsonDraftAnalysis(parsed = true)
            }
        }.getOrDefault(JsonDraftAnalysis())
    }

    fun inboundTags(text: String): List<String> = analyzeDraft(text).inboundTags

    fun formatPretty(text: String): String {
        if (text.length > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        val input = text.removePrefix("\uFEFF")
        scanStructure(input, rejectDuplicates = true)
        val element = try {
            Json.parseToJsonElement(input)
        } catch (e: Exception) {
            fail(JsonConfigError.INVALID_JSON, extractOffsetDetail(input, e.message))
        }
        return prettyJson.encodeToString(JsonElement.serializer(), element)
    }

    fun wrapOutboundSnippet(text: String): String {
        if (text.length > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        val input = text.removePrefix("\uFEFF")
        scanStructure(input, rejectDuplicates = true)
        val element = try {
            Json.parseToJsonElement(input)
        } catch (e: Exception) {
            fail(JsonConfigError.INVALID_JSON, extractOffsetDetail(input, e.message))
        }
        val wrapped = when {
            element is JsonObject && !element.containsKey("outbounds") && isOutboundCandidate(element) ->
                buildJsonObject { putJsonArray("outbounds") { add(element) } }
            element is JsonArray && element.isNotEmpty() && element.all { it is JsonObject && isOutboundCandidate(it) } ->
                buildJsonObject { put("outbounds", element) }
            else -> fail(JsonConfigError.INVALID_CONFIG)
        }
        return prettyJson.encodeToString(JsonElement.serializer(), wrapped)
    }

    fun prepare(text: String, transport: JsonVpnTransport, inboundTag: String? = null): String {
        if (!transport.nativeTun && transport.socksPort !in 1..65535) fail(JsonConfigError.CONFLICT, transport.socksPort.toString())
        val source = inspect(text)
        val originalInbounds = (source["inbounds"] as? JsonArray).orEmpty().map { it as JsonObject }
        val routing = (source["routing"] as? JsonObject) ?: JsonObject(emptyMap())
        val rules = (routing["rules"] as? JsonArray) ?: if (routing["rules"] == null) JsonArray(emptyList()) else fail(JsonConfigError.INVALID_CONFIG)
        if (rules.any { it !is JsonObject }) fail(JsonConfigError.INVALID_CONFIG)
        val referencedClientRuleTags = rules
            .map { it as JsonObject }
            .filterNot { it.string("outboundTag")?.equals("api", ignoreCase = true) == true }
            .flatMap { rule ->
                (rule["inboundTag"] as? JsonArray).orEmpty()
                    .mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.takeIf(String::isNotBlank) }
            }
            .toSet()
        val matchedRuleTags = originalInbounds
            .filterNot(::isManagementInbound)
            .mapNotNull { it.string("tag")?.takeIf(String::isNotBlank) }
            .filter { it in referencedClientRuleTags }

        val selected = inboundTag?.takeIf { it.isNotBlank() }
        val adoptedIndex: Int?
        val adoptedTag: String?
        if (selected != null) {
            val idx = originalInbounds.indexOfFirst { it.string("tag") == selected }
            if (idx < 0 || originalInbounds[idx].string("tag")?.equals("api", ignoreCase = true) == true) {
                fail(JsonConfigError.INBOUND_REQUIRED, selected.take(64))
            }
            adoptedIndex = idx
            adoptedTag = selected
        } else if (matchedRuleTags.size == 1) {
            val autoTag = matchedRuleTags.single()
            adoptedIndex = originalInbounds.indexOfFirst { it.string("tag") == autoTag }
            adoptedTag = autoTag
        } else if (matchedRuleTags.size > 1) {
            fail(JsonConfigError.INBOUND_REQUIRED, matchedRuleTags.joinToString(", ").take(128))
        } else {
            val tunIndices = originalInbounds.mapIndexedNotNull { idx, obj ->
                idx.takeIf { obj.string("protocol")?.equals("tun", ignoreCase = true) == true }
            }
            if (tunIndices.size == 1) {
                adoptedIndex = tunIndices.single()
                adoptedTag = originalInbounds[adoptedIndex].string("tag")?.takeIf(String::isNotBlank)
            } else {
                adoptedIndex = null
                adoptedTag = null
            }
        }

        val allTags = originalInbounds.mapNotNull { it.string("tag") }.toMutableSet()
        (source["outbounds"] as JsonArray).forEach { (it as JsonObject).string("tag")?.let(allTags::add) }
        fun unique(base: String): String {
            var tag = base
            var suffix = 0
            while (tag in allTags) tag = "$base-${++suffix}"
            allTags.add(tag)
            return tag
        }
        val tag = adoptedTag ?: unique("xrayfa-vpn")
        val others = originalInbounds.filterIndexed { idx, _ -> idx != adoptedIndex }
        if (others.any { it.string("protocol")?.equals("tun", ignoreCase = true) == true }) fail(JsonConfigError.CONFLICT, "tun")
        if (!transport.nativeTun && others.any {
                (it["port"] as? JsonPrimitive)?.content?.split(',')?.any { range ->
                    val parts = range.trim().split('-')
                    val start = parts.firstOrNull()?.toIntOrNull()
                    val end = parts.lastOrNull()?.toIntOrNull()
                    start != null && end != null && transport.socksPort in start..end
                } == true &&
                    it.string("listen").let { host -> host.isNullOrBlank() || host in listOf("0.0.0.0", "127.0.0.1", "::", "::1", "localhost") }
            }) fail(JsonConfigError.CONFLICT, transport.socksPort.toString())
        val original = adoptedIndex?.let { originalInbounds[it] }.orEmpty()
        // The app owns this transport. Keep routing identity and sniffing, but
        // never carry TLS/WebSocket socket settings into the local VPN inbound.
        val inbound = JsonObject((original - setOf("listen", "streamSettings", "allocate")) + buildJsonObject {
            put("tag", tag)
            if (transport.nativeTun) {
                put("protocol", "tun")
                put("port", 0)
                putJsonObject("settings") { put("name", "xray0"); put("MTU", transport.mtu); put("userLevel", 8) }
            } else {
                put("listen", "127.0.0.1")
                put("port", transport.socksPort)
                put("protocol", "socks")
                putJsonObject("settings") {
                    put("udp", true)
                    put("auth", if (transport.socksUser.isNotBlank() && transport.socksCredential.isNotBlank()) "password" else "noauth")
                    if (transport.socksUser.isNotBlank() && transport.socksCredential.isNotBlank()) putJsonArray("accounts") {
                        addJsonObject { put("user", transport.socksUser); put("pass", transport.socksCredential) }
                    }
                }
            }
        })
        val dnsTag = unique("xrayfa-dns")
        val dnsOutbound = buildJsonObject { put("protocol", "dns"); put("tag", dnsTag) }
        val dnsRule = buildJsonObject {
            put("type", "field")
            putJsonArray("inboundTag") { add(tag) }
            putJsonArray("ip") { add(VPN_DNS) }
            put("port", "53")
            put("outboundTag", dnsTag)
        }
        val runtime = source.toMutableMap()
        runtime["inbounds"] = JsonArray(listOf(inbound) + others)
        runtime["outbounds"] = JsonArray((source["outbounds"] as JsonArray) + dnsOutbound)
        runtime["routing"] = JsonObject(routing + ("rules" to JsonArray(listOf(dnsRule) + rules)))
        if (!runtime.containsKey("stats")) runtime["stats"] = JsonObject(emptyMap())
        // Keep imported configs aligned with the user's selected DNS mode while
        // preserving their other DNS settings.
        val sourceDns = source["dns"] as? JsonObject ?: JsonObject(emptyMap())
        val dnsServers =
            if (transport.dnsOverHttpsEnabled) {
                DnsDefaults.parseDohServers(transport.dohServers.joinToString(","))
            } else {
                DnsDefaults.parseUdpDnsServers(transport.udpDnsServers.joinToString(","))
            }
        val dnsHosts = buildJsonObject {
            (sourceDns["hosts"] as? JsonObject)?.forEach { (host, value) -> put(host, value) }
            if (transport.dnsOverHttpsEnabled) {
                DnsDefaults.bootstrapHostsFor(dnsServers).forEach { (host, addresses) ->
                    putJsonArray(host) { addresses.forEach { add(it) } }
                }
            }
        }
        val runtimeDns = sourceDns.toMutableMap()
        runtimeDns["hosts"] = dnsHosts
        // Storage transports can take several seconds even for a healthy round trip.
        // The core's default four-second DNS timeout expires during their handshake.
        val usesXDrive = (source["outbounds"] as JsonArray).any {
            ((it as? JsonObject)?.get("streamSettings") as? JsonObject)?.string("network") == "xdrive"
        }
        runtimeDns["servers"] = JsonArray(dnsServers.map { address ->
            if (usesXDrive) buildJsonObject {
                put("address", address)
                put("timeoutMs", 30_000)
            } else JsonPrimitive(address)
        })
        if (runtimeDns["queryStrategy"] == null) {
            runtimeDns["queryStrategy"] = JsonPrimitive(if (transport.ipV6Enabled) "UseIP" else "UseIPv4")
        }
        runtime["dns"] = JsonObject(runtimeDns)
        return JsonObject(runtime).toString()
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}

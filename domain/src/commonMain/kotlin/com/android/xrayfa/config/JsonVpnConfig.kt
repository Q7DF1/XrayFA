package com.android.xrayfa.config

import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.common.routing.DomainStrategy
import com.android.xrayfa.common.routing.RoutingMode
import com.android.xrayfa.common.routing.defaultRoutes
import com.android.xrayfa.model.RoutingObject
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
    val hasRouting: Boolean = false,
    val hasDnsServers: Boolean = false,
    val usesXDrive: Boolean = false,
)

data class JsonAppRouting(
    val routingMode: Int = RoutingMode.ROUTE.code,
    val routingRules: String = defaultRoutes,
    val domainStrategy: Int = DomainStrategy.IP_IF_NON_MATCH.code,
)

data class JsonVpnTransport(
    val nativeTun: Boolean = false,
    val socksPort: Int = 10808,
    val socksUser: String = "",
    val socksCredential: String = "",
    val mtu: Int = 1500,
    val dnsOverHttpsEnabled: Boolean = true,
    val dohServers: List<String> = DnsDefaults.dohServers,
    val directDnsOverHttpsEnabled: Boolean = false,
    val directDohServers: List<String> = emptyList(),
    val udpDnsServers: List<String> = DnsDefaults.udpDnsServers,
    val directUdpDnsServers: List<String> = emptyList(),
    val ipV6Enabled: Boolean = false,
    val appRouting: JsonAppRouting = JsonAppRouting(),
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

    private fun collidesWithSocksPort(inbound: JsonObject, socksPort: Int): Boolean =
        (inbound["port"] as? JsonPrimitive)?.content?.split(',')?.any { range ->
            val parts = range.trim().split('-')
            val start = parts.firstOrNull()?.toIntOrNull()
            val end = parts.lastOrNull()?.toIntOrNull()
            start != null && end != null && socksPort in start..end
        } == true &&
            inbound.string("listen").let { host ->
                host.isNullOrBlank() || host in listOf("0.0.0.0", "127.0.0.1", "::", "::1", "localhost")
            }

    private fun resolvePrimaryOutboundIndex(outbounds: List<JsonObject>): Int {
        val explicitProxy = outbounds.indexOfFirst { it.string("tag") == "proxy" }
        if (explicitProxy >= 0) return explicitProxy
        val nonUtility = outbounds.indexOfFirst { obj ->
            val protocol = obj.string("protocol")?.trim()?.lowercase()
            val tag = obj.string("tag")?.trim()?.lowercase()
            protocol !in setOf("freedom", "blackhole", "dns") &&
                tag !in setOf("direct", "block", "dns-out", "api")
        }
        return if (nonUtility >= 0) nonUtility else 0
    }

    private fun isTcpOnlyHttpOutbound(outbound: JsonObject): Boolean =
        outbound.string("protocol").equals("http", ignoreCase = true)

    /**
     * Migrates legacy single-endpoint `settings.vnext` / `settings.servers` outbounds and
     * VLESS/VMess top-level `mux` blocks to Xray-core v26.12.22+ flat `settings` / `settings.multiplex`.
     * Multi-endpoint legacy arrays are left untouched so Xray-core surfaces its explicit error.
     */
    private fun normalizeLegacyOutbound(outbound: JsonObject): JsonObject {
        val protocol = outbound.string("protocol")?.trim()?.lowercase()
        val rawSettings = outbound["settings"] as? JsonObject
        var settings = rawSettings
        if (settings != null) {
            when (protocol) {
                "vless", "vmess" -> {
                    val vnext = settings["vnext"] as? JsonArray
                    if (vnext != null && vnext.size == 1) {
                        val server = vnext[0] as? JsonObject
                        val users = server?.get("users") as? JsonArray
                        if (server != null && users != null && users.size == 1 && users[0] is JsonObject) {
                            val user = users[0] as JsonObject
                            val filteredUser = if (protocol == "vless") JsonObject(user - "security") else user
                            settings = JsonObject((server - "users") + filteredUser + (settings - "vnext"))
                        }
                    }
                }
                "trojan", "shadowsocks" -> {
                    val servers = settings["servers"] as? JsonArray
                    if (servers != null && servers.size == 1 && servers[0] is JsonObject) {
                        settings = JsonObject((servers[0] as JsonObject) + (settings - "servers"))
                    }
                }
                "socks", "http" -> {
                    val servers = settings["servers"] as? JsonArray
                    if (servers != null && servers.size == 1 && servers[0] is JsonObject) {
                        val server = servers[0] as JsonObject
                        val users = server["users"] as? JsonArray
                        if (users == null || users.isEmpty()) {
                            settings = JsonObject((server - "users") + (settings - "servers"))
                        } else if (users.size == 1 && users[0] is JsonObject) {
                            settings = JsonObject((server - "users") + (users[0] as JsonObject) + (settings - "servers"))
                        }
                    }
                }
            }
        }
        val rawStream = outbound["streamSettings"] as? JsonObject
        val streamSettings = if (rawStream != null && rawStream.string("network").equals("xdrive", ignoreCase = true)) {
            val drive = rawStream["xdriveSettings"] as? JsonObject
            val s3 = drive?.get("s3") as? JsonObject
            val legacyEndpoint = s3?.string("endpoint")?.takeIf(String::isNotBlank)
            val legacyBucket = s3?.string("bucket")?.takeIf(String::isNotBlank)
            if (drive != null && drive.string("service").equals("s3", ignoreCase = true) &&
                drive.string("endpoint").isNullOrBlank() && legacyEndpoint != null && legacyBucket != null
            ) {
                val pathStyle = (s3["pathStyle"] as? JsonPrimitive)?.booleanOrNull ?: true
                val prefix = s3.string("prefix")?.takeIf(String::isNotBlank) ?: drive.string("remoteFolder").orEmpty()
                val upgradedS3 = JsonObject(
                    (s3 - setOf("endpoint", "bucket", "pathStyle")) + buildJsonObject {
                        if (prefix.isNotBlank()) put("prefix", prefix)
                        s3.string("region")?.let { put("region", it) }
                    },
                )
                val upgradedDrive = JsonObject(
                    (drive - "remoteFolder") + mapOf(
                        "endpoint" to JsonPrimitive(XDriveForm.buildS3BucketEndpoint(legacyEndpoint, legacyBucket, pathStyle)),
                        "s3" to upgradedS3,
                    ),
                )
                JsonObject(rawStream + ("xdriveSettings" to upgradedDrive))
            } else {
                rawStream
            }
        } else {
            rawStream
        }
        val legacyMux = outbound["mux"] as? JsonObject
        if (legacyMux != null) {
            if (protocol in setOf("vless", "vmess") &&
                (legacyMux["enabled"] as? JsonPrimitive)?.booleanOrNull == true &&
                settings != null &&
                !settings.containsKey("multiplex")
            ) {
                val tcp = ((legacyMux["concurrency"] as? JsonPrimitive)?.intOrNull ?: 8).coerceAtLeast(0)
                val udp = ((legacyMux["xudpConcurrency"] as? JsonPrimitive)?.intOrNull ?: 0).coerceAtLeast(0)
                val udp443 = legacyMux.string("xudpProxyUDP443")?.takeIf(String::isNotBlank) ?: "reject"
                if (tcp > 0 || udp > 0) {
                    val multiplex = buildJsonObject {
                        put("maxInnerConns", tcp)
                        put("xudpMaxInnerConns", udp)
                        put("xudpProxyUDP443", udp443)
                    }
                    settings = JsonObject(settings + ("multiplex" to multiplex))
                }
            }
            val updates = buildMap<String, JsonElement> {
                if (settings != null) put("settings", settings)
                if (streamSettings !== rawStream && streamSettings != null) put("streamSettings", streamSettings)
            }
            return JsonObject((outbound - "mux") + updates)
        }
        val updates = buildMap<String, JsonElement> {
            if (settings !== rawSettings && settings != null) put("settings", settings)
            if (streamSettings !== rawStream && streamSettings != null) put("streamSettings", streamSettings)
        }
        return if (updates.isNotEmpty()) JsonObject(outbound + updates) else outbound
    }

    private fun hasCustomDnsServers(root: JsonObject): Boolean {
        val dns = root["dns"] as? JsonObject ?: return false
        val servers = dns["servers"] as? JsonArray ?: return false
        return servers.isNotEmpty()
    }

    private fun hasXDriveOutbound(outbounds: List<JsonObject>): Boolean =
        outbounds.any {
            (it["streamSettings"] as? JsonObject)?.string("network")?.equals("xdrive", ignoreCase = true) == true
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
        val forbiddenFileKeys = setOf("certificatefile", "keyfile", "dhparam", "configfile")
        fun checkFiles(element: JsonElement) {
            when (element) {
                is JsonObject -> element.forEach { (key, value) ->
                    val normalizedKey = key.lowercase()
                    if (
                        normalizedKey in forbiddenFileKeys &&
                        value !is JsonNull &&
                        (value !is JsonPrimitive || value.content.isNotBlank())
                    ) {
                        fail(JsonConfigError.EXTERNAL_FILE, key)
                    }
                    if (normalizedKey == "log" && value is JsonObject) {
                        value.forEach { (logKey, logValue) ->
                            val normalizedLogKey = logKey.lowercase()
                            if (normalizedLogKey in setOf("access", "error")) {
                                val text = (logValue as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()
                                if (text != null && text.isNotEmpty() && !text.equals("none", ignoreCase = true)) {
                                    fail(JsonConfigError.EXTERNAL_FILE, "log.$normalizedLogKey")
                                }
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
        val dnsObj = root["dns"]
        if (dnsObj != null && dnsObj !is JsonObject) fail(JsonConfigError.INVALID_CONFIG)
        if (dnsObj is JsonObject && dnsObj["servers"] != null && dnsObj["servers"] !is JsonArray) {
            fail(JsonConfigError.INVALID_CONFIG)
        }
        if (dnsObj is JsonObject && dnsObj["hosts"] != null && dnsObj["hosts"] !is JsonObject) {
            fail(JsonConfigError.INVALID_CONFIG)
        }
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
                    val hasRouting = element["routing"] is JsonObject
                    val hasDnsServers = hasCustomDnsServers(element)
                    val usesXDrive = hasXDriveOutbound(
                        (element["outbounds"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject },
                    )
                    JsonDraftAnalysis(
                        inboundTags = tags,
                        canWrapSingleOutbound = wrappable,
                        parsed = true,
                        hasRouting = hasRouting,
                        hasDnsServers = hasDnsServers,
                        usesXDrive = usesXDrive,
                    )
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
        val formatted = prettyJson.encodeToString(JsonElement.serializer(), element)
        if (formatted.encodeToByteArray().size > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        return formatted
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
        val formatted = prettyJson.encodeToString(JsonElement.serializer(), wrapped)
        if (formatted.encodeToByteArray().size > MAX_BYTES) fail(JsonConfigError.TOO_LARGE)
        return formatted
    }

    fun prepare(
        text: String,
        transport: JsonVpnTransport,
        inboundTag: String? = null,
        followAppRouting: Boolean = false,
        followAppDns: Boolean = true,
    ): String {
        if (!transport.nativeTun && transport.socksPort !in 1..65535) fail(JsonConfigError.CONFLICT, transport.socksPort.toString())
        val source = inspect(text)
        val originalInbounds = (source["inbounds"] as? JsonArray).orEmpty().map { it as JsonObject }
        val originalOutbounds = (source["outbounds"] as JsonArray).map { normalizeLegacyOutbound(it as JsonObject) }
        val routing = (source["routing"] as? JsonObject) ?: JsonObject(emptyMap())
        val sourceRuleObjects: List<JsonObject> = if (followAppRouting) {
            emptyList()
        } else {
            val rules = (routing["rules"] as? JsonArray) ?: if (routing["rules"] == null) JsonArray(emptyList()) else fail(JsonConfigError.INVALID_CONFIG)
            if (rules.any { it !is JsonObject }) fail(JsonConfigError.INVALID_CONFIG)
            rules.map { it as JsonObject }
        }
        val referencedClientRuleTags = if (followAppRouting) {
            emptySet()
        } else {
            sourceRuleObjects
                .filterNot { it.string("outboundTag")?.equals("api", ignoreCase = true) == true }
                .flatMap { rule ->
                    (rule["inboundTag"] as? JsonArray).orEmpty()
                        .mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.takeIf(String::isNotBlank) }
                }
                .toSet()
        }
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
        } else if (!followAppRouting && matchedRuleTags.size == 1) {
            val autoTag = matchedRuleTags.single()
            adoptedIndex = originalInbounds.indexOfFirst { it.string("tag") == autoTag }
            adoptedTag = autoTag
        } else if (!followAppRouting && matchedRuleTags.size > 1) {
            fail(JsonConfigError.INBOUND_REQUIRED, matchedRuleTags.joinToString(", ").take(128))
        } else {
            val tunIndices = originalInbounds.mapIndexedNotNull { idx, obj ->
                idx.takeIf { obj.string("protocol")?.equals("tun", ignoreCase = true) == true }
            }
            val collidingIndices = if (followAppRouting && !transport.nativeTun) {
                originalInbounds.mapIndexedNotNull { idx, obj ->
                    idx.takeIf { !isManagementInbound(obj) && collidesWithSocksPort(obj, transport.socksPort) }
                }
            } else {
                emptyList()
            }
            if (tunIndices.size == 1) {
                adoptedIndex = tunIndices.single()
                adoptedTag = originalInbounds[adoptedIndex].string("tag")?.takeIf(String::isNotBlank)
            } else if (collidingIndices.size == 1) {
                adoptedIndex = collidingIndices.single()
                adoptedTag = originalInbounds[adoptedIndex].string("tag")?.takeIf(String::isNotBlank)
            } else {
                adoptedIndex = null
                adoptedTag = null
            }
        }

        val allTags = originalInbounds.mapNotNull { it.string("tag") }.toMutableSet()
        originalOutbounds.forEach { it.string("tag")?.let(allTags::add) }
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
        if (!transport.nativeTun && others.any { collidesWithSocksPort(it, transport.socksPort) }) {
            fail(JsonConfigError.CONFLICT, transport.socksPort.toString())
        }
        val original = adoptedIndex?.let { originalInbounds[it] }.orEmpty()
        // The app owns this transport. Keep routing identity and explicit sniffing,
        // enable default sniffing when absent so domain/geosite routing rules work on TUN/SOCKS,
        // and never carry TLS/WebSocket socket settings into the local VPN inbound.
        val inbound = JsonObject((original - setOf("listen", "streamSettings", "allocate")) + buildJsonObject {
            put("tag", tag)
            if (original["sniffing"] !is JsonObject) {
                putJsonObject("sniffing") {
                    put("enabled", true)
                    putJsonArray("destOverride") {
                        add("http")
                        add("tls")
                        add("quic")
                    }
                    put("metadataOnly", false)
                    put("routeOnly", false)
                }
            }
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

        val runtime = source.toMutableMap()
        runtime["inbounds"] = JsonArray(listOf(inbound) + others)
        val sourceDns = source["dns"] as? JsonObject ?: JsonObject(emptyMap())
        // Storage transports can take several seconds even for a healthy round trip.
        // The core's default four-second DNS timeout expires during their handshake.
        val usesXDrive = hasXDriveOutbound(originalOutbounds)
        val effectiveFollowAppDns = followAppDns || usesXDrive || !hasCustomDnsServers(source)
        val runtimeDns = sourceDns.toMutableMap()
        val directDnsInboundTag: String? = if (effectiveFollowAppDns) {
            val dnsServers =
                if (transport.dnsOverHttpsEnabled) {
                    DnsDefaults.parseDohServers(transport.dohServers.joinToString(","))
                } else {
                    DnsDefaults.parseUdpDnsServers(transport.udpDnsServers.joinToString(","))
                }
            val directServers =
                if (transport.directDnsOverHttpsEnabled) {
                    DnsDefaults.parseDirectDohServers(transport.directDohServers.joinToString(","))
                } else {
                    DnsDefaults.parseDirectUdpDnsServers(transport.directUdpDnsServers.joinToString(","))
                }
            val canRouteDirectDns =
                followAppRouting || originalOutbounds.any { it.string("tag") == "direct" }
            val effectiveDirectServers =
                if (canRouteDirectDns) {
                    directServers
                } else {
                    directServers.filter { it.equals(DnsDefaults.LOCALHOST_DNS, ignoreCase = true) }
                }
            val allocatedDirectTag =
                if (
                    canRouteDirectDns &&
                    effectiveDirectServers.any { !it.equals(DnsDefaults.LOCALHOST_DNS, ignoreCase = true) }
                ) {
                    unique(AppRoutingBuilder.DEFAULT_DIRECT_DNS_INBOUND_TAG)
                } else {
                    null
                }
            val directDomains =
                if (effectiveDirectServers.isNotEmpty()) {
                    if (followAppRouting) {
                        AppRoutingBuilder.extractDirectRuleDomains(
                            transport.appRouting.routingMode,
                            transport.appRouting.routingRules,
                        )
                    } else {
                        buildList {
                            val seen = linkedSetOf<String>()
                            for (rule in sourceRuleObjects) {
                                if (!rule.string("outboundTag").equals("direct", ignoreCase = true)) continue
                                (rule["domain"] as? JsonArray).orEmpty()
                                    .mapNotNull { (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.trim() }
                                    .filter(String::isNotEmpty)
                                    .forEach(seen::add)
                            }
                            seen.add("geosite:private")
                            addAll(seen)
                        }
                    }
                } else {
                    emptyList()
                }
            val dohBootstrapEndpoints = buildList {
                if (transport.dnsOverHttpsEnabled) addAll(dnsServers)
                if (transport.directDnsOverHttpsEnabled) addAll(effectiveDirectServers)
            }
            val dnsHosts = buildJsonObject {
                (sourceDns["hosts"] as? JsonObject)?.forEach { (host, value) -> put(host, value) }
                if (dohBootstrapEndpoints.isNotEmpty()) {
                    DnsDefaults.bootstrapHostsFor(dohBootstrapEndpoints).forEach { (host, addresses) ->
                        putJsonArray(host) { addresses.forEach { add(it) } }
                    }
                }
            }
            runtimeDns["hosts"] = dnsHosts
            runtimeDns["servers"] = JsonArray(buildList {
                dnsServers.forEach { address ->
                    add(
                        if (usesXDrive) buildJsonObject {
                            put("address", address)
                            put("timeoutMs", 30_000)
                        } else JsonPrimitive(address),
                    )
                }
                effectiveDirectServers.forEach { address ->
                    add(
                        buildJsonObject {
                            put("address", address)
                            putJsonArray("domains") { directDomains.forEach { add(it) } }
                            put("skipFallback", true)
                            if (allocatedDirectTag != null && !address.equals(DnsDefaults.LOCALHOST_DNS, ignoreCase = true)) {
                                put("tag", allocatedDirectTag)
                            }
                            if (usesXDrive) put("timeoutMs", 30_000)
                        },
                    )
                }
            })
            runtimeDns["queryStrategy"] = JsonPrimitive(if (transport.ipV6Enabled) "UseIP" else "UseIPv4")
            allocatedDirectTag
        } else {
            if (runtimeDns["queryStrategy"] == null) {
                runtimeDns["queryStrategy"] = JsonPrimitive(if (transport.ipV6Enabled) "UseIP" else "UseIPv4")
            }
            null
        }
        val hasDnsScript = (runtimeDns["script"] as? JsonPrimitive)
            ?.takeIf(JsonPrimitive::isString)?.content?.isNotBlank() == true
        // Prevent split-DNS domain matches from leaking to fallback servers, while
        // respecting explicit user overrides and Xray-core's dns.script incompatibility.
        if (!hasDnsScript && !runtimeDns.containsKey("disableFallbackIfMatch")) {
            runtimeDns["disableFallbackIfMatch"] = JsonPrimitive(true)
        }
        val runtimeInboundTags = (listOf(inbound) + others)
            .mapNotNull { it.string("tag")?.takeIf(String::isNotBlank) }
            .toSet()
        val existingDnsTag = (runtimeDns["tag"] as? JsonPrimitive)
            ?.takeIf(JsonPrimitive::isString)?.content?.takeIf(String::isNotBlank)
        existingDnsTag?.let(allTags::add)
        val routedDnsInboundTag: String? = when {
            followAppRouting && existingDnsTag != null && existingDnsTag !in runtimeInboundTags -> existingDnsTag
            followAppRouting && (existingDnsTag == null || effectiveFollowAppDns) ->
                unique(AppRoutingBuilder.DEFAULT_DNS_INBOUND_TAG).also { runtimeDns["tag"] = JsonPrimitive(it) }
            !followAppRouting && effectiveFollowAppDns && existingDnsTag == null ->
                unique(AppRoutingBuilder.DEFAULT_DNS_INBOUND_TAG).also { runtimeDns["tag"] = JsonPrimitive(it) }
            else -> null
        }

        if (followAppRouting) {
            val primaryIdx = resolvePrimaryOutboundIndex(originalOutbounds)
            val primaryOriginal = originalOutbounds[primaryIdx]
            val existingPrimaryTag = primaryOriginal.string("tag")?.takeIf(String::isNotBlank)
            val primaryTag = existingPrimaryTag ?: unique("proxy")
            val primaryOutbound = if (existingPrimaryTag != null) {
                primaryOriginal
            } else {
                JsonObject(primaryOriginal + ("tag" to JsonPrimitive(primaryTag)))
            }
            // Place primary proxy outbound at index 0 so unmatched Route-mode traffic
            // falls back to the proxy rather than leaking through an earlier direct/block outbound.
            val reconciledOutbounds = mutableListOf(primaryOutbound)
            originalOutbounds.forEachIndexed { idx, obj ->
                if (idx != primaryIdx) reconciledOutbounds.add(obj)
            }
            val appRoutingObj = AppRoutingBuilder.buildRoutingObject(
                routingMode = transport.appRouting.routingMode,
                routingRules = transport.appRouting.routingRules,
                domainStrategy = transport.appRouting.domainStrategy,
                tcpOnlyProxy = isTcpOnlyHttpOutbound(primaryOutbound),
                includeInternalRules = false,
                dnsInboundTag = routedDnsInboundTag,
                directDnsInboundTag = directDnsInboundTag,
            )
            val encodedRouting = XrayJson.encodeToJsonElement(RoutingObject.serializer(), appRoutingObj).jsonObject
            val rawAppRules = (encodedRouting["rules"] as? JsonArray).orEmpty().map { it as JsonObject }
            val rewrittenRules = if (primaryTag == "proxy") {
                rawAppRules
            } else {
                rawAppRules.map { rule ->
                    if (rule.string("outboundTag") == "proxy") {
                        JsonObject(rule + ("outboundTag" to JsonPrimitive(primaryTag)))
                    } else {
                        rule
                    }
                }
            }
            if (rewrittenRules.any { it.string("outboundTag") == "direct" } &&
                reconciledOutbounds.none { it.string("tag") == "direct" }
            ) {
                reconciledOutbounds.add(buildJsonObject { put("protocol", "freedom"); put("tag", "direct") })
                allTags.add("direct")
            }
            if (rewrittenRules.any { it.string("outboundTag") == "block" } &&
                reconciledOutbounds.none { it.string("tag") == "block" }
            ) {
                reconciledOutbounds.add(buildJsonObject { put("protocol", "blackhole"); put("tag", "block") })
                allTags.add("block")
            }
            val availableOutboundTags = reconciledOutbounds
                .mapNotNull { it.string("tag")?.takeIf(String::isNotBlank) }
                .toSet()
            rewrittenRules.forEach { rule ->
                val balancer = rule.string("balancerTag")
                if (!balancer.isNullOrBlank()) {
                    fail(JsonConfigError.INVALID_CONFIG, balancer.take(64))
                }
                val targetTag = rule.string("outboundTag")
                if (targetTag == null || targetTag.isBlank() || targetTag !in availableOutboundTags) {
                    fail(JsonConfigError.INVALID_CONFIG, targetTag?.take(64))
                }
            }
            val dnsTag = unique("xrayfa-dns")
            val dnsOutbound = buildJsonObject { put("protocol", "dns"); put("tag", dnsTag) }
            val dnsRule = buildJsonObject {
                put("type", "field")
                putJsonArray("inboundTag") { add(tag) }
                putJsonArray("ip") { add(VPN_DNS) }
                put("port", "53")
                put("outboundTag", dnsTag)
            }
            runtime["outbounds"] = JsonArray(reconciledOutbounds + dnsOutbound)
            runtime["routing"] = JsonObject(encodedRouting + ("rules" to JsonArray(listOf(dnsRule) + rewrittenRules)))
        } else {
            val dnsTag = unique("xrayfa-dns")
            val dnsOutbound = buildJsonObject { put("protocol", "dns"); put("tag", dnsTag) }
            val dnsRule = buildJsonObject {
                put("type", "field")
                putJsonArray("inboundTag") { add(tag) }
                putJsonArray("ip") { add(VPN_DNS) }
                put("port", "53")
                put("outboundTag", dnsTag)
            }
            val directDnsRules = directDnsInboundTag?.let { directTag ->
                listOf(
                    buildJsonObject {
                        put("type", "field")
                        putJsonArray("inboundTag") { add(directTag) }
                        put("outboundTag", "direct")
                        put("ruleTag", "Direct DNS Upstream")
                    },
                )
            }.orEmpty()
            runtime["outbounds"] = JsonArray(originalOutbounds + dnsOutbound)
            runtime["routing"] = JsonObject(routing + ("rules" to JsonArray(listOf(dnsRule) + directDnsRules + sourceRuleObjects)))
        }
        if (!runtime.containsKey("stats")) runtime["stats"] = JsonObject(emptyMap())
        runtime["dns"] = JsonObject(runtimeDns)
        return JsonObject(runtime).toString()
    }

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}

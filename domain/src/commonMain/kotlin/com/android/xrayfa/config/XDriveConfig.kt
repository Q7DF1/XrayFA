package com.android.xrayfa.config

import com.android.xrayfa.model.MuxObject
import com.android.xrayfa.common.utils.Base64Compat
import com.android.xrayfa.common.utils.UrlCodec
import kotlinx.serialization.json.*

/** Local JSON retains storage settings; basic sharing uses the separate allowlisted projection. */
data class XDriveForm(
    val id: String = "",
    val address: String = "127.0.0.1",
    val port: Int = 443,
    val encryption: String = "",
    val flow: String = "",
    val service: String = "google-drive",
    val remoteFolder: String = "",
    val secrets: List<String> = listOf("", "", ""),
    val endpoint: String = "",
    val region: String = "",
    val bucket: String = "",
    val pathStyle: Boolean = true,
    val security: String = "none",
    val serverName: String = "",
    val alpn: String = "",
    val fingerprint: String = "",
    val pinnedPeerCertSha256: String = "",
    val verifyPeerCertByName: String = "",
    val echConfigList: String = "",
    val advanced: String = "{}",
    val muxOverride: MuxObject? = null,
    private val original: JsonObject? = null,
    private val outboundIndex: Int = 0,
) {
    /** Fixed field paths only: parser exceptions may contain storage credentials. */
    fun issue(): String? {
        if (address.isBlank() || address.any { it.isWhitespace() || it in "/?#@" } || "://" in address) return "address"
        if (port !in 1..65535) return "port"
        if (id.isBlank() || (id.encodeToByteArray().size > 30 && !Regex("[a-fA-F0-9]{8}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{4}-?[a-fA-F0-9]{12}").matches(id))) return "id"
        if (!validEncryption(encryption)) return "encryption"
        if (flow.isNotEmpty()) return "flow"
        if (security !in listOf("none", "tls")) return "security"
        if (security == "tls" && pinnedPeerCertSha256.split(',').map(String::trim).filter(String::isNotEmpty)
                .any { !Regex("[a-fA-F0-9]{64}").matches(it.replace(":", "")) }) return "pinnedPeerCertSha256"
        if (service !in services) return "service"
        if (remoteFolder.isBlank()) return "remoteFolder"
        if (service == "google-drive") {
            if (remoteFolder.any { it !in "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-" }) return "remoteFolder"
            if (secrets.size != 3 || secrets.any(String::isBlank)) return "secrets"
        }
        if (service == "s3") {
            val uri = runCatching { UrlCodec.parseUri(endpoint) }.getOrNull()
            if (uri == null || uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank() ||
                uri.userInfo != null || '?' in endpoint || '#' in endpoint) return "s3.endpoint"
            if (region.any { it.code < 32 || it.code == 127 || it in "/, \t" }) return "s3.region"
            if (!validPath(bucket) || '/' in bucket) return "s3.bucket"
            if (!validPath(remoteFolder.removeSuffix("/"))) return "remoteFolder"
            if (secrets.size !in 2..3 || secrets.take(2).any(String::isBlank) ||
                secrets.any { s -> s.any { it.code < 32 || it.code == 127 } } ||
                secrets[0].any { it in "/ ,\t" }) return "secrets"
            if (!pathStyle && (uri.host!!.any { it == ':' } || uri.host!!.all { it.isDigit() || it == '.' } ||
                    bucket.any { it !in "abcdefghijklmnopqrstuvwxyz0123456789-." } ||
                    ".." in bucket || bucket.startsWith('.') || bucket.endsWith('.'))) return "s3.bucket"
        }
        val extra = runCatching { Json.parseToJsonElement(advanced) as? JsonObject }.getOrNull() ?: return "advanced"
        if (extra.keys.any { it in ownedKeys }) return "advanced"
        for (key in numericKeys) {
            val value = extra[key] ?: continue
            val primitive = value as? JsonPrimitive ?: return key
            if (primitive.isString || primitive.longOrNull !in 0L..4294967295L) return key
        }
        for (key in listOf("template", "xmux")) if (extra.containsKey(key) && extra[key] !is JsonObject) return key
        if (service == "template" && extra["template"] !is JsonObject) return "template"
        if (service == "template") {
            val template = extra["template"]!!.jsonObject
            for (operation in listOf("put", "get", "list", "delete")) {
                val op = template[operation] as? JsonObject ?: return "template.$operation"
                if (op.str("url").isBlank()) return "template.$operation.url"
            }
            val names = template.obj("list").str("namesRegex")
            if (names.isBlank() || runCatching { Regex(names) }.isFailure) return "template.list.namesRegex"
        }
        val xmux = extra["xmux"] as? JsonObject
        if (xmux != null) {
            val ranges = mutableMapOf<String, Int>()
            for (key in listOf("maxConnections", "maxConcurrency", "cMaxReuseTimes", "hMaxRequestTimes", "hMaxReusableSecs")) {
                val value = xmux[key] ?: continue
                val primitive = value as? JsonPrimitive ?: return "xmux.$key"
                val ends = if (primitive.isString) {
                    val text = primitive.content
                    if (text.isEmpty()) listOf(0)
                    else if (text.toIntOrNull() != null) listOf(text.toInt())
                    else {
                        val match = Regex("([+-]?[0-9]+)-([+-]?[0-9]+)").matchEntire(text) ?: return "xmux.$key"
                        listOf(match.groupValues[1].toIntOrNull(), match.groupValues[2].toIntOrNull())
                    }
                } else listOf(primitive.intOrNull)
                if (ends.any { it == null }) return "xmux.$key"
                ranges[key] = ends.filterNotNull().max()
            }
            xmux["hKeepAlivePeriod"]?.let {
                val primitive = it as? JsonPrimitive
                if (primitive == null || primitive.isString || primitive.longOrNull == null) return "xmux.hKeepAlivePeriod"
            }
            if ((ranges["maxConnections"] ?: 0) > 0 && (ranges["maxConcurrency"] ?: 0) > 0) return "xmux"
        }
        val override = muxOverride
        if (override != null && (runCatching { NodeMuxConfig.validate(override) }.isFailure ||
                override.concurrency < 0 || override.xudpConcurrency < 0 || override.xudpProxyUDP443 == "skip")) return "mux"
        if (original != null && override == null && !validImportedMultiplex()) return "mux"
        if (originalUser()?.get("testpre")?.let { (it as? JsonPrimitive)?.intOrNull != 0 } == true) return "testpre"
        return null
    }

    private fun validImportedMultiplex(): Boolean {
        val settings = originalOutbound()?.obj("settings").orEmpty()
        val native = settings["multiplex"]
        if (native != null) {
            val obj = native as? JsonObject ?: return false
            val tcp = obj["maxInnerConns"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 0
            val udp = obj["xudpMaxInnerConns"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 0
            val maxReuse = obj["maxReuseTimes"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 0
            val xudpReuse = obj["xudpMaxReuseTimes"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 0
            if (tcp !in 0..128 || udp !in 0..1024 || maxReuse < 0 || xudpReuse < 0) return false
            val udp443 = obj["xudpProxyUDP443"]
            if (udp443 != null && udp443 !in listOf(JsonPrimitive("reject"), JsonPrimitive("allow"), JsonPrimitive(""))) return false
            return true
        }
        val legacy = originalOutbound()?.get("mux") ?: return true
        val mux = legacy as? JsonObject ?: return false
        if (mux["enabled"] != JsonPrimitive(true)) return false
        val tcp = mux["concurrency"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 8
        val udp = mux["xudpConcurrency"]?.let { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return false } ?: 0
        if (tcp !in 0..128 || udp !in 0..1024) return false
        val udp443 = mux["xudpProxyUDP443"]
        if (udp443 != null && udp443 !in listOf(JsonPrimitive("reject"), JsonPrimitive("allow"), JsonPrimitive(""))) return false
        return true
    }

    fun build(): JsonObject {
        require(issue() == null) { "Invalid XDRIVE configuration" }
        val outbound = originalOutbound().orEmpty()
        val settings = outbound.obj("settings")
        val legacyServer = settings["vnext"]?.jsonArray?.firstOrNull()?.jsonObject.orEmpty()
        val legacyUser = legacyServer["users"]?.jsonArray?.firstOrNull()?.jsonObject.orEmpty()
        val stream = outbound.obj("streamSettings")
        val oldDrive = stream.obj("xdriveSettings")
        val extra = Json.parseToJsonElement(advanced).jsonObject
        val drive = buildJsonObject {
            extra.forEach { (k, v) -> put(k, v) }
            put("service", service)
            put("remoteFolder", remoteFolder)
            if (service != "local") put("secrets", JsonArray(secrets.map(::JsonPrimitive)))
            if (service == "s3") put("s3", JsonObject(oldDrive.obj("s3") + buildJsonObject {
                put("endpoint", endpoint); put("region", region); put("bucket", bucket); put("pathStyle", pathStyle)
            }))
        }
        val newStream = stream.toMutableMap().apply {
            put("network", JsonPrimitive("xdrive")); put("security", JsonPrimitive(security)); put("xdriveSettings", drive)
            if (security == "tls") {
                val oldTls = stream.obj("tlsSettings")
                val oldAlpn = (oldTls["alpn"] as? JsonArray)?.joinToString(",") { it.jsonPrimitive.content }.orEmpty()
                put("tlsSettings", JsonObject(oldTls.toMutableMap().apply {
                    for ((key, value) in mapOf("fingerprint" to fingerprint, "pinnedPeerCertSha256" to pinnedPeerCertSha256,
                        "verifyPeerCertByName" to verifyPeerCertByName, "echConfigList" to echConfigList)) {
                        if (original == null || value != oldTls.str(key)) {
                            if (value.isBlank()) remove(key) else put(key, JsonPrimitive(value))
                        }
                    }
                    if (original == null || serverName != oldTls.str("serverName")) {
                        if (serverName.isBlank()) remove("serverName") else put("serverName", JsonPrimitive(serverName))
                    }
                    if (original == null || alpn != oldAlpn) {
                        if (alpn.isBlank()) remove("alpn") else put("alpn", JsonArray(alpn.split(',').map { JsonPrimitive(it.trim()) }))
                    }
                }))
            } else remove("tlsSettings")
        }
        val oldMultiplex = settings.obj("multiplex")
        val multiplexElement: JsonElement = muxOverride?.let {
            JsonObject(oldMultiplex + buildJsonObject {
                put("maxInnerConns", it.concurrency.coerceAtLeast(0))
                put("xudpMaxInnerConns", it.xudpConcurrency.coerceAtLeast(0))
                put("xudpProxyUDP443", it.xudpProxyUDP443)
            })
        } ?: settings["multiplex"] ?: outbound["mux"]?.let {
            val raw = it.jsonObject
            buildJsonObject {
                put("maxInnerConns", (raw["concurrency"]?.jsonPrimitive?.intOrNull ?: 8).coerceAtLeast(0))
                put("xudpMaxInnerConns", (raw["xudpConcurrency"]?.jsonPrimitive?.intOrNull ?: 0).coerceAtLeast(0))
                put("xudpProxyUDP443", raw.str("xudpProxyUDP443").ifBlank { "reject" })
            }
        } ?: buildJsonObject {
            put("maxInnerConns", 8); put("xudpMaxInnerConns", 8); put("xudpProxyUDP443", "reject")
        }
        val preservedSettings = (settings - "vnext") +
            (legacyServer - setOf("address", "port", "users")) +
            (legacyUser - setOf("id", "encryption", "flow"))
        val newSettings = JsonObject(preservedSettings + buildJsonObject {
            put("address", address)
            put("port", port)
            put("id", id)
            put("encryption", encryption)
            put("flow", flow)
            put("multiplex", multiplexElement)
        })
        val newOutbound = JsonObject((outbound - "mux") + buildJsonObject {
            put("protocol", "vless")
            if (!outbound.containsKey("tag")) put("tag", "proxy")
            put("settings", newSettings)
            put("streamSettings", JsonObject(newStream))
        })
        val outbounds: MutableList<JsonElement> = (original?.get("outbounds") as? JsonArray)?.toMutableList() ?: mutableListOf(newOutbound)
        outbounds[outboundIndex] = newOutbound
        return JsonObject(original.orEmpty() + ("outbounds" to JsonArray(outbounds)))
    }

    /** Unsupported imported Mux shapes must remain accessible through the full JSON editor. */
    fun editableMuxConfig(): MuxObject? = runCatching {
        require(issue() != "mux")
        muxConfig().also(NodeMuxConfig::validate)
    }.getOrNull()

    fun muxConfig(): MuxObject = muxOverride ?: originalOutbound()?.obj("settings")?.get("multiplex")?.let {
        val raw = it.jsonObject
        MuxObject(
            enabled = true,
            concurrency = raw["maxInnerConns"]?.jsonPrimitive?.intOrNull ?: 0,
            xudpConcurrency = raw["xudpMaxInnerConns"]?.jsonPrimitive?.intOrNull ?: 0,
            xudpProxyUDP443 = raw.str("xudpProxyUDP443").ifBlank { "reject" },
        )
    } ?: originalOutbound()?.get("mux")?.let {
        // Legacy imported XDRIVE records stored Mux at the outbound root.
        val raw = it.jsonObject
        MuxObject(enabled = raw["enabled"]?.jsonPrimitive?.booleanOrNull ?: false,
            concurrency = raw["concurrency"]?.jsonPrimitive?.intOrNull ?: 8,
            xudpConcurrency = raw["xudpConcurrency"]?.jsonPrimitive?.intOrNull ?: 0,
            xudpProxyUDP443 = raw.str("xudpProxyUDP443").ifBlank { "reject" })
    } ?: MuxObject(concurrency = 8, xudpConcurrency = 8)

    private fun originalOutbound(): JsonObject? = (original?.get("outbounds") as? JsonArray)?.get(outboundIndex) as? JsonObject
    private fun originalUser(): JsonObject? {
        val settings = originalOutbound()?.obj("settings") ?: return null
        return settings["vnext"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("users")?.jsonArray?.firstOrNull() as? JsonObject
            ?: settings
    }

    companion object {
        val services = listOf("google-drive", "s3", "template", "local")
        private val ownedKeys = setOf("service", "remoteFolder", "secrets", "s3")
        private val numericKeys = listOf("segmentBytes", "flushIntervalMs", "pollIntervalMs", "maxPollIntervalMs",
            "sessionTtlSeconds", "concurrency", "eagerWindowMs", "holeTimeoutMs")

        /** Unsupported shapes stay in the full JSON editor rather than losing fields. */
        fun fromJson(text: String): XDriveForm? = runCatching {
            val root = JsonVpnConfig.inspect(text)
            val outbounds = root["outbounds"]!!.jsonArray
            val candidates = outbounds.withIndex().filter { (_, v) -> v.jsonObject.obj("streamSettings").str("network") == "xdrive" }
            if (candidates.size != 1) return null
            val (index, value) = candidates.single()
            val outbound = value.jsonObject
            if (outbound.str("protocol") != "vless") return null
            val settings = outbound["settings"] as? JsonObject ?: return null
            val storedServer: JsonObject
            val user: JsonObject
            if (settings.containsKey("vnext")) {
                if (listOf("address", "port", "id", "encryption", "flow").any(settings::containsKey)) return null
                val servers = settings["vnext"] as? JsonArray ?: return null
                if (servers.size != 1) return null
                storedServer = servers.single().jsonObject
                val users = storedServer["users"] as? JsonArray ?: return null
                if (users.size != 1) return null
                user = users.single().jsonObject
            } else {
                storedServer = settings
                user = settings
            }
            if (!storedServer.stringFields("address") || storedServer["port"]?.let {
                    val number = it as? JsonPrimitive
                    number == null || number.isString || number.intOrNull == null
                } == true) return null
            val stream = outbound.obj("streamSettings")
            val drive = stream["xdriveSettings"] as? JsonObject ?: return null
            // Leave malformed or dormant owned subtrees to the raw editor. Otherwise opening
            // structured controls would normalize or remove data the user has not edited.
            if (!user.stringFields("id", "encryption", "flow") || !stream.stringFields("security") ||
                !drive.stringFields("service", "remoteFolder")) return null
            val service = drive.str("service").let { if (it == "Google Drive") "google-drive" else it }
            val security = stream.str("security").ifBlank { "none" }
            if (drive.containsKey("s3") && (service != "s3" || drive["s3"] !is JsonObject)) return null
            if (service == "local" && drive.containsKey("secrets")) return null
            if (stream.containsKey("tlsSettings") && (security != "tls" || stream["tlsSettings"] !is JsonObject)) return null
            val s3 = drive.obj("s3")
            val tls = stream.obj("tlsSettings")
            if (!s3.stringFields("endpoint", "region", "bucket") ||
                s3["pathStyle"]?.let { it != JsonPrimitive(true) && it != JsonPrimitive(false) } == true ||
                !tls.stringFields("serverName", "fingerprint", "pinnedPeerCertSha256", "verifyPeerCertByName", "echConfigList")) return null
            if (tls.containsKey("alpn") && ((tls["alpn"] as? JsonArray)?.any { it !is JsonPrimitive || !it.isString } != false)) return null
            val secretArray = drive["secrets"] as? JsonArray
            if (drive.containsKey("secrets") && secretArray == null) return null
            if (secretArray?.any { it !is JsonPrimitive || !it.isString } == true) return null
            XDriveForm(id = user.str("id"), encryption = user.str("encryption"), flow = user.str("flow"),
                address = if (storedServer.containsKey("address")) storedServer.str("address") else "127.0.0.1",
                port = storedServer["port"]?.jsonPrimitive?.intOrNull ?: 443,
                service = service,
                remoteFolder = drive.str("remoteFolder"), secrets = secretArray?.map { it.jsonPrimitive.content } ?: emptyList(),
                endpoint = s3.str("endpoint"), region = s3.str("region"), bucket = s3.str("bucket"),
                pathStyle = (s3["pathStyle"] as? JsonPrimitive)?.booleanOrNull ?: true,
                security = security, serverName = tls.str("serverName"),
                alpn = (tls["alpn"] as? JsonArray)?.joinToString(",") { it.jsonPrimitive.content }.orEmpty(),
                fingerprint = tls.str("fingerprint"), pinnedPeerCertSha256 = tls.str("pinnedPeerCertSha256"),
                verifyPeerCertByName = tls.str("verifyPeerCertByName"), echConfigList = tls.str("echConfigList"),
                advanced = JsonObject(drive - ownedKeys).toString(), original = root, outboundIndex = index)
        }.getOrNull()

        /** Upgrades legacy vnext/mux XDRIVE outbounds in-place so persisted profiles run on xray-core v26.12.22+. */
        internal fun migrateLegacyRuntimeOutbounds(root: JsonObject): JsonObject {
            val outbounds = root["outbounds"] as? JsonArray ?: return root
            var changed = false
            val migrated = outbounds.map { element ->
                val outbound = element as? JsonObject ?: return@map element
                val stream = outbound["streamSettings"] as? JsonObject ?: return@map element
                if (outbound.str("protocol") != "vless" || stream.str("network") != "xdrive") return@map element
                val settings = outbound["settings"] as? JsonObject ?: return@map element
                val hasLegacyVnext = settings["vnext"] is JsonArray
                val hasLegacyMux = outbound.containsKey("mux")
                if (!hasLegacyVnext && !hasLegacyMux) return@map element
                val newSettings = if (hasLegacyVnext) {
                    val servers = settings["vnext"] as JsonArray
                    if (servers.size != 1) return@map element
                    val server = servers.single() as? JsonObject ?: return@map element
                    val users = server["users"] as? JsonArray ?: return@map element
                    if (users.size != 1) return@map element
                    val user = users.single() as? JsonObject ?: return@map element
                    (settings - "vnext") + (server - "users") + user
                } else {
                    settings
                }
                val withMultiplex = if (!newSettings.containsKey("multiplex") && outbound["mux"] is JsonObject) {
                    val raw = outbound["mux"]!!.jsonObject
                    if (raw["enabled"] == JsonPrimitive(false)) {
                        newSettings
                    } else {
                        val tcp = (raw["concurrency"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull ?: 8
                        val udp = (raw["xudpConcurrency"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull ?: 0
                        newSettings + ("multiplex" to buildJsonObject {
                            put("maxInnerConns", tcp.coerceAtLeast(0))
                            put("xudpMaxInnerConns", udp.coerceAtLeast(0))
                            put("xudpProxyUDP443", raw.str("xudpProxyUDP443").ifBlank { "reject" })
                        })
                    }
                } else {
                    newSettings
                }
                changed = true
                JsonObject((outbound - "mux") + ("settings" to JsonObject(withMultiplex)))
            }
            return if (changed) JsonObject(root + ("outbounds" to JsonArray(migrated))) else root
        }

        private fun validPath(value: String): Boolean = value.isNotEmpty() &&
            value.none { it.code < 32 || it.code == 127 || it == '\\' } &&
            value.split('/').none { it in listOf("", ".", "..") }

        private fun validEncryption(value: String): Boolean {
            val parts = value.split('.')
            if (parts.size < 4 || parts[0] != "mlkem768x25519plus" ||
                parts[1] !in listOf("native", "xorpub", "random") || parts[2] !in listOf("0rtt", "1rtt")) return false
            return parts.drop(3).all { part -> part.length < 20 || runCatching {
                part.all { it in "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-" } &&
                    Base64Compat.decode(part.replace('-', '+').replace('_', '/')).size in listOf(32, 1184)
            }.getOrDefault(false) }
        }
    }
}

private fun Map<String, JsonElement>.obj(key: String): JsonObject = get(key) as? JsonObject ?: JsonObject(emptyMap())
private fun Map<String, JsonElement>.str(key: String): String = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
private fun Map<String, JsonElement>.stringFields(vararg keys: String): Boolean = keys.all { key ->
    !containsKey(key) || (get(key) as? JsonPrimitive)?.isString == true
}

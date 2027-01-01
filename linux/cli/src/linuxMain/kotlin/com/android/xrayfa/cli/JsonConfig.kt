package com.android.xrayfa.cli

import com.android.xrayfa.config.JsonVpnConfig
import com.android.xrayfa.config.XDriveForm
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private fun JsonObject.entryIgnoreCase(name: String) =
    entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

private fun isXDriveOutbound(outbound: JsonObject): Boolean {
    val stream = outbound.entryIgnoreCase("streamSettings") as? JsonObject ?: return false
    val network = (stream.entryIgnoreCase("network") as? JsonPrimitive)?.contentOrNull
    return network.equals("xdrive", ignoreCase = true)
}

private fun isLocalXDriveOutbound(outbound: JsonObject): Boolean {
    if (!isXDriveOutbound(outbound)) return false
    val stream = outbound.entryIgnoreCase("streamSettings") as? JsonObject ?: return false
    val drive = stream.entryIgnoreCase("xdriveSettings") as? JsonObject ?: return false
    val service = (drive.entryIgnoreCase("service") as? JsonPrimitive)?.contentOrNull
    return service.equals("local", ignoreCase = true)
}

/** Import outbound configurations without permitting additional listeners or file logging. */
internal fun inspectCliJson(text: String): JsonObject {
    val root = JsonVpnConfig.inspect(text)
    if (!root.keys.all { it in setOf("outbounds", "routing", "dns", "policy", "inbounds", "log") })
        fail(ExitCode.CONFIGURATION, "JSON contains unsupported top-level services")
    val dns = root["dns"] as? JsonObject
    if (
        dns != null &&
            dns.entries.any { (k, v) ->
                k.equals("script", ignoreCase = true) &&
                    v !is JsonNull &&
                    (v !is JsonPrimitive || v.content.isNotBlank())
            }
    ) {
        fail(ExitCode.CONFIGURATION, "External DNS script files are unsupported in CLI JSON")
    }
    val rules = root["routing"]?.jsonObject?.get("rules")?.jsonArray.orEmpty()
    if (rules.any { "inboundTag" in it.jsonObject } && root["inbounds"]?.jsonArray.orEmpty().size > 1)
        fail(ExitCode.CONFIGURATION,
            "JSON routing uses inboundTag with multiple inbounds; CLI provides one local SOCKS5 inbound and cannot choose the original inbound")
    val xdrive = root.getValue("outbounds").jsonArray.any { isXDriveOutbound(it.jsonObject) }
    if (xdrive) {
        val form = XDriveForm.fromJson(text)
        if (form == null || form.issue() != null)
            fail(ExitCode.CONFIGURATION, "Complete XDRIVE storage settings are required")
    }
    return root
}

internal fun isImportedJson(record: JsonObject): Boolean =
    record["protocol"] == JsonPrimitive("json-config")

internal fun nodeSocksConfig(
    record: JsonObject,
    outbound: JsonObject,
    level: LogLevel,
    routing: JsonObject? = null,
    socksPort: Int = SOCKS_PORT,
    httpPort: Int? = null,
): JsonObject {
    if (!isImportedJson(record)) return socksConfig(outbound, level, routing, socksPort, httpPort)
    val source = inspectCliJson(record.getValue("url").jsonPrimitive.content)
    val transport = socksConfig(outbound, level, routing = null, socksPort = socksPort, httpPort = null)
    val soleOriginal = source["inbounds"]?.jsonArray?.singleOrNull() as? JsonObject
    val originalTag = (soleOriginal?.get("tag") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    val originalSniffing = soleOriginal?.get("sniffing") as? JsonObject
    val referencedTags = source["routing"]?.jsonObject?.get("rules")?.jsonArray.orEmpty()
        .flatMap { it.jsonObject["inboundTag"]?.jsonArray.orEmpty() }
        .map { it.jsonPrimitive.content }.toSet()
    if (httpPort != null && referencedTags.isNotEmpty()) {
        fail(
            ExitCode.CONFIGURATION,
            "--http-port cannot be combined with imported JSON that routes by inboundTag",
        )
    }
    // Preserve the sole original inbound's identity and sniffing. An untagged/replaced set of
    // inbounds must not accidentally activate a previously unmatched rule.
    val tag = originalTag ?: generateSequence("socks") { "$it-1" }.first { it !in referencedTags }
    val socks = socksInbound(port = socksPort, tag = tag, sniffing = originalSniffing)
    val inbounds = buildList {
        add(socks)
        if (httpPort != null) {
            val httpTag = generateSequence("http") { "$it-1" }.first { it != tag && it !in referencedTags }
            add(httpInbound(port = httpPort, tag = httpTag, sniffing = originalSniffing))
        }
    }
    return JsonObject(source + mapOf("inbounds" to JsonArray(inbounds), "log" to transport.getValue("log")))
}

/** TUN owns DNS/routing; reject imported policies instead of silently discarding them. */
internal fun nodeTunOutbound(record: JsonObject, outbound: JsonObject): JsonObject {
    if (!isImportedJson(record)) return outbound
    val source = inspectCliJson(record.getValue("url").jsonPrimitive.content)
    val outbounds = source.getValue("outbounds").jsonArray
    if (outbounds.size != 1 ||
        source.keys.any { it in setOf("routing", "dns", "policy") })
        fail(ExitCode.CONFIGURATION,
            "TUN JSON requires one outbound with managed DNS/routing; imported chains, routing, DNS and policy are unsupported")
    if (isLocalXDriveOutbound(outbounds.single().jsonObject))
        fail(ExitCode.CONFIGURATION,
            "XDRIVE local storage backend is unsupported in privileged TUN mode")
    return outbound
}

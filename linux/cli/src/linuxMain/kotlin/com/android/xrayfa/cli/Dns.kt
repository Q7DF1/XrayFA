@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_millis
import com.android.xrayfa.cli.host.xf_mode
import com.android.xrayfa.common.utils.calculateBytesHash
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import platform.posix.F_OK
import platform.posix.access
import platform.posix.chmod
import platform.posix.getpid
import platform.posix.rename
import platform.posix.symlink
import platform.posix.unlink
import platform.posix.usleep

private const val STATIC_BACKEND = "static-resolv.conf"
private const val RESOLVED_RUNTIME_DIR = "/run/systemd/resolve"
private const val DEFAULT_RESOLV_MODE = 420 // 0644

private fun readResolvConfTextBestEffort(): String? =
    try {
        readBytes(RESOLV_CONF, max = 256 * 1024, missing = true, follow = true)?.decodeToString()
    } catch (_: Exception) {
        null
    }

private fun resolvedAvailable(resolvePath: String?, context: OperationContext): Boolean {
    if (resolvePath == null) return false
    // systemd-resolved always creates /run/systemd/resolve via RuntimeDirectory=systemd/resolve.
    // Avoid spawning a probe subprocess when the daemon runtime directory is absent.
    if (access(RESOLVED_RUNTIME_DIR, F_OK) != 0) return false
    val legacy = SystemToolSearch.isLegacySystemdResolve(resolvePath)
    val probeArgs = if (legacy) listOf("--status") else listOf("status")
    val probe =
        try {
            tool(resolvePath, probeArgs, timeout = 2000, context = context)
        } catch (e: CliError) {
            if (e.exitCode == ExitCode.RECOVERY) throw e
            return false
        } catch (_: Exception) {
            return false
        }
    return ResolverDetection.shouldUseSystemdResolved(
        probeSucceeded = probe.exit == 0 && !probe.timedOut,
        probeOutput = probe.output,
        resolvConfLinkTarget = linkTarget(RESOLV_CONF),
        resolvConfText = readResolvConfTextBestEffort(),
    )
}

private fun staticResolverSnapshot(): JsonObject {
    val symlinkTarget = linkTarget(RESOLV_CONF)
    val bytes =
        try {
            readBytes(RESOLV_CONF, max = 256 * 1024, follow = true)
        } catch (_: CliError) {
            null
        }
            ?: fail(
                ExitCode.DEPENDENCY,
                if (symlinkTarget != null) {
                    "Cannot read /etc/resolv.conf (broken or unreadable symlink to $symlinkTarget)"
                } else {
                    "Cannot read /etc/resolv.conf"
                },
            )
    val text = bytes.decodeToString()
    val nameservers = ResolverDetection.parseResolvConfNameservers(text)
    if (nameservers.isEmpty()) fail(ExitCode.DEPENDENCY, "/etc/resolv.conf has no nameserver")
    val search = ResolverDetection.parseResolvConfSearch(text)
    val observedMode = xf_mode(RESOLV_CONF).toInt().takeIf { it != 0 } ?: DEFAULT_RESOLV_MODE
    return buildJsonObject {
        put("backend", STATIC_BACKEND)
        put("path", RESOLV_CONF)
        symlinkTarget?.let { put("linkTarget", it) }
        put("mode", observedMode)
        put("text", text)
        put("sha256", calculateBytesHash(bytes))
        put("nameservers", JsonArray(nameservers.map(::JsonPrimitive)))
        put("search", search)
    }
}

internal fun staticResolverMatchesBaseline(current: JsonObject, baseline: JsonObject): Boolean {
    if (current["backend"]?.jsonPrimitive?.content != STATIC_BACKEND) return false
    val baselineLink = baseline["linkTarget"]?.jsonPrimitive?.contentOrNull
    if (baselineLink != null) {
        return current["linkTarget"]?.jsonPrimitive?.contentOrNull == baselineLink
    }
    return resolverStructured(current) == baseline
}

/** Typed resolver values alongside raw evidence for systemd-resolved. */
internal fun resolverStructured(snapshot: JsonObject): JsonObject {
    if (snapshot["backend"]?.jsonPrimitive?.content == STATIC_BACKEND) return snapshot
    snapshot["structured"]?.jsonObject?.let {
        return it
    }
    val links = mutableMapOf<String, MutableMap<String, JsonElement>>()
    val global = mutableMapOf<String, JsonElement>()
    val line = Regex("Link ([0-9]+) \\(([^)]+)\\): *(.*)")
    var mode = "unknown"
    for ((kind, key) in
        listOf(
            "dns" to "dns",
            "domain" to "domains",
            "default-route" to "defaultRoute",
        )) for (raw in snapshot.getValue(kind).jsonPrimitive.content.lines()) {
        val text = raw.trim()
        if (text.startsWith("resolv.conf mode:")) {
            mode = text.substringAfter(':').trim()
            continue
        }
        if (text.startsWith("Global:") && kind != "default-route") {
            global[key] =
                JsonArray(
                    text
                        .substringAfter(':')
                        .trim()
                        .split(Regex("\\s+"))
                        .filter { it.isNotEmpty() }
                        .map(::JsonPrimitive)
                )
            continue
        }
        val match = line.matchEntire(text) ?: continue
        val index = match.groupValues[1]
        val name = match.groupValues[2]
        val value = match.groupValues[3]
        val link =
            links.getOrPut(index) {
                mutableMapOf(
                    "ifindex" to JsonPrimitive(index.toInt()),
                    "name" to JsonPrimitive(name),
                )
            }
        if (link["name"] != JsonPrimitive(name))
            fail(ExitCode.DEPENDENCY, "Resolver link identity changed during observation")
        link[key] =
            if (kind == "default-route") {
                if (value !in setOf("yes", "no"))
                    fail(ExitCode.DEPENDENCY, "Unsupported resolved DefaultRoute value")
                JsonPrimitive(value == "yes")
            } else
                JsonArray(
                    value.split(Regex("\\s+")).filter { it.isNotEmpty() }.map(::JsonPrimitive)
                )
    }
    for (link in links.values) if (listOf("dns", "domains", "defaultRoute").any { it !in link })
        fail(ExitCode.DEPENDENCY, "Incomplete per-link resolver observation")
    return buildJsonObject {
        put("global", JsonObject(global))
        put("links", JsonObject(links.mapValues { JsonObject(it.value) }))
        putJsonObject("owner") {
            put("resolvConfTarget", linkTarget(RESOLV_CONF) ?: "regular-or-unreadable")
            put("mode", mode)
        }
    }
}

/** Parse Ubuntu 18.04 systemd-resolve --status into the common resolver shape. */
private fun legacyResolverStructured(text: String): JsonObject {
    val links = mutableMapOf<String, MutableMap<String, JsonElement>>()
    val globalDns = mutableListOf<JsonPrimitive>()
    val globalDomains = mutableListOf<JsonPrimitive>()
    var current: MutableMap<String, JsonElement>? = null
    var pending: String? = null
    fun addValues(target: MutableList<JsonPrimitive>, value: String) {
        value
            .split(Regex("\\s+"))
            .filter { it.contains('.') || it.contains(':') }
            .forEach { target += JsonPrimitive(it) }
    }
    fun addCurrent(key: String, value: String) {
        val target = current ?: return
        val values = value.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val old = target[key]?.jsonArray?.toMutableList() ?: mutableListOf()
        target[key] = JsonArray(old + values.map(::JsonPrimitive))
    }
    for (raw in text.lineSequence()) {
        val line = raw.trim()
        if (line == "Global") {
            current = null
            pending = "global"
            continue
        }
        val match = Regex("Link ([0-9]+) \\(([^)]+)\\)").matchEntire(line)
        if (match != null) {
            val index = match.groupValues[1]
            current =
                links.getOrPut(index) {
                    mutableMapOf(
                        "ifindex" to JsonPrimitive(index.toInt()),
                        "name" to JsonPrimitive(match.groupValues[2]),
                    )
                }
            pending = null
            continue
        }
        when {
            line.startsWith("DNS Servers:") -> {
                pending = "dns"
                val value = line.substringAfter(':').trim()
                if (current == null) addValues(globalDns, value) else addCurrent("dns", value)
            }
            line.startsWith("DNS Domain:") -> {
                pending = "domains"
                val value = line.substringAfter(':').trim()
                if (current == null) addValues(globalDomains, value)
                else addCurrent("domains", value)
            }
            line.startsWith("Protocols:") -> {
                current?.set("defaultRoute", JsonPrimitive("+DefaultRoute" in line))
                pending = null
            }
            line.startsWith("DNSSEC NTA:") ||
                line.startsWith("Current Scopes:") ||
                line.startsWith("LLMNR setting:") ||
                line.startsWith("MulticastDNS setting:") ||
                line.startsWith("DNSSEC setting:") ||
                line.startsWith("DNSSEC supported:") -> pending = null
            line.isEmpty() -> pending = null
            pending == "dns" && current != null -> addCurrent("dns", line)
            pending == "domains" && current != null -> addCurrent("domains", line)
            pending == "global" && line.startsWith("DNS Servers:") ->
                addValues(globalDns, line.substringAfter(':').trim())
        }
    }
    links.values.forEach {
        if (!it.containsKey("dns")) it["dns"] = JsonArray(emptyList())
        if (!it.containsKey("domains")) it["domains"] = JsonArray(emptyList())
        if (!it.containsKey("defaultRoute")) it["defaultRoute"] = JsonPrimitive(false)
    }
    return buildJsonObject {
        put(
            "global",
            buildJsonObject {
                put("dns", JsonArray(globalDns.distinct()))
                put("domains", JsonArray(globalDomains.distinct()))
            },
        )
        put("links", JsonObject(links.mapValues { JsonObject(it.value) }))
        putJsonObject("owner") {
            put("resolvConfTarget", linkTarget(RESOLV_CONF) ?: "regular-or-unreadable")
            put("mode", xf_mode(RESOLV_CONF).toInt())
        }
    }
}

internal fun resolverSnapshot(context: OperationContext = OperationContext()): JsonObject {
    context.timeout(xf_millis(), 5000)
    val resolvePath = findResolverTool()
    if (resolvePath == null || !resolvedAvailable(resolvePath, context)) return staticResolverSnapshot()
    if (SystemToolSearch.isLegacySystemdResolve(resolvePath)) {
        val status = command(resolvePath, "--status", context = context)
        return buildJsonObject {
            put("backend", "systemd-resolved")
            put("structured", legacyResolverStructured(status))
        }
    }
    var last: CliError? = null
    repeat(5) {
        try {
            val raw = buildJsonObject {
                for (kind in listOf("dns", "domain", "default-route")) put(
                    kind,
                    command(resolvePath, kind, context = context),
                )
            }
            return JsonObject(
                raw.toMutableMap().apply {
                    put("backend", JsonPrimitive("systemd-resolved"))
                    put("structured", resolverStructured(raw))
                }
            )
        } catch (e: CliError) {
            if (e.exitCode != ExitCode.DEPENDENCY) throw e
            last = e
            usleep(10000u)
        }
    }
    throw last ?: CliError(ExitCode.DEPENDENCY, "Resolver observation failed")
}

private fun staticResolverText(before: String, policy: TunPolicy): String =
    ResolverDetection.rewriteStaticResolvConf(before, policy.dns)

private fun replaceStaticResolver(
    expectedCurrentLinkTarget: String?,
    text: String,
    mode: Int,
) {
    if (linkTarget(RESOLV_CONF) != expectedCurrentLinkTarget)
        fail(ExitCode.RECOVERY, "/etc/resolv.conf link state changed unexpectedly; refusing replacement")
    // /etc/resolv.conf may be on a different filesystem from /run. Keep the
    // temporary file beside the target so rename(2) remains atomic.
    val path = "/etc/.xrayfa-resolv-${getpid()}-${xf_millis()}"
    newFile(path, text)
    val fileMode = mode.takeIf { it != 0 } ?: DEFAULT_RESOLV_MODE
    if (chmod(path, fileMode.toUInt()) != 0) {
        unlink(path)
        fail(ExitCode.EXECUTION, "Cannot set /etc/resolv.conf mode")
    }
    if (rename(path, RESOLV_CONF) != 0) {
        unlink(path)
        fail(ExitCode.EXECUTION, "Cannot atomically replace /etc/resolv.conf")
    }
}

private fun restoreStaticResolverSymlink(target: String) {
    if (linkTarget(RESOLV_CONF) != null)
        fail(ExitCode.RECOVERY, "/etc/resolv.conf changed to a symlink; refusing replacement")
    val path = "/etc/.xrayfa-resolv-${getpid()}-${xf_millis()}"
    if (symlink(target, path) != 0) {
        fail(ExitCode.EXECUTION, "Cannot create temporary /etc/resolv.conf symlink")
    }
    if (rename(path, RESOLV_CONF) != 0) {
        unlink(path)
        fail(ExitCode.EXECUTION, "Cannot atomically restore /etc/resolv.conf symlink")
    }
}

internal fun resolverWithoutLink(snapshot: JsonObject, index: String): JsonObject {
    val structured = resolverStructured(snapshot)
    if (structured["backend"]?.jsonPrimitive?.content == STATIC_BACKEND) return structured
    return JsonObject(
        structured.toMutableMap().apply {
            put(
                "links",
                JsonObject(structured.getValue("links").jsonObject.filterKeys { it != index }),
            )
        }
    )
}

internal fun setSessionDns(
    lease: NetworkLease,
    kind: String,
    value: String = "",
    context: OperationContext = OperationContext(),
) {
    val policy = TunPolicy.fromJournal(lease.record)
    if (kind !in setOf("dns", "domain", "default-route", "revert"))
        fail(ExitCode.IO, "Unknown resolver mutation")
    val before = resolverSnapshot(context)
    lease.update(
        JournalField.RESOLVER_STEP_BEFORE to before,
        JournalField.RESOLVER_STEP_INTENT to
            buildJsonObject {
                put("kind", kind)
                put("value", value)
            },
    )
    if (before["backend"]?.jsonPrimitive?.content == STATIC_BACKEND) {
        val baseline = lease.record.getValue("baseline").jsonObject.getValue("resolver").jsonObject
        val baselineLink = baseline["linkTarget"]?.jsonPrimitive?.contentOrNull
        if (kind == "revert") {
            if (baselineLink != null) {
                restoreStaticResolverSymlink(baselineLink)
            } else {
                replaceStaticResolver(
                    expectedCurrentLinkTarget = null,
                    text = baseline.getValue("text").jsonPrimitive.content,
                    mode = baseline.getValue("mode").jsonPrimitive.int,
                )
            }
        } else {
            if (kind != "dns" || value != policy.dns)
                fail(
                    ExitCode.DEPENDENCY,
                    "Static resolver supports only virtual DNS assignment",
                )
            val targetText = staticResolverText(before.getValue("text").jsonPrimitive.content, policy)
            val beforeLink = before["linkTarget"]?.jsonPrimitive?.contentOrNull
            val targetMode =
                if (beforeLink != null) DEFAULT_RESOLV_MODE
                else before.getValue("mode").jsonPrimitive.int
            replaceStaticResolver(
                expectedCurrentLinkTarget = beforeLink,
                text = targetText,
                mode = targetMode,
            )
        }
    } else {
        val resolvePath =
            findResolverTool(requireTrusted = true)
                ?: fail(ExitCode.DEPENDENCY, "Missing required system tool: resolvectl")
        val tun = lease.record.getValue("tunAfter").jsonObject
        val index = tun.getValue("ifindex").jsonPrimitive.content
        if (SystemToolSearch.isLegacySystemdResolve(resolvePath)) {
            val name = tun.getValue("ifname").jsonPrimitive.content
            when (kind) {
                "dns" ->
                    lease.mutate(
                        resolvePath,
                        "--set-dns=$value",
                        "--interface=$name",
                        context = context,
                    )
                "domain" ->
                    lease.mutate(
                        resolvePath,
                        "--set-domain=$value",
                        "--interface=$name",
                        context = context,
                    )
                // systemd-resolve 237 has no --set-default-route; ~. is the
                // route-only domain used above and expresses this policy.
                "default-route" -> {}
                "revert" ->
                    lease.mutate(resolvePath, "--revert", "--interface=$name", context = context)
            }
        } else if (kind == "revert") lease.mutate(resolvePath, kind, index, context = context)
        else lease.mutate(resolvePath, kind, index, value, context = context)
    }
    val after = resolverSnapshot(context)
    if (kind == "revert")
        lease.update(
            JournalField.RESOLVER_CLEANUP_AFTER to after,
            JournalField.RESOLVER_RESTORED to JsonPrimitive(true),
        )
    else lease.update(JournalField.RESOLVER_AFTER to after)
}

internal fun resolverOwnedLinkMatches(
    current: JsonObject,
    expected: JsonObject,
    index: String,
): Boolean {
    if (
        expected["backend"]?.jsonPrimitive?.content == STATIC_BACKEND ||
            current["backend"]?.jsonPrimitive?.content == STATIC_BACKEND
    ) {
        return resolverStructured(current) == resolverStructured(expected)
    }
    val currentLink = resolverStructured(current)["links"]?.jsonObject?.get(index) ?: return false
    val expectedLink = resolverStructured(expected)["links"]?.jsonObject?.get(index) ?: return false
    return currentLink == expectedLink
}

internal fun resolverMayRevert(record: JsonObject, current: JsonObject, index: String): Boolean {
    val policy = TunPolicy.fromJournal(record)
    record["resolverAfter"]?.jsonObject?.let {
        if (resolverOwnedLinkMatches(current, it, index)) return true
    }
    val before = record["resolverStepBefore"]?.jsonObject ?: return false
    val intent = record["resolverStepIntent"]?.jsonObject ?: return false
    if (before["backend"]?.jsonPrimitive?.content == STATIC_BACKEND) return false
    val old = resolverStructured(before)
    val now = resolverStructured(current)
    val a = old.getValue("links").jsonObject[index]?.jsonObject ?: return false
    val b = now.getValue("links").jsonObject[index]?.jsonObject ?: return false
    val expected = a.toMutableMap()
    val value = intent.getValue("value").jsonPrimitive.content
    when (intent.getValue("kind").jsonPrimitive.content) {
        "dns" -> {
            if (value != policy.dns) return false
            expected["dns"] = JsonArray(listOf(JsonPrimitive(value)))
        }
        "domain" -> {
            if (value != "~.") return false
            expected["domains"] = JsonArray(listOf(JsonPrimitive(value)))
            expected["defaultRoute"] = b.getValue("defaultRoute")
        }
        "default-route" -> {
            if (value != "true") return false
            expected["defaultRoute"] = JsonPrimitive(true)
        }
        "revert" -> {
            expected["dns"] = JsonArray(emptyList())
            expected["domains"] = JsonArray(emptyList())
            expected["defaultRoute"] = b.getValue("defaultRoute")
        }
        else -> return false
    }
    return JsonObject(expected) == b
}

internal fun resolverAlreadyReleased(
    record: JsonObject,
    current: JsonObject,
    index: String,
): Boolean {
    val baseline = record["baseline"]?.jsonObject?.get("resolver")?.jsonObject ?: return false
    if (baseline["backend"]?.jsonPrimitive?.content == STATIC_BACKEND)
        return staticResolverMatchesBaseline(current, baseline)
    val policy = TunPolicy.fromJournal(record)
    val link =
        resolverStructured(current).getValue("links").jsonObject[index]?.jsonObject ?: return true
    val dns = link.getValue("dns").jsonArray.map { it.jsonPrimitive.content }
    val domains = link.getValue("domains").jsonArray.map { it.jsonPrimitive.content }
    return policy.dns !in dns && "~." !in domains
}

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_interrupted
import com.android.xrayfa.cli.host.xf_millis
import com.android.xrayfa.cli.host.xf_udp_exchange
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import platform.posix.usleep

internal fun awaitTunReadiness(
    core: RunningCore,
    lease: NetworkLease,
    log: LogSession,
    policy: TunPolicy,
): JsonObject {
    val deadline = xf_millis() + 10000
    var tun: JsonObject? = null
    var tunConfigured = false
    while (xf_millis() < deadline && xf_interrupted() == 0) {
        core.tick()
        if (core.exitCode != null)
            fail(ExitCode.EXECUTION, "Core exited before readiness; core_exit=${core.exitCode}")
        if (!tunConfigured && tunLinkIdentity() != null) {
            ensureTunNetwork(lease, log)
            tunConfigured = true
        }
        tun = tunIdentity()
        if (tun != null && policy.ready(tun, ipJson("route", "show").map { it.jsonObject })) break
        tun = null
        usleep(20000u)
    }
    if (xf_interrupted() != 0) throw RuntimeStop()
    if (tun == null) fail(ExitCode.EXECUTION, "TUN readiness deadline exceeded")
    if (!policy.ready(tun, ipJson("route", "show").map { it.jsonObject }))
        fail(ExitCode.EXECUTION, "Unexpected TUN parameters or routes")
    lease.advance(SessionPhase.TUN_READY, JournalField.TUN_AFTER to tun)
    lease.update(
        JournalField.ROUTES_AFTER to ipJson("route", "show", "table", "all"),
        JournalField.RULES_AFTER to ipJson("rule"),
    )
    return tun
}

internal fun verifyVirtualDnsPath(policy: TunPolicy) {
    val response = ByteArray(512)
    repeat(2) { attempt ->
        val txId = ((xf_millis() xor (attempt.toLong() * 0x5A5AL)).toInt() and 0xFFFF).let {
            if (it == 0) 1 else it
        }
        val query = DnsProbeCodec.buildAQuery("example.com", txId)
        val received = query.usePinned { req ->
            response.usePinned { resp ->
                xf_udp_exchange(
                    policy.dns,
                    53,
                    req.addressOf(0).reinterpret(),
                    query.size,
                    resp.addressOf(0).reinterpret(),
                    response.size,
                    2500,
                )
            }
        }
        if (received > 0 && DnsProbeCodec.hasValidAResponse(response.copyOf(received), txId)) {
            return
        }
        if (xf_interrupted() != 0) throw RuntimeStop()
    }
    fail(ExitCode.EXECUTION, "Virtual DNS ${policy.dns}:53 did not return a valid A response")
}

internal fun configureSessionResolver(lease: NetworkLease, policy: TunPolicy) {
    lease.advance(SessionPhase.RESOLVER_INTENT, JournalField.RESOLVER_INTENT to JsonPrimitive(true))
    val backend = resolverSnapshot().getValue("backend").jsonPrimitive.content
    if (backend == "static-resolv.conf") setSessionDns(lease, "dns", policy.dns)
    else
        for ((kind, value) in
            listOf("dns" to policy.dns, "domain" to "~.", "default-route" to "true")) setSessionDns(
            lease,
            kind,
            value,
        )
    val resolver = resolverSnapshot()
    if (backend == "static-resolv.conf") {
        if (
            resolver.getValue("nameservers").jsonArray.none {
                it.jsonPrimitive.content == policy.dns
            }
        )
            fail(ExitCode.EXECUTION, "Static resolver did not select virtual DNS")
    } else {
        val tunForResolver =
            tunIdentity()
                ?: fail(ExitCode.EXECUTION, "TUN disappeared before resolver verification")
        val link =
            resolverStructured(resolver)
                .getValue("links")
                .jsonObject
                .getValue(tunForResolver.getValue("ifindex").jsonPrimitive.content)
                .jsonObject
        if (
            policy.dns !in link.getValue("dns").jsonArray.map { it.jsonPrimitive.content } ||
                "~." !in link.getValue("domains").jsonArray.map { it.jsonPrimitive.content }
        )
            fail(ExitCode.EXECUTION, "System resolver did not select virtual DNS")
    }
    lease.advance(SessionPhase.RUNNING)
}

internal fun superviseSession(
    core: RunningCore,
    lease: NetworkLease,
    log: LogSession,
    plan: NetworkPlan,
    tun: JsonObject,
) {
    var inspected = xf_millis()
    while (xf_interrupted() == 0) {
        core.tick()
        if (core.exitCode != null)
            fail(ExitCode.EXECUTION, "Core exited unexpectedly; core_exit=${core.exitCode}")
        if (log.failed) fail(ExitCode.LOG, "Runtime log persistence failed")
        if (xf_millis() - inspected >= 500) {
            if (
                normalizedNetwork(tunIdentity() ?: fail(ExitCode.EXECUTION, "TUN disappeared")) !=
                    normalizedNetwork(tun)
            )
                fail(ExitCode.EXECUTION, "TUN identity/parameters changed")
            if (nftState(plan.table) != lease.record["nftAfter"])
                fail(ExitCode.EXECUTION, "IPv6 protection changed")
            if (resolverSnapshot() != lease.record["resolverAfter"])
                fail(ExitCode.EXECUTION, "System resolver configuration changed")
            var observedRoutes = ipJson("route", "show", "table", "all")
            val initialObservedRoutes = observedRoutes
            val expectedRoutes = lease.record.getValue("routesAfter")
            val baselineRoutes = plan.baseline.getValue("routes")
            if (connectivityMetricTransition(baselineRoutes, expectedRoutes, observedRoutes, plan.underlay)) {
                val deadline = xf_millis() + 250
                do {
                    usleep(50000u)
                    core.tick()
                    if (core.exitCode != null)
                        fail(ExitCode.EXECUTION, "Core exited during DHCP route replacement")
                    if (xf_interrupted() != 0) return
                    observedRoutes = ipJson("route", "show", "table", "all")
                } while (xf_millis() < deadline && connectivityMetricTransition(baselineRoutes, expectedRoutes, observedRoutes, plan.underlay))
                if (routeDifference(expectedRoutes, observedRoutes) == null)
                    log.event("network", "Underlay DHCP default route replacement completed within the bounded observation window", force = true)
            }
            routeDifference(expectedRoutes, observedRoutes)?.let { difference ->
                if (connectivityMetricChange(baselineRoutes, expectedRoutes, observedRoutes, plan.underlay)) {
                    lease.update(JournalField.ROUTES_AFTER to observedRoutes)
                    log.event("network", "Underlay DHCP default connectivity metric penalty changed; gateway, interface and other routes unchanged", force = true)
                    return@let
                }
                try {
                    lease.update(JournalField.ROUTE_DRIFT to buildJsonObject {
                        put("utc", utc())
                        put("expected", expectedRoutes)
                        put("initialObserved", initialObservedRoutes)
                        put("observed", observedRoutes)
                        put("summary", difference)
                    })
                } catch (_: Exception) {
                    log.event("error", "Cannot persist route difference snapshot", severity = LogLevel.ERROR, force = true)
                }
                fail(ExitCode.EXECUTION, "Routing configuration changed: $difference")
            }
            if (ipJson("rule") != lease.record["rulesAfter"])
                fail(ExitCode.EXECUTION, "Routing rules changed")
            inspected = xf_millis()
        }
        usleep(10000u)
    }
}

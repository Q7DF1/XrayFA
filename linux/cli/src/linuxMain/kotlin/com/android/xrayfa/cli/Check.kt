@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_millis
import com.android.xrayfa.common.utils.calculateBytesHash
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import platform.posix.F_OK
import platform.posix.O_CLOEXEC
import platform.posix.O_NOFOLLOW
import platform.posix.O_TRUNC
import platform.posix.O_WRONLY
import platform.posix.access
import platform.posix.close
import platform.posix.fputs
import platform.posix.fsync
import platform.posix.geteuid
import platform.posix.open
import platform.posix.stderr

internal suspend fun checkNode(
    id: Int,
    output: String,
    coreOption: String?,
    level: LogLevel,
    mode: CliRouting,
    tun: Boolean = false,
    socksPort: Int = SOCKS_PORT,
    httpPort: Int? = null,
    assetsOption: String? = null,
): Int {
    val log = LogSession(id, level)
    var exitCode = ExitCode.EXECUTION
    var primaryFailureAt: Long? = null
    var coreExit: Int? = null
    var artifact: String? = null
    var configHash: String? = null
    var corePath: String? = null
    var coreHash: String? = null
    var coreVersion = ""
    var coreFd = -1
    var timeout = false
    var interrupted = false
    var reportReserved = false
    var reportPath: String? = null
    val parser = NodeParser()
    log.event("prepare", "START client=$VERSION logs=${log.path}", force = true)
    try {
        val node =
            storeLock { directory -> NodeStoreCodec.find(loadStore(directory), id) }
                ?: fail(ExitCode.NODE_MISSING, "Node ID does not exist")
        val prepared = prepareStoredNode(node, parser, log)
        log.event("prepare", "Node loaded: ${summary(prepared.record)}", force = true)
        val routing = if (!tun && isImportedJson(prepared.record)) null else mode.generatedRouting()
        val final =
            if (tun) {
                val tunOutbound = nodeTunOutbound(prepared.record, prepared.outbound)
                buildTunFinalConfig(
                    outbound = tunOutbound,
                    level = level,
                    underlay = "auto",
                    routing = routing,
                    socksPort = socksPort,
                    httpPort = httpPort,
                )
            } else {
                nodeSocksConfig(
                    record = prepared.record,
                    outbound = prepared.outbound,
                    level = level,
                    routing = routing,
                    socksPort = socksPort,
                    httpPort = httpPort,
                )
            }
        val inbounds = final.getValue("inbounds").jsonArray.map { it.jsonObject }
        val expectedPorts = if (httpPort != null) listOf(socksPort, httpPort) else listOf(socksPort)
        if (tun) {
            val expectedLocal = if (httpPort != null) listOf("socks", "http") else listOf("socks")
            require(inbounds.size == 1 + expectedLocal.size) { "Unexpected TUN inbound count" }
            require(inbounds.first().getValue("protocol").jsonPrimitive.content == "tun") {
                "Missing TUN inbound"
            }
            val locals = inbounds.drop(1)
            require(locals.map { it.getValue("protocol").jsonPrimitive.content } == expectedLocal) {
                "Unexpected TUN local proxy inbounds"
            }
            require(locals.map { it.getValue("port").jsonPrimitive.int } == expectedPorts) {
                "Unexpected TUN local proxy ports"
            }
            require(locals.all { it["listen"]?.jsonPrimitive?.content == "127.0.0.1" }) {
                "Local proxy inbounds must listen on 127.0.0.1"
            }
        } else {
            val expected = if (httpPort != null) listOf("socks", "http") else listOf("socks")
            require(inbounds.map { it.getValue("protocol").jsonPrimitive.content } == expected) {
                "Unexpected SOCKS/HTTP inbounds"
            }
            require(inbounds.map { it.getValue("port").jsonPrimitive.int } == expectedPorts) {
                "Unexpected local proxy ports"
            }
            require(inbounds.all { it["listen"]?.jsonPrimitive?.content == "127.0.0.1" }) {
                "Local proxy inbounds must listen on 127.0.0.1"
            }
        }
        val validatedAssets = validateExplicitAssets(assetsOption)
        val text = json.encodeToString(JsonObject.serializer(), final) + "\n"
        val path = absolute(output)
        val rp = path.removeSuffix(".json") + ".validation.json"
        if (access(path, F_OK) == 0 || access(rp, F_OK) == 0)
            fail(ExitCode.CONFLICT, "Output or validation report already exists")
        newFile(rp, "{}")
        reportReserved = true
        reportPath = rp
        newFile(path, text)
        artifact = path
        configHash = calculateBytesHash(text.encodeToByteArray())
        log.event("config", "Final JSON saved: $path sha256=$configHash", force = true)
        parser.adaptations.forEach { log.event("adapt", it, force = true) }
        val caller = callerIdentity()
        val privileged = geteuid() == 0u
        corePath = canonicalCore(locateCore(caller, coreOption))
        coreFd = openVerifiedCore(corePath, caller, privileged = privileged)
        val pinned = pinnedFdPath(coreFd)
        val assetDirectory = resolveAssetDirectory(corePath, validatedAssets, coreOption, privileged = privileged)
        if (routing != null) requireRoutingAssetsInDir(assetDirectory)
        coreHash = hashFile(pinned, follow = true)
        log.event("prepare", "Core path=$corePath sha256=$coreHash", force = true)
        val version = coreProcess(pinned, listOf("version"), log, 5000, assetDirectory = assetDirectory)
        if (version.exit != 0 || version.timedOut || version.interrupted) {
            primaryFailureAt = version.observedAtMillis
            fail(
                if (version.timedOut || version.interrupted) ExitCode.EXECUTION
                else ExitCode.DEPENDENCY,
                "Core version probe failed",
            )
        }
        coreVersion = version.output.trim()
        log.event("prepare", "Core version=$coreVersion", force = true)
        val result = coreProcess(
            pinned,
            listOf("run", "-test", "-c", path),
            log,
            assetDirectory = assetDirectory,
        )
        coreExit = result.exit
        timeout = result.timedOut
        interrupted = result.interrupted
        if (coreExit != 0 || timeout || interrupted) primaryFailureAt = result.observedAtMillis
        if (calculateBytesHash(readBytes(path)!!) != configHash)
            fail(ExitCode.CONFIGURATION, "Final JSON changed during validation")
        if (hashFile(pinned, follow = true) != coreHash)
            fail(ExitCode.DEPENDENCY, "Core identity changed during validation")
        exitCode =
            when {
                timeout || interrupted -> ExitCode.EXECUTION
                coreExit != 0 -> ExitCode.CONFIGURATION
                else -> ExitCode.SUCCESS
            }
        log.event(
            "validate",
            if (exitCode == ExitCode.SUCCESS) "Config validation passed; core_exit=0"
            else
                "Config validation failed; core_exit=$coreExit timeout=$timeout interrupted=$interrupted",
            severity = if (exitCode == ExitCode.SUCCESS) LogLevel.INFO else LogLevel.ERROR,
            force = true,
        )
    } catch (e: CliError) {
        if (primaryFailureAt == null) primaryFailureAt = xf_millis()
        exitCode = e.exitCode
        log.event("error", e.message, severity = LogLevel.ERROR, force = true)
    } catch (_: Exception) {
        if (primaryFailureAt == null) primaryFailureAt = xf_millis()
        exitCode = ExitCode.CONFIGURATION
        log.event(
            "error",
            "Configuration generation/validation failed",
            severity = LogLevel.ERROR,
            force = true,
        )
    } finally {
        if (coreFd >= 0) close(coreFd)
        exitCode = exitAfterLogging(exitCode, primaryFailureAt, log.failedAtMillis)
        log.event(
            "finish",
            "END client=$VERSION exit=${exitCode.value} core_exit=${coreExit ?: "not-executed"}",
            severity = if (exitCode == ExitCode.SUCCESS) LogLevel.INFO else LogLevel.ERROR,
            force = true,
        )
        log.close()
        val finalExit = exitAfterLogging(exitCode, primaryFailureAt, log.failedAtMillis)
        if (finalExit == ExitCode.LOG && exitCode != ExitCode.LOG)
            fputs("Log persistence failed; final check exit=11 (first observed failure)\n", stderr)
        exitCode = finalExit
        if (reportReserved) {
            val report =
                ValidationReport(
                        clientVersion = VERSION,
                        nodeId = id,
                        utc = utc(),
                        sessionId = log.session,
                        configPath = artifact,
                        configSha256 = configHash,
                        corePath = corePath,
                        coreVersion = coreVersion,
                        coreSha256 = coreHash,
                        coreExitCode = coreExit,
                        exitCode = exitCode,
                        timedOut = timeout,
                        interrupted = interrupted,
                        logPath = log.path,
                        adaptations = parser.adaptations.toList(),
                    )
                    .encode()
            try {
                writeValidationReport(reportPath!!, report)
            } catch (_: Exception) {
                if (exitCode == ExitCode.SUCCESS) exitCode = ExitCode.IO
                fputs("Validation report write failed\n", stderr)
            }
        }
    }
    return exitCode.value
}

private fun writeValidationReport(path: String, report: JsonObject) {
    val fd = open(path, O_WRONLY or O_TRUNC or O_NOFOLLOW or O_CLOEXEC)
    if (fd < 0) fail(ExitCode.IO, "Cannot write validation report")
    try {
        writeFd(
            fd,
            (json.encodeToString(JsonObject.serializer(), report) + "\n").encodeToByteArray(),
        )
        if (fsync(fd) != 0) fail(ExitCode.IO, "Report sync failed")
    } finally {
        close(fd)
    }
}

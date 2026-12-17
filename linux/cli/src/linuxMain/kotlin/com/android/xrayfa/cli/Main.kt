@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_signals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import platform.posix.exit
import platform.posix.fputs
import platform.posix.geteuid
import platform.posix.stderr
import platform.posix.umask

internal const val VERSION = "0.2.0-runtime-dev"
private val help =
    """XrayFA $VERSION — Linux SOCKS5/TUN client
Usage:
  xrayfa add [--strip-insecure] FILE | --link URI | --link-file FILE
  xrayfa ls
  xrayfa rm ID
  xrayfa clear
  xrayfa doctor [--tun] [--core PATH] [--assets DIR] [--json]
  xrayfa run [ID] [--tun] [--routing route|global] [--port PORT] [--http-port PORT] [--core PATH] [--assets DIR] [--log-level debug|info|warning|error]
  sudo xrayfa stop
  sudo xrayfa recover
  xrayfa check ID --output FILE [--tun] [--routing route|global] [--port PORT] [--http-port PORT] [--core PATH] [--assets DIR] [--log-level debug|info|warning|error]
  xrayfa logs [--system] [--tail N] [--follow]
  xrayfa --version | --help
run listens on 127.0.0.1:$SOCKS_PORT (or --port) in the foreground, with optional --http-port. Ctrl+C stops it.
--tun additionally takes over IPv4 routing and DNS; requires explicit sudo/root.
Generated configs use App routing rules with private-network bypass, ad-first blocking, and split DNS by default.
Global keeps proxy-only routing without geo files. Route mode requires non-symlink geoip.dat and geosite.dat.
stop/recover stop or restore TUN sessions, including legacy sessions.
System logs: /var/log/xrayfa/<UID>; recovery journal: /run/xrayfa/session.json
Private data: ~/.local/share/xrayfa; logs: ~/.local/state/xrayfa/logs
XRAYFA_HOME isolates add/ls/rm/check/user logs. Runtime commands use the passwd caller identity.
"""

internal fun options(
    args: List<String>,
    allowed: Set<String>,
    flags: Set<String> = emptySet(),
): Map<String, String> {
    val result = mutableMapOf<String, String>()
    var i = 0
    while (i < args.size) {
        val key = args[i++]
        if (key !in allowed || key in result) fail(ExitCode.USAGE, "Unknown or repeated option")
        result[key] =
            if (key in flags) "true"
            else {
                if (i == args.size || args[i].startsWith("--"))
                    fail(ExitCode.USAGE, "Missing option value")
                args[i++]
            }
    }
    return result
}

fun main(args: Array<String>) {
    umask(63u)
    xf_signals()
    val code =
        try {
            runBlocking {
                when (args.firstOrNull()) {
                    null,
                    "--help",
                    "-h" -> {
                        if (args.size > 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        println(help)
                        0
                    }
                    "--version" -> {
                        if (args.size != 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        println("XrayFA $VERSION")
                        0
                    }
                    "run" -> {
                        val idArgument = args.getOrNull(1)?.takeUnless { it.startsWith("--") }
                        val opt = options(
                            args.drop(if (idArgument == null) 1 else 2),
                            setOf("--core", "--assets", "--log-level", "--tun", "--routing", "--port", "--http-port"),
                            setOf("--tun"),
                        )
                        val mode = CliRouting.parse(opt["--routing"])
                        val (socksPort, httpPort) = resolveListenerPorts(opt["--port"], opt["--http-port"])
                        val assets = validateExplicitAssets(opt["--assets"])
                        val tun = "--tun" in opt
                        if (tun && geteuid() != 0u)
                            fail(ExitCode.PERMISSION, "TUN run requires root; invoke explicitly with sudo")
                        val id = if (idArgument != null) idArgument.toIntOrNull()?.takeIf { it > 0 }
                            ?: fail(ExitCode.USAGE, "Positive node ID required")
                        else if (tun) nodeSnapshot(callerIdentity(), null).getValue("id").jsonPrimitive.int
                        else storeLock { directory ->
                            val nodes = loadStore(directory).getValue("nodes").jsonArray
                            if (nodes.size != 1) fail(ExitCode.USAGE, "Use ls, then run ID; automatic selection requires exactly one node")
                            nodes.single().jsonObject.getValue("id").jsonPrimitive.int
                        }
                        val level = LogLevel.parse(opt["--log-level"] ?: "info")
                        if (tun) runNode(id, opt["--core"], level, mode, socksPort, httpPort, assets)
                        else runSocksNode(id, opt["--core"], level, mode, socksPort, httpPort, assets)
                    }
                    "stop" -> {
                        if (args.size != 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        stopSession()
                    }
                    "recover" -> {
                        if (args.size != 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        recoverSession()
                    }
                    "doctor" -> {
                        val opt = options(
                            args.drop(1),
                            setOf("--core", "--assets", "--json", "--tun"),
                            setOf("--json", "--tun"),
                        )
                        val assets = validateExplicitAssets(opt["--assets"])
                        if ("--tun" in opt) doctor(opt["--core"], "--json" in opt, assets)
                        else socksDoctor(opt["--core"], "--json" in opt, assets)
                    }
                    "add" -> {
                        val input = args.drop(1)
                        val positionalFile =
                            if (input.size == 1 && !input[0].startsWith("--")) input[0]
                            else if (input.size == 2 && input[0] == "--strip-insecure" && !input[1].startsWith("--")) input[1]
                            else if (input.size == 2 && input[1] == "--strip-insecure" && !input[0].startsWith("--")) input[0]
                            else null
                        val stripInsecure: Boolean
                        val opt: Map<String, String>
                        if (positionalFile != null) {
                            stripInsecure = "--strip-insecure" in input
                            opt = mapOf("--file" to positionalFile)
                        } else {
                            val parsed = options(
                                input,
                                setOf("--link", "--link-file", "--file", "--strip-insecure"),
                                setOf("--strip-insecure"),
                            )
                            stripInsecure = "--strip-insecure" in parsed
                            opt = parsed - "--strip-insecure"
                        }
                        if (opt.size != 1)
                            fail(ExitCode.USAGE, "Exactly one link source is required")
                        val link =
                            opt["--link"]
                                ?: readBytes(absolute((opt["--link-file"] ?: opt.getValue("--file"))), 1048576)!!
                                    .decodeToString()
                                    .trim()
                                    .also {
                                        if (it.isEmpty() || (!it.startsWith("{") && it.lines().size != 1))
                                            fail(
                                                ExitCode.USAGE,
                                                "File must contain one share link or JSON configuration",
                                            )
                                    }
                        val parser = NodeParser()
                        val node =
                            try {
                                parser.parse(link, stripInsecure = stripInsecure)
                            } catch (error: CliError) {
                                throw error
                            } catch (error: com.android.xrayfa.config.JsonConfigException) {
                                fail(ExitCode.CONFIGURATION, "Invalid JSON configuration: ${error.reason.name}")
                            } catch (_: Exception) {
                                fail(
                                    ExitCode.CONFIGURATION,
                                    "Invalid link or configuration",
                                )
                            }
                        val record = storeLock { directory ->
                            val store = loadStore(directory)
                            val id = store.getValue("nextId").jsonPrimitive.int
                            if (id == Int.MAX_VALUE) fail(ExitCode.IO, "Node ID range exhausted")
                            val n = nodeRecord(node, id)
                            saveStore(
                                buildJsonObject {
                                    put("schemaVersion", 1)
                                    put("nextId", id + 1)
                                    put("nodes", JsonArray(store.getValue("nodes").jsonArray + n))
                                },
                                directory,
                            )
                            n
                        }
                        parser.adaptations.forEach { println("Note: $it") }
                        println("Added node ${summary(record)}")
                        0
                    }
                    "rm" -> {
                        if (args.size != 2) fail(ExitCode.USAGE, "Usage: xrayfa rm ID")
                        val id = args[1].toIntOrNull()?.takeIf { it > 0 }
                            ?: fail(ExitCode.USAGE, "Positive node ID required")
                        removeNode(id)
                    }
                    "clear" -> {
                        if (args.size != 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        clearNodes()
                    }
                    "ls" -> {
                        if (args.size != 1) fail(ExitCode.USAGE, "Unexpected arguments")
                        storeLock { directory ->
                                loadStore(directory).getValue("nodes").jsonArray.map {
                                    summary(it.jsonObject)
                                }
                            }
                            .forEach(::println)
                        0
                    }
                    "check" -> {
                        val id =
                            args.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
                                ?: fail(ExitCode.USAGE, "Positive node ID required")
                        val opt = options(
                            args.drop(2),
                            setOf("--output", "--core", "--assets", "--log-level", "--routing", "--tun", "--port", "--http-port"),
                            setOf("--tun"),
                        )
                        val output = opt["--output"] ?: fail(ExitCode.USAGE, "--output is required")
                        val (socksPort, httpPort) = resolveListenerPorts(opt["--port"], opt["--http-port"])
                        val assets = validateExplicitAssets(opt["--assets"])
                        val level = LogLevel.parse(opt["--log-level"] ?: "info")
                        checkNode(
                            id = id,
                            output = output,
                            coreOption = opt["--core"],
                            level = level,
                            mode = CliRouting.parse(opt["--routing"]),
                            tun = "--tun" in opt,
                            socksPort = socksPort,
                            httpPort = httpPort,
                            assetsOption = assets,
                        )
                    }
                    "logs" -> {
                        val opt =
                            options(
                                args.drop(1),
                                setOf("--tail", "--follow", "--system"),
                                setOf("--follow", "--system"),
                            )
                        val tail =
                            opt["--tail"]?.toIntOrNull()
                                ?: if ("--tail" in opt) fail(ExitCode.USAGE, "Invalid tail count")
                                else 100
                        if (tail !in 0..10000) fail(ExitCode.USAGE, "Tail count must be 0..10000")
                        val directory =
                            if ("--system" in opt) {
                                if (geteuid() != 0u)
                                    fail(ExitCode.PERMISSION, "System logs require root")
                                callerIdentity().systemLogs
                            } else logDir
                        try {
                            showLogs(tail, "--follow" in opt, directory)
                        } catch (_: Exception) {
                            fail(ExitCode.LOG, "Cannot read/follow private logs")
                        }
                        0
                    }
                    else -> fail(ExitCode.USAGE, "Unknown command; see --help")
                }
            }
        } catch (e: CliError) {
            fputs("Error: ${e.message}\n", stderr)
            e.code
        } catch (_: Exception) {
            fputs("Error: operation failed\n", stderr)
            10
        }
    exit(code)
}

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_resolve_ipv4
import com.android.xrayfa.cli.host.xf_trusted_core
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.posix.O_CLOEXEC
import platform.posix.O_NOFOLLOW
import platform.posix.O_RDONLY
import platform.posix.X_OK
import platform.posix.access
import platform.posix.close
import platform.posix.getenv
import platform.posix.geteuid
import platform.posix.open
import platform.posix.realpath

/** Resolve a symlink/path to its canonical path, or null when missing or unreadable. */
internal fun canonicalPath(path: String): String? = memScoped {
    val buffer = allocArray<ByteVar>(4096)
    realpath(path, buffer)?.toKString()
}

private fun isTrustedExecutable(path: String): Boolean {
    val fd = open(path, O_RDONLY or O_NOFOLLOW or O_CLOEXEC)
    if (fd < 0) return false
    return try {
        xf_trusted_core(fd) != 0
    } finally {
        close(fd)
    }
}

/**
 * Dynamically locate a host system tool across standard FHS directories and `PATH`,
 * returning its canonical path so `O_NOFOLLOW` opens the real binary on every distribution.
 * When running as root, non-standard `PATH` candidates (and `requireTrusted` lookups) must be
 * root-owned regular files without group/other write permissions.
 */
internal fun findSystemTool(name: String, requireTrusted: Boolean = false): String? {
    val privileged = geteuid() == 0u
    val directories = SystemToolSearch.searchDirectories(getenv("PATH")?.toKString())
    for (dir in directories) {
        val candidate = if (dir == "/") "/$name" else "$dir/$name"
        if (access(candidate, X_OK) != 0) continue
        val resolved = canonicalPath(candidate) ?: continue
        if (access(resolved, X_OK) != 0) continue
        val mustVerifyTrust = requireTrusted || (privileged && !SystemToolSearch.isStandardDir(dir))
        if (mustVerifyTrust && !isTrustedExecutable(resolved)) continue
        return resolved
    }
    return null
}

internal fun findSystemToolAny(vararg names: String, requireTrusted: Boolean = false): String? =
    names.firstNotNullOfOrNull { findSystemTool(it, requireTrusted = requireTrusted) }

internal fun requireSystemTool(name: String, requireTrusted: Boolean = false): String =
    findSystemTool(name, requireTrusted = requireTrusted)
        ?: fail(ExitCode.DEPENDENCY, "Missing required system tool: $name")

internal fun findResolverTool(requireTrusted: Boolean = false): String? =
    findSystemToolAny("resolvectl", "systemd-resolve", requireTrusted = requireTrusted)

internal fun isKnownMutationHelper(path: String): Boolean {
    val recordedCanonical = canonicalPath(path)
    return SystemToolSearch.matchesCanonicalTool(path, recordedCanonical, findSystemTool("ip")) ||
        SystemToolSearch.matchesCanonicalTool(path, recordedCanonical, findSystemTool("nft")) ||
        SystemToolSearch.matchesCanonicalTool(path, recordedCanonical, findResolverTool())
}

/**
 * Authorize a pending mutation helper against the journal while supporting both canonical
 * tool paths and legacy journals recorded through distribution symlinks (e.g. `/usr/sbin/ip`).
 */
internal fun authorizeHostMutation(journal: RecoveryJournal, pending: PendingTool) {
    val recordedCanonical = canonicalPath(pending.path)
    fun effectiveToolPath(expectedCanonical: String?): String =
        if (SystemToolSearch.matchesCanonicalTool(pending.path, recordedCanonical, expectedCanonical)) {
            pending.path
        } else {
            expectedCanonical.orEmpty()
        }
    val ip = effectiveToolPath(findSystemTool("ip"))
    val nft = effectiveToolPath(findSystemTool("nft"))
    val resolve = effectiveToolPath(findResolverTool())
    val legacyResolve = resolve.isNotEmpty() && SystemToolSearch.isLegacySystemdResolve(resolve)
    authorizeMutation(journal, pending, ip, nft, resolve, legacyResolve)
}

internal fun isIpv4Literal(value: String): Boolean =
    value.split('.').let { parts ->
        parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 && it.isNotEmpty() }
    }

/**
 * Resolve a hostname to an IPv4 address using `getent` when installed (for bounded timeout),
 * falling back to POSIX `getaddrinfo` on systems without `getent`.
 */
internal fun resolveHostIpv4(address: String): String? {
    val getent = findSystemTool("getent")
    if (getent != null) {
        val result = tool(getent, listOf("ahostsv4", address))
        if (result.exit == 0 && !result.timedOut) {
            return result.output
                .lineSequence()
                .map { it.substringBefore(' ') }
                .firstOrNull(::isIpv4Literal)
        }
        return null
    }
    return memScoped {
        val buffer = allocArray<ByteVar>(64)
        if (xf_resolve_ipv4(address, buffer, 64) == 0) {
            buffer.toKString().takeIf(::isIpv4Literal)
        } else {
            null
        }
    }
}

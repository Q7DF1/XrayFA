@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_errno
import com.android.xrayfa.cli.host.xf_runtime_core
import com.android.xrayfa.cli.host.xf_trusted_core
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.posix.EINTR
import platform.posix.O_CLOEXEC
import platform.posix.O_NOFOLLOW
import platform.posix.O_RDONLY
import platform.posix.X_OK
import platform.posix.access
import platform.posix.close
import platform.posix.geteuid
import platform.posix.getpid
import platform.posix.getuid
import platform.posix.open
import platform.posix.read
import platform.posix.realpath

internal fun hashFile(path: String, follow: Boolean = false): String {
    // Core is larger than node/config files. Streaming avoids loading it into memory.
    val fd = open(path, O_RDONLY or (if (follow) 0 else O_NOFOLLOW) or O_CLOEXEC)
    if (fd < 0) fail(ExitCode.DEPENDENCY, "Cannot read executable for identity hash")
    try {
        // Public API provides a streaming digest factory on Linux.
        val digest = com.android.xrayfa.common.utils.LinuxDigest.create("SHA-256")
        val b = ByteArray(65536)
        while (true) {
            val n = b.usePinned { read(fd, it.addressOf(0), b.size.convert()).toInt() }
            if (n == 0) break
            if (n < 0) {
                if (xf_errno() == EINTR) continue
                fail(ExitCode.DEPENDENCY, "Cannot hash core")
            }
            digest.update(b, 0, n)
        }
        return digest.finalize().joinToString("") {
            (it.toInt() and 255).toString(16).padStart(2, '0')
        }
    } finally {
        close(fd)
    }
}

internal fun canonicalCore(path: String): String = memScoped {
    val b = allocArray<ByteVar>(4096)
    realpath(absolute(path), b)?.toKString()
        ?: fail(ExitCode.DEPENDENCY, "Core path does not exist")
}

internal fun pinnedFdPath(fd: Int): String = "/proc/${getpid()}/fd/$fd"

/**
 * Open and pin the core binary without following symlinks, enforcing ownership and non-writable
 * group/other permissions before hashing or executing it. System-installed privileged binaries
 * require a root-owned core so scoped sudo rules cannot execute a user-controlled binary as root.
 */
internal fun openVerifiedCore(
    corePath: String,
    caller: CallerIdentity,
    privileged: Boolean = geteuid() == 0u,
): Int {
    val fd = open(corePath, O_RDONLY or O_NOFOLLOW or O_CLOEXEC)
    if (fd < 0) fail(ExitCode.DEPENDENCY, "Cannot open core")
    val systemInstall = privileged && executableDir()?.let(CliPaths::isSystemExecutableDir) == true
    val trusted =
        if (systemInstall) xf_trusted_core(fd) != 0
        else if (privileged) xf_runtime_core(fd, caller.uid, if (caller.sudo) 1 else 0) != 0
        else xf_runtime_core(fd, getuid(), 1) != 0
    if (!trusted) {
        close(fd)
        fail(
            ExitCode.PERMISSION,
            when {
                systemInstall ->
                    "System-installed privileged CLI requires a root-owned core without group/other write permission"
                privileged ->
                    "Runtime core must be root-owned, or caller-owned when invoked via sudo, and not group/other writable"
                else ->
                    "Core must be a regular file owned by you or root, without group/other write permission"
            },
        )
    }
    if (access(corePath, X_OK) != 0) {
        close(fd)
        fail(ExitCode.PERMISSION, "Core is not executable")
    }
    return fd
}

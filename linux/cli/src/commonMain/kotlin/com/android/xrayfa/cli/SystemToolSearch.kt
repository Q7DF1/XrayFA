package com.android.xrayfa.cli

/**
 * Pure discovery and identity helpers for host system binaries so Linux CLI avoids
 * distribution-specific hardcoded paths such as `/usr/sbin/ip` vs `/usr/bin/ip`.
 */
internal object SystemToolSearch {
    val STANDARD_BIN_DIRS: List<String> = listOf(
        "/usr/bin",
        "/usr/sbin",
        "/bin",
        "/sbin",
        "/usr/local/bin",
        "/usr/local/sbin",
    )

    private val STANDARD_DIR_SET: Set<String> = STANDARD_BIN_DIRS.toSet()

    fun isStandardDir(directory: String): Boolean =
        directory.trimEnd('/').ifEmpty { "/" } in STANDARD_DIR_SET

    /**
     * Combine standard FHS directories with absolute entries from `PATH`, preserving
     * deterministic order and stripping blank, relative, or control-character entries.
     */
    fun searchDirectories(pathEnv: String?): List<String> {
        val result = LinkedHashSet<String>(STANDARD_BIN_DIRS)
        if (!pathEnv.isNullOrBlank()) {
            for (raw in pathEnv.split(':')) {
                val entry = raw.trim()
                if (entry.isEmpty() || !entry.startsWith('/')) continue
                if (entry.any { it.code < 32 || it.code == 127 }) continue
                result.add(entry.trimEnd('/').ifEmpty { "/" })
            }
        }
        return result.toList()
    }

    /** Detect legacy `systemd-resolve` by binary name rather than a hardcoded absolute path. */
    fun isLegacySystemdResolve(path: String): Boolean =
        path.substringAfterLast('/') == "systemd-resolve"

    /**
     * Match a journal-recorded helper path against the resolved canonical host tool,
     * allowing legacy journals recorded through distro symlinks (e.g. `/usr/sbin/ip` -> `/usr/bin/ip`)
     * to recover cleanly.
     */
    fun matchesCanonicalTool(
        recordedPath: String,
        recordedCanonical: String?,
        expectedCanonical: String?,
    ): Boolean {
        if (expectedCanonical == null) return false
        return recordedPath == expectedCanonical || recordedCanonical == expectedCanonical
    }
}

package com.android.xrayfa.cli

/**
 * Pure DNS resolver detection and `/etc/resolv.conf` parsing/rewriting rules.
 * Keeps distribution-agnostic resolver selection testable without live systemd daemons.
 */
internal object ResolverDetection {
    private val NAMESERVER_LINE = Regex("^nameserver\\s+(\\S+)")
    private val SEARCH_OR_DOMAIN_LINE = Regex("^(?:search|domain)\\s+\\S+")
    private val MANAGED_DIRECTIVE_LINE = Regex("^(?:nameserver|search|domain)\\s+")
    private val RESOLV_CONF_MODE_LINE = Regex("^resolv\\.conf\\s+mode\\s*:\\s*(\\S+)", RegexOption.IGNORE_CASE)
    private val RESOLVED_STUB_ADDRESSES = setOf("127.0.0.53", "127.0.0.54")

    fun parseResolvConfNameservers(text: String): List<String> =
        text
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith('#') && !it.startsWith(';') }
            .mapNotNull { NAMESERVER_LINE.find(it)?.groupValues?.get(1) }
            .toList()

    fun parseResolvConfSearch(text: String): String =
        text
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith('#') && !it.startsWith(';') }
            .firstOrNull { SEARCH_OR_DOMAIN_LINE.containsMatchIn(it) }
            .orEmpty()

    fun rewriteStaticResolvConf(before: String, dns: String): String {
        val lines =
            before
                .lineSequence()
                .filterNot { MANAGED_DIRECTIVE_LINE.containsMatchIn(it.trim()) }
                .toMutableList()
        lines.add(0, "nameserver $dns")
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    fun parseResolvedResolvConfMode(statusOutput: String): String? =
        statusOutput
            .lineSequence()
            .map { it.trim() }
            .mapNotNull { RESOLV_CONF_MODE_LINE.find(it)?.groupValues?.get(1)?.lowercase() }
            .firstOrNull()

    fun resolvConfPointsToSystemdResolved(
        linkTarget: String?,
        resolvConfText: String?,
    ): Boolean {
        if (
            linkTarget != null &&
                ("systemd/resolve/" in linkTarget || linkTarget.endsWith("systemd/resolv.conf"))
        ) {
            return true
        }
        if (resolvConfText == null) return false
        return parseResolvConfNameservers(resolvConfText).any { it in RESOLVED_STUB_ADDRESSES }
    }

    /**
     * Decide whether `systemd-resolved` is both reachable and actively handling host DNS.
     *
     * On Arch Linux and other distributions where `systemd` installs `resolvectl` and D-Bus
     * is running while `systemd-resolved` is inactive (or active only in `foreign` mode while
     * NetworkManager/dhcpcd manages `/etc/resolv.conf`), this returns `false` so XrayFA falls
     * back cleanly to `static-resolv.conf`.
     */
    fun shouldUseSystemdResolved(
        probeSucceeded: Boolean,
        probeOutput: String,
        resolvConfLinkTarget: String?,
        resolvConfText: String?,
    ): Boolean {
        if (!probeSucceeded) return false
        return when (parseResolvedResolvConfMode(probeOutput)) {
            "stub",
            "uplink",
            "static" -> true
            "foreign" -> resolvConfPointsToSystemdResolved(resolvConfLinkTarget, resolvConfText)
            "missing" -> false
            else -> resolvConfPointsToSystemdResolved(resolvConfLinkTarget, resolvConfText)
        }
    }
}

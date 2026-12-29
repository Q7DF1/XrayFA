package com.android.xrayfa.shared.vpn
import com.android.xrayfa.common.config.DnsDefaults
import com.android.xrayfa.config.JsonVpnTransport
import com.android.xrayfa.datastore.SettingsState
// The extension uses a private loopback SOCKS channel, independent of Android settings.
actual fun jsonVpnTransport(settings: SettingsState) = JsonVpnTransport(
    dnsOverHttpsEnabled = settings.dnsOverHttpsEnabled,
    dohServers = DnsDefaults.parseDohServers(settings.dnsOverHttpsServers),
    directDnsOverHttpsEnabled = settings.directDnsOverHttpsEnabled,
    directDohServers = DnsDefaults.parseDirectDohServers(settings.directDohServers),
    udpDnsServers = DnsDefaults.parseUdpDnsServers(settings.udpDnsServers),
    directUdpDnsServers = DnsDefaults.parseDirectUdpDnsServers(settings.directUdpDnsServers),
    ipV6Enabled = settings.ipV6Enable,
    appRouting = settings.toJsonAppRouting(),
)

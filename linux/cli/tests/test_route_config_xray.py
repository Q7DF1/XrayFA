"""Verify CLI-generated route/global SOCKS5 & TUN JSONs with real xray-core.

Checks:
1. `xray run -test` passes with ZERO `[Warning] infra/conf:` deprecation warnings
   across all 7 protocols, SOCKS5/TUN, route/global, and optional HTTP inbound.
2. Live loopback `xray` routing/DNS assertions in `--routing route` mode:
   - Private IP (`192.168.1.1`) -> `Bypass Private IP` (`direct`)
   - Private domain (`intranet.lan`) -> `Bypass Private Domain` (`direct`) + `localhost` DNS only
   - Ad domain (`ad.doubleclick.net`) -> `Ad Block` (`block`) BEFORE `Proxy Telegram & Google`
   - CN domain (`www.baidu.com`) -> `Bypass Mainland China` (`direct`) + `UDP//223.5.5.5:53` routed `direct`
   - Google domain (`www.google.com`) -> `Proxy Telegram & Google` (`proxy`)
   - Unmatched domain (`unmatched.invalid`) -> `TCP//1.1.1.1:53` only (never leaks to `223.5.5.5`)
   - Non-private, non-CN IP (`93.184.216.34`) with HTTP Host header -> sniffed to `direct` / `block`
"""
import argparse
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time


CLI_ROUTE_RULES = [
    {"type": "field", "ip": ["geoip:private"], "outboundTag": "direct", "ruleTag": "Bypass Private IP"},
    {"type": "field", "domain": ["geosite:private"], "outboundTag": "direct", "ruleTag": "Bypass Private Domain"},
    {"type": "field", "domain": ["geosite:category-ads-all"], "outboundTag": "block", "ruleTag": "Ad Block"},
    {"type": "field", "domain": ["geosite:telegram", "geosite:google"], "outboundTag": "proxy", "ruleTag": "Proxy Telegram & Google"},
    {"type": "field", "domain": ["geosite:cn", "geosite:geolocation-cn"], "outboundTag": "direct", "ruleTag": "Bypass Mainland China"},
    {"type": "field", "ip": ["geoip:cn"], "outboundTag": "direct", "ruleTag": "Bypass Mainland China IP"},
]

SNIFFING = {"enabled": True, "routeOnly": True, "destOverride": ["http", "tls", "quic"]}


def direct_outbound(ipv4_only=False):
    return {
        "tag": "direct",
        "protocol": "freedom",
        "settings": {},
        "streamSettings": {"sockopt": {"domainStrategy": "ForceIPv4" if ipv4_only else "ForceIP"}},
    }


def split_dns(ipv4_only=False, allow_localhost=True):
    servers = [
        "tcp://1.1.1.1",
        {
            "address": "223.5.5.5",
            "domains": ["geosite:cn", "geosite:geolocation-cn"],
            "expectedIPs": ["geoip:cn"],
            "skipFallback": True,
        },
    ]
    if allow_localhost:
        servers.append({
            "address": "localhost",
            "domains": ["geosite:private"],
            "skipFallback": True,
            "finalQuery": True,
        })
    return {"servers": servers, "queryStrategy": "UseIPv4" if ipv4_only else "UseIP"}


def socks_cfg(outbound, route=True, socks_port=10808, http_port=None):
    proxy = {**outbound, "tag": "proxy"}
    inbounds = [{
        "tag": "socks",
        "listen": "127.0.0.1",
        "port": socks_port,
        "protocol": "socks",
        "settings": {"auth": "noauth", "udp": True},
        **({"sniffing": SNIFFING} if route else {}),
    }]
    if http_port is not None:
        inbounds.append({
            "tag": "http",
            "listen": "127.0.0.1",
            "port": http_port,
            "protocol": "http",
            "settings": {},
            **({"sniffing": SNIFFING} if route else {}),
        })
    outbounds = [proxy]
    cfg = {"log": {"loglevel": "info", "access": "none"}, "inbounds": inbounds, "outbounds": outbounds}
    if route:
        outbounds.extend([direct_outbound(False), {"tag": "block", "protocol": "blackhole"}])
        cfg["dns"] = split_dns(False, allow_localhost=True)
        cfg["routing"] = {"domainStrategy": "IPIfNonMatch", "rules": list(CLI_ROUTE_RULES)}
    return cfg


def tun_cfg(outbound, route=True, socks_port=10808, http_port=None):
    proxy = json.loads(json.dumps(outbound))
    proxy["tag"] = "proxy"
    stream = proxy.get("streamSettings")
    if isinstance(stream, dict) and stream.get("security") == "tls":
        tls = dict(stream.get("tlsSettings") or {})
        if tls.get("disableSystemRoot") is not True and not tls.get("pinnedPeerCertSha256"):
            tls["useSystemCA"] = True
            stream["tlsSettings"] = tls
    udp_unsupported = proxy["protocol"] in ("http", "socks")
    dns_tags = ["tun", "socks"] + (["http"] if http_port is not None else [])
    inbounds = [
        {
            "tag": "tun",
            "protocol": "tun",
            "port": 0,
            "settings": {
                "name": "xrayfa0",
                "mtu": 1500,
                "gateway": ["198.18.0.1/30"],
                "autoSystemRoutingTable": ["0.0.0.0/1", "128.0.0.0/1"],
                "autoOutboundsInterface": "auto",
                "autoSystemDnsToGateway": False,
            },
            **({"sniffing": SNIFFING} if route else {}),
        },
        {
            "tag": "socks",
            "listen": "127.0.0.1",
            "port": socks_port,
            "protocol": "socks",
            "settings": {"auth": "noauth", "udp": True},
            **({"sniffing": SNIFFING} if route else {}),
        },
    ]
    if http_port is not None:
        inbounds.append({
            "tag": "http",
            "listen": "127.0.0.1",
            "port": http_port,
            "protocol": "http",
            "settings": {},
            **({"sniffing": SNIFFING} if route else {}),
        })
    outbounds = [proxy, {"tag": "dns-out", "protocol": "dns"}, {"tag": "block", "protocol": "blackhole"}]
    if route:
        outbounds.append(direct_outbound(True))
    rules = [
        {"type": "field", "inboundTag": dns_tags, "port": "53", "outboundTag": "dns-out"},
        {"type": "field", "ip": ["::/0"], "outboundTag": "block"},
    ]
    if route:
        for rule in CLI_ROUTE_RULES:
            if udp_unsupported and rule.get("outboundTag") == "proxy":
                rules.append({**rule, "network": "tcp"})
            else:
                rules.append(dict(rule))
        if udp_unsupported:
            rules.append({"type": "field", "network": "udp", "outboundTag": "block"})
    else:
        if udp_unsupported:
            rules.append({"type": "field", "network": "udp", "outboundTag": "block"})
        rules.append({"type": "field", "inboundTag": ["tun"], "outboundTag": "proxy"})
    return {
        "log": {"loglevel": "info", "access": "none"},
        "inbounds": inbounds,
        "outbounds": outbounds,
        "dns": split_dns(True, allow_localhost=False) if route else {"servers": ["tcp://1.1.1.1"], "queryStrategy": "UseIPv4"},
        "routing": {"domainStrategy": "IPIfNonMatch" if route else "AsIs", "rules": rules},
    }


def free_port():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


def socks5_connect(proxy_port, atyp, addr_bytes, dst_port, payload=b""):
    s = socket.create_connection(("127.0.0.1", proxy_port), timeout=3)
    s.settimeout(1.5)
    try:
        s.sendall(b"\x05\x01\x00")
        assert s.recv(2) == b"\x05\x00", "SOCKS5 handshake failed"
        s.sendall(b"\x05\x01\x00" + bytes([atyp]) + addr_bytes + dst_port.to_bytes(2, "big"))
        try:
            s.recv(64)
        except socket.timeout:
            pass
        if payload:
            try:
                s.sendall(payload)
                time.sleep(0.15)
            except OSError:
                pass
    finally:
        s.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--core", type=Path, required=True)
    parser.add_argument("--assets", type=Path, required=True)
    args = parser.parse_args()

    token = "synthetic-test-credential"
    outbounds = {
        "vless": {"protocol": "vless", "settings": {"vnext": [{"address": "203.0.113.10", "port": 443, "users": [{"id": "00000000-0000-4000-8000-000000000001", "encryption": "none"}]}]}},
        "vmess": {"protocol": "vmess", "settings": {"vnext": [{"address": "203.0.113.10", "port": 443, "users": [{"id": "00000000-0000-4000-8000-000000000001", "security": "auto"}]}]}},
        "trojan": {"protocol": "trojan", "settings": {"servers": [{"address": "203.0.113.10", "port": 443, "password": token}]}},
        "shadowsocks": {"protocol": "shadowsocks", "settings": {"servers": [{"address": "203.0.113.10", "port": 8388, "method": "aes-256-gcm", "password": token}]}},
        "hysteria2": {"protocol": "hysteria", "settings": {"version": 2, "address": "203.0.113.10", "port": 443}, "streamSettings": {"network": "hysteria", "security": "tls", "tlsSettings": {"serverName": "example.com"}, "hysteriaSettings": {"version": 2, "auth": token}}},
        "http": {"protocol": "http", "settings": {"servers": [{"address": "203.0.113.10", "port": 8080}]}},
        "socks": {"protocol": "socks", "settings": {"servers": [{"address": "203.0.113.10", "port": 1080}]}},
    }
    env = {**os.environ, "XRAY_LOCATION_ASSET": str(args.assets.resolve())}

    with tempfile.TemporaryDirectory(prefix="xrayfa-route-verify-") as raw:
        root = Path(raw)
        # 1. Validate all 7 protocols x (SOCKS5 route/global, TUN route/global) + HTTP inbound
        for name, ob in outbounds.items():
            for mode_name, cfg in [
                (f"{name}_socks_route", socks_cfg(ob, route=True, http_port=10809)),
                (f"{name}_socks_global", socks_cfg(ob, route=False)),
                (f"{name}_tun_route", tun_cfg(ob, route=True, http_port=10809)),
                (f"{name}_tun_global", tun_cfg(ob, route=False)),
            ]:
                p = root / f"{mode_name}.json"
                p.write_text(json.dumps(cfg, indent=2) + "\n")
                r = subprocess.run([str(args.core), "run", "-test", "-c", str(p)], env=env, capture_output=True, text=True, timeout=20)
                combined = r.stdout + r.stderr
                assert r.returncode == 0, f"{mode_name} failed:\n{combined}"
                assert "[Warning] infra/conf:" not in combined, f"{mode_name} emitted deprecation warning:\n{combined}"
        print("All 28 protocol/mode configs passed xray -test with zero infra/conf warnings.")

        # 2. Live loopback routing & split-DNS behavior verification
        socks_port = free_port()
        dummy_proxy_port = free_port()
        live = socks_cfg(
            {"protocol": "vless", "settings": {"vnext": [{"address": "127.0.0.1", "port": dummy_proxy_port, "users": [{"id": "00000000-0000-4000-8000-000000000001", "encryption": "none"}]}]}},
            route=True,
            socks_port=socks_port,
        )
        live["log"]["loglevel"] = "debug"
        live_path = root / "live_route.json"
        live_path.write_text(json.dumps(live, indent=2) + "\n")
        proc = subprocess.Popen([str(args.core), "run", "-c", str(live_path)], env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        time.sleep(0.7)
        try:
            # Private IP -> Bypass Private IP (direct)
            socks5_connect(socks_port, 1, socket.inet_aton("192.168.1.1"), 80)
            # Private domain -> Bypass Private Domain (direct) + localhost DNS only
            lan = b"intranet.lan"
            socks5_connect(socks_port, 3, bytes([len(lan)]) + lan, 80)
            # Google ad -> Ad Block (block) before Proxy Telegram & Google
            ad = b"ad.doubleclick.net"
            socks5_connect(socks_port, 3, bytes([len(ad)]) + ad, 443)
            # CN domain -> Bypass Mainland China (direct) + 223.5.5.5 DNS routed direct
            cn = b"www.baidu.com"
            socks5_connect(socks_port, 3, bytes([len(cn)]) + cn, 80)
            # Google -> Proxy Telegram & Google (proxy)
            gg = b"www.google.com"
            socks5_connect(socks_port, 3, bytes([len(gg)]) + gg, 443)
            # Unmatched non-CN domain -> default proxy + TCP 1.1.1.1 ONLY (never 223.5.5.5)
            unmatched = b"unmatched-probe.example.org"
            socks5_connect(socks_port, 3, bytes([len(unmatched)]) + unmatched, 80)
            # Sniffing on non-private, non-CN public IP (93.184.216.34): HTTP Host -> direct / block
            socks5_connect(socks_port, 1, socket.inet_aton("93.184.216.34"), 80, b"GET / HTTP/1.1\r\nHost: www.qq.com\r\n\r\n")
            socks5_connect(socks_port, 1, socket.inet_aton("93.184.216.34"), 80, b"GET / HTTP/1.1\r\nHost: ad.doubleclick.net\r\n\r\n")
            time.sleep(0.6)
        finally:
            proc.terminate()
            logs, _ = proc.communicate(timeout=5)

        assert "[Warning] infra/conf:" not in logs, f"Deprecation warning in live run:\n{logs}"
        assert "Hit route rule: [Bypass Private IP] so taking detour [direct] for [tcp:192.168.1.1:80]" in logs, logs
        assert "Hit route rule: [Bypass Private Domain] so taking detour [direct] for [tcp:intranet.lan:80]" in logs, logs
        assert "domain intranet.lan will use DNS in order: [localhost]" in logs, logs
        assert "Hit route rule: [Ad Block] so taking detour [block] for [tcp:ad.doubleclick.net:443]" in logs, logs
        assert "Hit route rule: [Bypass Mainland China] so taking detour [direct] for [tcp:www.baidu.com:80]" in logs, logs
        assert "domain www.baidu.com will use DNS in order: [UDP:223.5.5.5:53 TCP//1.1.1.1:53]" in logs, logs
        assert "Hit route rule: [Bypass Mainland China IP] so taking detour [direct] for [udp:223.5.5.5:53]" in logs, logs
        assert "Hit route rule: [Proxy Telegram & Google] so taking detour [proxy] for [tcp:www.google.com:443]" in logs, logs
        assert "domain unmatched-probe.example.org will use DNS in order: [TCP//1.1.1.1:53]" in logs, logs
        assert "sniffed domain: www.qq.com" in logs, logs
        assert "Hit route rule: [Bypass Mainland China] so taking detour [direct] for [tcp:www.qq.com:80]" in logs, logs
        assert "sniffed domain: ad.doubleclick.net" in logs, logs
        assert "Hit route rule: [Ad Block] so taking detour [block] for [tcp:ad.doubleclick.net:80]" in logs, logs
        print("All live loopback routing, sniffing, and split-DNS assertions passed.")


if __name__ == "__main__":
    main()

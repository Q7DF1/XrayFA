import json
import os
import subprocess
import tempfile
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
CLI = ROOT / "build" / "bin" / "linuxX64" / "releaseExecutable" / "xrayfa.kexe"


def main() -> None:
    if not CLI.is_file():
        raise SystemExit(f"build the CLI first: {CLI}")
    with tempfile.TemporaryDirectory(prefix="xrayfa-doctor-") as raw:
        root = Path(raw)
        core = root / "core"
        core.write_text("#!/bin/sh\n[ \"$1\" = version ] || exit 2\necho 'Xray fixture doctor'\n")
        core.chmod(0o700)
        env = dict(os.environ, XRAYFA_HOME=str(root / "profile"))
        result = subprocess.run(
            [str(CLI), "doctor", "--json", "--core", str(core)],
            env=env, text=True, capture_output=True, check=False,
        )
        report = json.loads(result.stdout)
        assert report["operation"] == "doctor"
        assert report["readOnly"] is True
        assert report["mode"] == "socks5"
        assert report["listen"] == "127.0.0.1"
        assert report["port"] == 10808
        assert report["readyForRun"] is True
        assert report["routingAssetsReady"] is False
        assert report["runtimeCertified"] is False
        assert len(report["coreSha256"]) == 64
        assert report["corePath"] == str(core)
        assert result.returncode == 0
        for asset in ("geoip.dat", "geosite.dat"):
            (root / asset).write_text(f"{asset} fixture")
        with_assets = subprocess.run(
            [str(CLI), "doctor", "--json", "--core", str(core)],
            env=env, text=True, capture_output=True, check=False,
        )
        assert with_assets.returncode == 0
        assert json.loads(with_assets.stdout)["routingAssetsReady"] is True

        # Group/other-writable cores must be refused before executing version probes.
        core.chmod(0o777)
        writable = subprocess.run(
            [str(CLI), "doctor", "--json", "--core", str(core)],
            env=env, text=True, capture_output=True, check=False,
        )
        assert writable.returncode == 4, (writable.returncode, writable.stdout, writable.stderr)
        writable_tun = subprocess.run(
            [str(CLI), "doctor", "--tun", "--json", "--core", str(core)],
            env=env, text=True, capture_output=True, check=False,
        )
        assert writable_tun.returncode == 4, (writable_tun.returncode, writable_tun.stdout, writable_tun.stderr)
        tun_report = json.loads(writable_tun.stdout)
        core_check = next(c for c in tun_report["checks"] if c["name"] == "core")
        assert core_check["status"] == "permission-denied", core_check
    print("doctor schema test passed")


if __name__ == "__main__":
    main()

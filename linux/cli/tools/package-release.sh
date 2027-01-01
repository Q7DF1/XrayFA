#!/usr/bin/env bash
set -euo pipefail

usage() {
    cat <<'EOF'
Usage: package-release.sh [--version VER] [--cli PATH] [--core PATH] [--assets DIR] [--out DIR]

Packages a self-contained portable Linux x86-64 release bundle containing:
  xrayfa, xray, geoip.dat, geosite.dat, install.sh, README.md,
  LICENSE, NOTICE, THIRD_PARTY_LICENSES.md, LICENSES/MPL-2.0.txt, SHA256SUMS

Outputs:
  xrayfa-<version>-linux-x86_64.tar.gz (+ .sha256)
  xrayfa-<version>-linux-x86_64.zip    (+ .sha256)
EOF
}

die() {
    echo "package-release: $*" >&2
    exit 1
}

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/../../.." && pwd)"

VERSION=""
CLI_PATH="$REPO_ROOT/linux/cli/build/bin/linuxX64/releaseExecutable/xrayfa.kexe"
CORE_PATH="$REPO_ROOT/xray"
ASSETS_DIR="$REPO_ROOT/AndroidLibXrayLite/assets"
OUT_DIR="$REPO_ROOT/linux/cli/build/release"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --version) [[ $# -ge 2 ]] || die "--version requires a value"; VERSION="$2"; shift 2 ;;
        --cli) [[ $# -ge 2 ]] || die "--cli requires a value"; CLI_PATH="$2"; shift 2 ;;
        --core) [[ $# -ge 2 ]] || die "--core requires a value"; CORE_PATH="$2"; shift 2 ;;
        --assets) [[ $# -ge 2 ]] || die "--assets requires a value"; ASSETS_DIR="$2"; shift 2 ;;
        --out) [[ $# -ge 2 ]] || die "--out requires a value"; OUT_DIR="$2"; shift 2 ;;
        -h|--help) usage; exit 0 ;;
        *) usage >&2; exit 2 ;;
    esac
done

if [[ -z "$VERSION" ]]; then
    ver_prop="$(awk -F= '$1 == "VERSION_NAME" { print $2; exit }' "$REPO_ROOT/gradle.properties" | tr -d '\r')"
    [[ -n "$ver_prop" ]] || die "cannot determine VERSION_NAME from gradle.properties; pass --version"
    VERSION="v${ver_prop#v}"
fi

[[ -f "$CLI_PATH" && ! -L "$CLI_PATH" ]] || die "CLI binary not found or is a symlink: $CLI_PATH"
[[ -x "$CLI_PATH" ]] || die "CLI binary is not executable: $CLI_PATH"
[[ -f "$CORE_PATH" && ! -L "$CORE_PATH" ]] || die "Xray-core binary not found or is a symlink: $CORE_PATH"
[[ -x "$CORE_PATH" ]] || die "Xray-core binary is not executable: $CORE_PATH"
[[ -s "$ASSETS_DIR/geoip.dat" ]] || die "missing or empty geoip.dat in $ASSETS_DIR"
[[ -s "$ASSETS_DIR/geosite.dat" ]] || die "missing or empty geosite.dat in $ASSETS_DIR"

command -v sha256sum >/dev/null 2>&1 || die "sha256sum is required"
command -v tar >/dev/null 2>&1 || die "tar is required"

BUNDLE_NAME="xrayfa-${VERSION}-linux-x86_64"
mkdir -p "$OUT_DIR"
OUT_DIR="$(cd "$OUT_DIR" && pwd)"

STAGE_ROOT="$(mktemp -d "${TMPDIR:-/tmp}/xrayfa-release-stage.XXXXXX")"
trap 'rm -rf "$STAGE_ROOT"' EXIT
STAGE_DIR="$STAGE_ROOT/$BUNDLE_NAME"
mkdir -p "$STAGE_DIR/LICENSES"

install -m 0755 "$CLI_PATH" "$STAGE_DIR/xrayfa"
install -m 0755 "$CORE_PATH" "$STAGE_DIR/xray"
install -m 0644 "$ASSETS_DIR/geoip.dat" "$STAGE_DIR/geoip.dat"
install -m 0644 "$ASSETS_DIR/geosite.dat" "$STAGE_DIR/geosite.dat"
install -m 0755 "$REPO_ROOT/linux/cli/tools/install.sh" "$STAGE_DIR/install.sh"
install -m 0644 "$REPO_ROOT/linux/cli/README.md" "$STAGE_DIR/README.md"
install -m 0644 "$REPO_ROOT/LICENSE" "$STAGE_DIR/LICENSE"
install -m 0644 "$REPO_ROOT/NOTICE" "$STAGE_DIR/NOTICE"
install -m 0644 "$REPO_ROOT/THIRD_PARTY_LICENSES.md" "$STAGE_DIR/THIRD_PARTY_LICENSES.md"
install -m 0644 "$REPO_ROOT/LICENSES/MPL-2.0.txt" "$STAGE_DIR/LICENSES/MPL-2.0.txt"

(
    cd "$STAGE_DIR"
    find . -type f ! -name 'SHA256SUMS' -printf '%P\n' | LC_ALL=C sort | xargs sha256sum > SHA256SUMS
    chmod 0644 SHA256SUMS
)

TAR_PATH="$OUT_DIR/${BUNDLE_NAME}.tar.gz"
ZIP_PATH="$OUT_DIR/${BUNDLE_NAME}.zip"
rm -f "$TAR_PATH" "${TAR_PATH}.sha256" "$ZIP_PATH" "${ZIP_PATH}.sha256"

tar -C "$STAGE_ROOT" -czf "$TAR_PATH" "$BUNDLE_NAME"

if command -v zip >/dev/null 2>&1; then
    (cd "$STAGE_ROOT" && zip -q -r "$ZIP_PATH" "$BUNDLE_NAME")
elif command -v python3 >/dev/null 2>&1; then
    python3 - "$STAGE_ROOT" "$BUNDLE_NAME" "$ZIP_PATH" <<'PY'
import os
import stat
import sys
import zipfile
from pathlib import Path

stage_root = Path(sys.argv[1])
bundle_name = sys.argv[2]
zip_path = Path(sys.argv[3])
base_dir = stage_root / bundle_name

with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
    for path in sorted(base_dir.rglob("*")):
        if not path.is_file():
            continue
        rel = path.relative_to(stage_root).as_posix()
        st = path.stat()
        info = zipfile.ZipInfo(rel)
        info.create_system = 3  # Unix permissions
        info.external_attr = (stat.S_IMODE(st.st_mode) | stat.S_IFREG) << 16
        zf.writestr(info, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
PY
else
    die "either zip or python3 is required to create .zip archives"
fi

(
    cd "$OUT_DIR"
    sha256sum "$(basename "$TAR_PATH")" > "$(basename "$TAR_PATH").sha256"
    sha256sum "$(basename "$ZIP_PATH")" > "$(basename "$ZIP_PATH").sha256"
)

echo "Created release archives in $OUT_DIR:"
ls -lh "$TAR_PATH" "${TAR_PATH}.sha256" "$ZIP_PATH" "${ZIP_PATH}.sha256"

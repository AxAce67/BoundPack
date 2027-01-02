#!/usr/bin/env bash
# Runs the bot test (scripts/e2e/e2e.js) against real Paper servers.
#
#   ./gradlew build && scripts/e2e-test.sh 1.20.6 1.21.11 26.1.2
#
# Server jars are downloaded from PaperMC or Purpur ("purpur-1.21.11"; checksums verified) into
# run/e2e/<version>/. Requires java, curl, python3 and Node.js. Set JAVA=/path/to/java to pick a JDK
# and E2E_PORT to run several at once.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PLUGIN_JAR="$(ls -t "$ROOT"/build/libs/BoundPack-*.jar 2>/dev/null | head -1)"
UA="BoundPack-e2e-test"
JAVA="${JAVA:-java}"

sha256() {
  if command -v sha256sum >/dev/null; then sha256sum "$1" | cut -d' ' -f1; else shasum -a 256 "$1" | cut -d' ' -f1; fi
}
md5() {
  if command -v md5sum >/dev/null; then md5sum "$1" | cut -d' ' -f1; else md5 -q "$1"; fi
}

# download <version> <target>: "1.21.4" is Paper, "purpur-1.21.4" is Purpur. Checksums are verified.
download() {
  local v="$1" target="$2" meta url sum actual
  echo "[$v] downloading..."
  if [[ "$v" == purpur-* ]]; then
    v="${v#purpur-}"
    meta="$(curl -fsSL --retry 4 --retry-all-errors -A "$UA" "https://api.purpurmc.org/v2/purpur/$v/latest")" || { echo "[$1] FAIL: unknown version"; return 1; }
    url="https://api.purpurmc.org/v2/purpur/$v/$(python3 -c 'import json,sys;print(json.load(sys.stdin)["build"])' <<<"$meta")/download"
    sum="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["md5"])' <<<"$meta")"
    curl -fsSL --retry 4 --retry-all-errors -A "$UA" -o "$target.part" "$url" || { echo "[$1] FAIL: download"; return 1; }
    actual="$(md5 "$target.part")"
  else
    meta="$(curl -fsSL --retry 4 --retry-all-errors -A "$UA" "https://fill.papermc.io/v3/projects/paper/versions/$v/builds/latest")" || {
      echo "[$1] FAIL: unknown version"; return 1; }
    url="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["downloads"]["server:default"]["url"])' <<<"$meta")"
    sum="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["downloads"]["server:default"]["checksums"]["sha256"])' <<<"$meta")"
    curl -fsSL --retry 4 --retry-all-errors -A "$UA" -o "$target.part" "$url" || { echo "[$1] FAIL: download"; return 1; }
    actual="$(sha256 "$target.part")"
  fi
  [ "$actual" = "$sum" ] || { echo "[$1] FAIL: checksum mismatch"; rm -f "$target.part"; return 1; }
  mv "$target.part" "$target"
}
[ -n "$PLUGIN_JAR" ] || { echo "Build first: ./gradlew build"; exit 2; }
[ $# -gt 0 ] || { echo "usage: $0 <paper-version>..."; exit 2; }
(cd "$ROOT/scripts/e2e" && [ -d node_modules ] || npm ci --ignore-scripts --no-audit --no-fund >/dev/null) || exit 2

# The bot library names some versions differently from Paper.
bot_version() {
  case "${1#purpur-}" in
    26.1.*) echo 26.1 ;;
    *) echo "${1#purpur-}" ;;
  esac
}

overall=0
for V in "$@"; do
  DIR="$ROOT/run/e2e/$V"
  rm -rf "$DIR/world" "$DIR/world_nether" "$DIR/world_the_end" "$DIR/plugins" "$DIR/ops.json"
  mkdir -p "$DIR/plugins"
  if [ ! -f "$DIR/paper.jar" ]; then
    download "$V" "$DIR/paper.jar" || { overall=1; continue; }
  fi
  cp "$PLUGIN_JAR" "$DIR/plugins/"
  echo "eula=true" >"$DIR/eula.txt"
  # Flat and without mobs: on natural land, hills, water and animals moved the bots and hid drops.
  printf 'server-ip=127.0.0.1\ndifficulty=peaceful\nonline-mode=false\nserver-port=%s\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nallow-flight=true\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nspawn-monsters=false\n' "${E2E_PORT:-25620}" \
    >"$DIR/server.properties"
  echo "[$V]"
  if node "$ROOT/scripts/e2e/e2e.js" "$DIR" "$JAVA" "$(bot_version "$V")" 2>/dev/null | grep -E '^(PASS|FAIL|ALL PASSED|[0-9]+ FAILED)' \
      | tee "$DIR/result.txt" | sed 's/^/  /' && grep -q 'ALL PASSED' "$DIR/result.txt"; then
    echo "[$V] PASS"
  else
    echo "[$V] FAIL"
    overall=1
  fi
done
exit $overall

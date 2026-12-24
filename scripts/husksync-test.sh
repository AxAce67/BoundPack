#!/usr/bin/env bash
# Cross-server test with HuskSync: starts MySQL and Redis in Docker, two Paper servers with HuskSync
# and BoundPack, and lets a bot move its backpack between them (scripts/e2e/husksync.js).
#
#   ./gradlew build && HUSKSYNC_JAR=/path/to/HuskSync-Bukkit-4.1.0+mc.1.21.11.jar scripts/husksync-test.sh 1.21.11
#
# HuskSync is not downloaded: pass the jar you use. The Paper version must match it and be one the
# bot library supports. Requires Docker, java, curl, python3 and Node.js. The containers are removed
# afterwards. bStats and update checks of HuskSync are turned off for the test servers.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PLUGIN_JAR="$(ls -t "$ROOT"/build/libs/BoundPack-*.jar 2>/dev/null | head -1)"
UA="BoundPack-e2e-test"
JAVA="${JAVA:-java}"
V="${1:-1.21.11}"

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
    meta="$(curl -fsSL -A "$UA" "https://api.purpurmc.org/v2/purpur/$v/latest")" || { echo "[$1] FAIL: unknown version"; return 1; }
    url="https://api.purpurmc.org/v2/purpur/$v/$(python3 -c 'import json,sys;print(json.load(sys.stdin)["build"])' <<<"$meta")/download"
    sum="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["md5"])' <<<"$meta")"
    curl -fsSL -A "$UA" -o "$target.part" "$url" || { echo "[$1] FAIL: download"; return 1; }
    actual="$(md5 "$target.part")"
  else
    meta="$(curl -fsSL -A "$UA" "https://fill.papermc.io/v3/projects/paper/versions/$v/builds/latest")" || {
      echo "[$1] FAIL: unknown version"; return 1; }
    url="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["downloads"]["server:default"]["url"])' <<<"$meta")"
    sum="$(python3 -c 'import json,sys;print(json.load(sys.stdin)["downloads"]["server:default"]["checksums"]["sha256"])' <<<"$meta")"
    curl -fsSL -A "$UA" -o "$target.part" "$url" || { echo "[$1] FAIL: download"; return 1; }
    actual="$(sha256 "$target.part")"
  fi
  [ "$actual" = "$sum" ] || { echo "[$1] FAIL: checksum mismatch"; rm -f "$target.part"; return 1; }
  mv "$target.part" "$target"
}
[ -n "$PLUGIN_JAR" ] || { echo "Build first: ./gradlew build"; exit 2; }
[ -f "${HUSKSYNC_JAR:-}" ] || { echo "Set HUSKSYNC_JAR to the HuskSync jar for Paper $V"; exit 2; }
(cd "$ROOT/scripts/e2e" && [ -d node_modules ] || npm ci --ignore-scripts --no-audit --no-fund >/dev/null) || exit 2

cleanup() { docker rm -f bp-test-mysql bp-test-redis >/dev/null 2>&1; }
trap cleanup EXIT
cleanup
docker run -d --name bp-test-mysql -p 127.0.0.1:33306:3306 -e MYSQL_ROOT_PASSWORD=root \
  -e MYSQL_DATABASE=husksync -e MYSQL_USER=husksync -e MYSQL_PASSWORD=husksync mysql:8.4 >/dev/null || exit 2
docker run -d --name bp-test-redis -p 127.0.0.1:36379:6379 redis:7 >/dev/null || exit 2
for _ in $(seq 1 90); do docker exec bp-test-mysql mysqladmin ping -uroot -proot --silent >/dev/null 2>&1 && break; sleep 2; done

BASE="$ROOT/run/husksync/$V"
mkdir -p "$BASE"
[ -f "$BASE/paper.jar" ] || download "$V" "$BASE/paper.jar" || exit 2
port=25631
for name in a b; do
  DIR="$BASE/$name"
  rm -rf "$DIR"
  mkdir -p "$DIR/plugins/HuskSync" "$DIR/plugins/bStats"
  cp "$BASE/paper.jar" "$DIR/"
  cp "$PLUGIN_JAR" "$HUSKSYNC_JAR" "$DIR/plugins/"
  echo "eula=true" >"$DIR/eula.txt"
  printf 'online-mode=false\nserver-port=%s\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nallow-flight=true\n' "$port" \
    >"$DIR/server.properties"
  printf 'enabled: false\n' >"$DIR/plugins/bStats/config.yml"
  printf 'name: %s\n' "$name" >"$DIR/plugins/HuskSync/server.yml"
  cat >"$DIR/plugins/HuskSync/config.yml" <<YAML
check_for_updates: false
enable_plan_hook: false
database:
  type: MYSQL
  credentials:
    host: 127.0.0.1
    port: 33306
    database: husksync
    username: husksync
    password: husksync
    parameters: ?autoReconnect=true&useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8
redis:
  credentials:
    host: 127.0.0.1
    port: 36379
YAML
  port=$((port + 1))
done

node "$ROOT/scripts/e2e/husksync.js" "$BASE/a" "$BASE/b" "$JAVA" "$V" 2>/dev/null | grep -E '^(PASS|FAIL|ALL PASSED|[0-9]+ FAILED)' \
  | tee "$BASE/result.txt"
grep -q 'ALL PASSED' "$BASE/result.txt"

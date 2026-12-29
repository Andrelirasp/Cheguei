#!/usr/bin/env bash
set -euo pipefail

# PreToolUse guardrail for Cheguei: blocks forbidden Android APIs/permissions in app source/Gradle files.
INPUT=$(cat)

FILE_PATH=$(printf '%s' "$INPUT" | node -e '
const fs = require("fs");
try {
  const d = JSON.parse(fs.readFileSync(0, "utf8"));
  const p = d.tool_input?.file_path || d.tool_input?.path || "";
  console.log(p);
} catch { console.log(""); }
')

# Only check app source, manifest, and gradle files (skip .planning/ and docs)
case "$FILE_PATH" in
  *.kt|*.kts|*AndroidManifest.xml) ;;
  *) exit 0 ;;
esac

CONTENT=$(printf '%s' "$INPUT" | node -e '
const fs = require("fs");
try {
  const d = JSON.parse(fs.readFileSync(0, "utf8"));
  const ti = d.tool_input || {};
  console.log([ti.content, ti.new_string, ti.Replacement].filter(Boolean).join("\n"));
} catch { console.log(""); }
')

check_forbidden() {
  local pattern="$1"
  local msg="$2"
  if printf '%s' "$CONTENT" | grep -qE "$pattern"; then
    echo "BLOCKED by Cheguei guardrail: $msg (in $FILE_PATH)" >&2
    exit 2
  fi
}

check_forbidden "ACCESS_BACKGROUND_LOCATION" "ACCESS_BACKGROUND_LOCATION is forbidden in MVP; use ForegroundService (foregroundServiceType=\"location\")."
check_forbidden "GeofencingClient" "GeofencingClient is forbidden due to 2-5 min Doze delays; use FusedLocationProviderClient in LocationMonitorService."
check_forbidden "LocalBroadcastManager" "LocalBroadcastManager is deprecated and forbidden; use MonitorStateHolder (StateFlow)."
check_forbidden "\bCircleLayer\b" "MapLibre CircleLayer renders in screen pixels, not meters; use GeoJsonSource + 64-vertex Polygon + FillLayer/LineLayer."
check_forbidden "org\.jetbrains\.kotlin\.android|\bkapt\b" "AGP 9.1.1 uses built-in Kotlin and KSP; do not apply kotlin-android or kapt."

exit 0

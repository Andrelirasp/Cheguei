#!/usr/bin/env bash
set -euo pipefail

# PostToolUse compile check: runs ./gradlew compileDebugKotlin when Kotlin/Gradle files change
# (skips gracefully before Phase 1 scaffolds settings.gradle.kts).
INPUT=$(cat)

FILE_PATH=$(printf '%s' "$INPUT" | node -e '
const fs = require("fs");
try {
  const d = JSON.parse(fs.readFileSync(0, "utf8"));
  const p = d.tool_input?.file_path || d.tool_input?.path || "";
  console.log(p);
} catch { console.log(""); }
')

case "$FILE_PATH" in
  *.kt) ;;
  *) exit 0 ;;
esac

if [ ! -f "settings.gradle.kts" ] || [ ! -x "./gradlew" ]; then
  exit 0
fi

./gradlew compileDebugKotlin --quiet

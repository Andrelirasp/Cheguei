#!/usr/bin/env bash
set -euo pipefail

# PreToolUse hook for Cheguei: protects signing keystores, keystore.properties, and tokens from accidental edits or hardcoded secrets.
INPUT=$(cat)

FILE_PATH=$(printf '%s' "$INPUT" | node -e '
const fs = require("fs");
try {
  const d = JSON.parse(fs.readFileSync(0, "utf8"));
  const p = d.tool_input?.file_path || d.tool_input?.path || "";
  console.log(p);
} catch { console.log(""); }
')

BASENAME=$(basename "$FILE_PATH")

# Block direct edits/writes to local signing secrets or keystore binaries
case "$BASENAME" in
  keystore.properties|*.jks|*.keystore)
    echo "BLOCKED by protect-signing-secrets: Never edit or overwrite $BASENAME via agent tools; manage signing credentials manually outside Git." >&2
    exit 2
    ;;
esac

# Skip secret-pattern scan on .planning/ docs or example templates
case "$FILE_PATH" in
  *.planning/*|*keystore.properties.example) exit 0 ;;
esac

CONTENT=$(printf '%s' "$INPUT" | node -e '
const fs = require("fs");
try {
  const d = JSON.parse(fs.readFileSync(0, "utf8"));
  const ti = d.tool_input || {};
  console.log([ti.content, ti.new_string, ti.Replacement].filter(Boolean).join("\n"));
} catch { console.log(""); }
')

if printf '%s' "$CONTENT" | grep -qE '(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|(storePassword|keyPassword)\s*=\s*"[^"$][^"]+")'; then
  echo "BLOCKED by protect-signing-secrets: Hardcoded GitHub token or keystore password detected in $FILE_PATH." >&2
  exit 2
fi

exit 0

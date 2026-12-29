#!/usr/bin/env bash
set -euo pipefail

REPO="Andrelirasp/Cheguei"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "$ROOT_DIR"

DRY_RUN=false
EXPLICIT_TAG=""

usage() {
  cat <<EOF
Usage: $(basename "$0") [--dry-run] [vX.Y.Z]

Options:
  --dry-run    Run tests, build signed release APK, generate checksum, verify signature,
               and print the gh release create command without publishing.
  vX.Y.Z       Optional release tag (must match versionName in app/build.gradle.kts).
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run)
      DRY_RUN=true
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    -*)
      echo "ERROR: Unknown option '$1'" >&2
      usage >&2
      exit 1
      ;;
    *)
      if [[ -n "$EXPLICIT_TAG" ]]; then
        echo "ERROR: Unexpected extra argument '$1'" >&2
        usage >&2
        exit 1
      fi
      EXPLICIT_TAG="$1"
      shift
      ;;
  esac
done

VERSION_NAME="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' app/build.gradle.kts | head -n 1)"
if [[ -z "$VERSION_NAME" ]]; then
  echo "ERROR: Could not parse versionName from app/build.gradle.kts" >&2
  exit 1
fi

EXPECTED_TAG="v${VERSION_NAME}"
if [[ -n "$EXPLICIT_TAG" ]]; then
  if [[ ! "$EXPLICIT_TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
    echo "ERROR: Tag '$EXPLICIT_TAG' must match semver format vX.Y.Z (e.g. v1.0.0)." >&2
    exit 1
  fi
  if [[ "$EXPLICIT_TAG" != "$EXPECTED_TAG" ]]; then
    echo "ERROR: Provided tag '$EXPLICIT_TAG' does not match app/build.gradle.kts versionName '$VERSION_NAME' (expected '$EXPECTED_TAG')." >&2
    exit 1
  fi
  TAG="$EXPLICIT_TAG"
else
  TAG="$EXPECTED_TAG"
fi

echo "==> Preparing Cheguei release $TAG (dry_run=$DRY_RUN)"

# Pre-flight 1: keystore.properties & storeFile
if [[ ! -f "keystore.properties" ]]; then
  cat >&2 <<EOF
ERROR: keystore.properties not found in $ROOT_DIR.
Setup instructions:
  1. cp keystore.properties.example keystore.properties
  2. mkdir -p ~/.android
  3. keytool -genkeypair -v -keystore ~/.android/cheguei-release.jks -alias cheguei -keyalg RSA -keysize 2048 -validity 10000
  4. Update keystore.properties with your real storeFile, storePassword, keyAlias, and keyPassword.
EOF
  exit 1
fi

STORE_FILE_PATH="$(sed -nE 's/^[[:space:]]*storeFile[[:space:]]*=[[:space:]]*(.*)[[:space:]]*$/\1/p' keystore.properties | head -n 1)"
if [[ -z "$STORE_FILE_PATH" ]]; then
  echo "ERROR: storeFile is missing or empty in keystore.properties." >&2
  exit 1
fi
if [[ ! -f "$STORE_FILE_PATH" ]]; then
  echo "ERROR: Keystore storeFile not found at '$STORE_FILE_PATH'." >&2
  echo "Generate it with: keytool -genkeypair -v -keystore \"$STORE_FILE_PATH\" -alias cheguei -keyalg RSA -keysize 2048 -validity 10000" >&2
  exit 1
fi

# Pre-flight 2: gh CLI installed & authenticated
if ! command -v gh >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI (gh) is not installed. Install it from https://cli.github.com/ and run 'gh auth login'." >&2
  exit 1
fi
if ! gh auth status >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI is not authenticated. Run 'gh auth login' first." >&2
  exit 1
fi

# Pre-flight 3: git remote origin & GitHub repository
REMOTE_OK=true
if ! git remote get-url origin >/dev/null 2>&1; then
  REMOTE_OK=false
fi
REPO_OK=true
if ! gh repo view "$REPO" >/dev/null 2>&1; then
  REPO_OK=false
fi

if [[ "$REMOTE_OK" != "true" || "$REPO_OK" != "true" ]]; then
  SETUP_MSG=$(cat <<EOF
GitHub remote/repository is not fully configured for $REPO:
  - git remote add origin https://github.com/${REPO}.git
  - gh repo create ${REPO} --public --source=. --remote=origin --push
EOF
)
  if [[ "$DRY_RUN" == "true" ]]; then
    echo "WARNING: $SETUP_MSG"
    echo "==> Continuing local --dry-run verification without publishing."
  else
    echo "ERROR: $SETUP_MSG" >&2
    exit 1
  fi
fi

# Build & test
echo "==> Running unit tests and signed release build..."
./gradlew testDebugUnitTest assembleRelease

APK_SOURCE="app/build/outputs/apk/release/app-release.apk"
if [[ ! -f "$APK_SOURCE" ]]; then
  echo "ERROR: Expected signed APK not found at $APK_SOURCE" >&2
  exit 1
fi

# Package artifacts in gitignored dist/
DIST_DIR="$ROOT_DIR/dist"
APK_NAME="cheguei-${TAG}.apk"
APK_DEST="$DIST_DIR/$APK_NAME"
CHECKSUM_FILE="$DIST_DIR/checksum.txt"

mkdir -p "$DIST_DIR"
cp "$APK_SOURCE" "$APK_DEST"
(cd "$DIST_DIR" && sha256sum "$APK_NAME" > checksum.txt)

# Verify APK signature
find_apksigner() {
  if command -v apksigner >/dev/null 2>&1; then
    command -v apksigner
    return 0
  fi
  local sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
  if [[ -d "$sdk_dir/build-tools" ]]; then
    local candidate
    candidate="$(find "$sdk_dir/build-tools" -maxdepth 2 -type f -name apksigner 2>/dev/null | sort -V | tail -n 1 || true)"
    if [[ -n "$candidate" ]]; then
      echo "$candidate"
      return 0
    fi
  fi
  return 1
}

APKSIGNER_BIN="$(find_apksigner || true)"
if [[ -n "$APKSIGNER_BIN" ]]; then
  echo "==> Verifying APK signature with $APKSIGNER_BIN..."
  "$APKSIGNER_BIN" verify --verbose "$APK_DEST"
elif command -v jarsigner >/dev/null 2>&1; then
  echo "==> apksigner not found; verifying APK signature with jarsigner..."
  jarsigner -verify "$APK_DEST"
else
  echo "ERROR: Neither apksigner nor jarsigner found to verify APK signature." >&2
  exit 1
fi

PUBLISH_CMD=(
  gh release create "$TAG"
  "dist/${APK_NAME}"
  "dist/checksum.txt"
  --repo "$REPO"
  --title "Cheguei $TAG"
  --generate-notes
)

if [[ "$DRY_RUN" == "true" ]]; then
  echo ""
  echo "==> DRY-RUN COMPLETE"
  echo "Artifacts:"
  echo "  - $APK_DEST"
  echo "  - $CHECKSUM_FILE"
  echo "Checksum:"
  cat "$CHECKSUM_FILE"
  echo "Publish command:"
  printf '  %q' "${PUBLISH_CMD[@]}"
  echo ""
  exit 0
fi

# Live publish safety checks
if [[ -n "$(git status --porcelain)" ]]; then
  echo "ERROR: Working tree is not clean. Commit or stash tracked changes before publishing a release." >&2
  exit 1
fi

if gh release view "$TAG" --repo "$REPO" >/dev/null 2>&1; then
  echo "ERROR: GitHub release '$TAG' already exists in $REPO." >&2
  exit 1
fi

echo "==> Publishing GitHub Release $TAG to $REPO..."
"${PUBLISH_CMD[@]}"

---
name: release-cheguei
description: Step-by-step workflow to bump version, verify signing & SHA-256 checksums, dry-run, and publish a signed Cheguei APK to GitHub Releases.
user-invocable: true
---

# Release Cheguei (`Andrelirasp/Cheguei`)

Follow this checklist for every `v1.x` release:

1. **Bump Version**:
   - Update `versionCode` (monotonically increasing integer) and `versionName` (`"X.Y.Z"`) in `app/build.gradle.kts`.
2. **Check Signing Setup**:
   - Confirm `keystore.properties` exists locally (gitignored) and points to `~/.android/cheguei-release.jks`. Never commit keystores or passwords.
3. **Dry-Run First**:
   - Run `./scripts/release.sh --dry-run` to execute `testDebugUnitTest`, `assembleRelease`, `apksigner verify --verbose`, and generate `dist/cheguei-vX.Y.Z.apk` + `dist/checksum.txt`.
   - Verify checksum locally: `(cd dist && sha256sum -c checksum.txt)`.
4. **Publish**:
   - Commit version bump and create/push tag if needed, then run `./scripts/release.sh` to publish `cheguei-vX.Y.Z.apk` and `checksum.txt` via `gh release create --repo Andrelirasp/Cheguei --generate-notes`.

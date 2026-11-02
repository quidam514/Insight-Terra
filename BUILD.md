# Build Guide

This guide records the build and validation commands that are wired in the current repository. Use `README.md` for the product overview and `RELEASE.md` for release signing and handoff.

Status date: 2026-05-14. Commands below are sourced from Gradle files, package scripts, CI, and existing shell scripts. The repo currently has a dirty working tree, so run `git status --short` before comparing verification output to previous runs.

## Prerequisites

- JDK 17.
- Android SDK with API 36 installed.
- Node.js and npm for `backend/` and `Insight Package Store/`.
- A shell that can run the repository scripts. On Windows, `gradlew.bat` works from PowerShell; the `.sh` helper scripts require Git Bash, WSL, or a compatible POSIX shell.

The repo keeps local Android SDK paths in `local.properties`. That file is ignored by git.

## Android App

From the repository root:

```bash
. ./scripts/setup-android-build-env.sh
./gradlew :app:assembleDebug
```

Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

Run the main JVM verification set:

```bash
./gradlew test
./gradlew lint
./gradlew detekt
./gradlew testFeatureSuite
```

Run the mesh regression suite directly:

```bash
./gradlew :feature:meshchat:testDebugUnitTest
```

Run map archive-reader focused tests when touching offline map archive code:

```bash
./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.OfflineTileReadersTest
```

Run Android instrumentation tests when an emulator or device is connected:

```bash
./gradlew :app:connectedDebugAndroidTest
```

Run the real-download instrumentation path only when a device has network access and the package/runtime smoke is intentionally being exercised:

```bash
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.annotation=com.vasyl.survivalai.RealDownloadTest
```

## Backend Service

```bash
cd backend
npm ci
npm run build
npm test
npm audit --audit-level=high
```

Development server:

```bash
cd backend
npm run dev
```

The backend service exposes shared package-store routes at both root and `/api/v1`.

## Package Store Service

```bash
cd "Insight Package Store"
npm ci
npm run build
npm test
npm run verify:sources
npm audit --audit-level=high
```

Development server:

```bash
cd "Insight Package Store"
npm run start:dev
```

The path contains spaces, so keep it quoted in shell commands and scripts.

## Release Build Checks

Release builds require a real HTTPS package-store endpoint unless embedded fallback is explicitly allowed.

Unsigned release validation with a live package-store endpoint:

```bash
./gradlew \
  -PreleasePackStoreBaseUrl=https://your-backend.example/ \
  :app:assembleRelease \
  :app:lintRelease
```

CI/local fallback release validation:

```bash
./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true
```

Local installable release smoke using debug signing and embedded fallback:

```bash
./scripts/build-local-install-apk.sh
```

Do not use the debug-signed fallback APK for production distribution.

## Full Local Verification Baseline

Use this before release-oriented changes or broad refactors:

```bash
. ./scripts/setup-android-build-env.sh
./gradlew assembleDebug test lint detekt testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest
./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true

cd backend
npm ci && npm run build && npm test && npm audit --audit-level=high

cd "../Insight Package Store"
npm ci && npm run build && npm test && npm run verify:sources && npm audit --audit-level=high
```

Current known verification limitation: this documentation pass has not yet re-run the full baseline. Any final pass/fail result is recorded in `docs/Project Status/09_CURRENT_STATUS.md` and `docs/Project Status/audit-notes/session_log.md` after the handoff package is generated.

## Cleanup

Preview cleanup targets:

```bash
./scripts/clean-workspace.sh --dry-run
```

Run cleanup:

```bash
./scripts/clean-workspace.sh
```

The cleanup script removes generated Gradle, npm, native, build, dist, and temporary outputs. It does not replace source verification.

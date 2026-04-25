# Build And Test Guide

## Required Toolchains

- JDK 17 (required for Android/Gradle)
- Android SDK + platform tools
- Node 20 (required for `backend/` and `Insight Package Store/`)
- Python 3.10+ (only for `tools/plant_id/` conversion workflow)

## Android Setup

Use the environment bootstrap script before Gradle commands:

```bash
. ./scripts/setup-android-build-env.sh
```

This script sets `JAVA_HOME`, `ANDROID_SDK_ROOT`, and updates `PATH` when possible.

## Android Build Commands

Linux/macOS/WSL:

```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew lint detekt
./gradlew testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest
```

Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat test
.\gradlew.bat lint detekt
.\gradlew.bat testFeatureSuite
.\gradlew.bat :feature:meshchat:testDebugUnitTest
```

Optional emulator instrumentation:

```bash
./gradlew connectedDebugAndroidTest
```

For local emulator installs on storage-constrained x86_64 AVDs, build only the emulator ABI:

```powershell
.\gradlew.bat :app:installDebug "-Pandroid.injected.build.abi=x86_64"
```

## Backend Build Commands

```bash
cd backend
npm ci
npm run build
npm test
```

Run locally:

```bash
npm run dev
```

## Package Store Build Commands

```bash
cd "Insight Package Store"
npm ci
npm run build
npm test
npm run verify:sources
```

Run locally:

```bash
npm run start:dev
```

## Full Local Verification Baseline

```bash
./gradlew assembleDebug test lint detekt testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest

cd backend && npm test
cd "../Insight Package Store" && npm test && npm run verify:sources
```

## Release Build Guardrails

- Release packaging requires `releasePackStoreBaseUrl` (`https://...`) unless explicitly opting into embedded fallback.
- Use `-PallowEmbeddedPackStoreReleaseFallback=true` only for local/offline release validation.
- See `RELEASE.md` for signing and artifact steps.

## Plant ID Conversion

Plant ID model conversion and parity checks are documented in `tools/plant_id/README.md`.

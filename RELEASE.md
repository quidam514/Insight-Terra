# Release Guide

For local build prerequisites and non-release validation commands, see `BUILD.md`.

Status date: 2026-05-14. This guide is command-accurate for the checked-in Gradle/Node scripts, but release readiness remains blocked until live endpoint, signing, real-device runtime, package install, and mesh smoke evidence are recorded.

## Release Readiness Checklist

- Android verification passes: build, unit tests, lint, detekt
- Mesh regression suite passes: `:feature:meshchat:testDebugUnitTest`
- Backend and Package Store tests pass
- Package source verification passes (`npm run verify:sources`)
- Real release endpoint (`https://...`) is defined, or explicit local fallback is intentionally used

## Pre-Release Verification

```bash
. ./scripts/setup-android-build-env.sh

./gradlew assembleDebug test lint detekt testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest
```

Optional emulator runtime verification:

```bash
./gradlew connectedDebugAndroidTest
```

## Unsigned Release APK

Use this for validation when signing credentials are unavailable:

```bash
./gradlew \
  -PreleasePackStoreBaseUrl=https://your-backend.example/ \
  :app:assembleRelease \
  :app:lintRelease
```

Output:

- `app/build/outputs/apk/release/app-release-unsigned.apk`

## Signed Release APK

Provide all signing inputs:

- `RELEASE_STORE_FILE`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Example:

```bash
export RELEASE_STORE_FILE=/absolute/path/to/release.jks
export RELEASE_STORE_PASSWORD=replace-me
export RELEASE_KEY_ALIAS=upload
export RELEASE_KEY_PASSWORD=replace-me

./gradlew \
  -PreleasePackStoreBaseUrl=https://your-backend.example/ \
  :app:assembleRelease \
  :app:lintRelease
```

Output (signed when all signing inputs are present):

- `app/build/outputs/apk/release/app-release.apk`

## Local Installable Release (Debug-Signed)

For local device install testing without a production keystore:

```bash
./scripts/build-local-install-apk.sh
```

Output:

- `app/build/outputs/apk/release/app-release-debug-signed.apk`

This helper intentionally uses embedded package-store fallback and debug signing. Do not use it for production distribution.

## Artifacts And Mapping

- Release APKs: `app/build/outputs/apk/release/`
- Proguard/R8 mapping: `app/build/outputs/mapping/release/`

## Backend Services Release Notes

Before release handoff, verify both Node services in production-like mode:

```bash
cd backend && npm run build && npm test
cd "../Insight Package Store" && npm run build && npm test && npm run verify:sources
```

## Required Release Evidence Still Missing

- Physical Android device GGUF runtime smoke using a real installed model.
- Real package download/install smoke output for model, map, and knowledge-vault package paths.
- Two-device Insight Mesh smoke covering discovery, send/receive, reconnect/queue flush, and permission recovery.
- Live HTTPS package-store release build without embedded fallback.
- Traffic capture or equivalent outbound-network review for privacy release evidence.

## Security Notes

- Never commit keystores or credentials.
- Keep release secrets in CI/secure environment variables.
- Use `PACK_STORE_PUBLIC_BASE_URL` in production Node deployments.

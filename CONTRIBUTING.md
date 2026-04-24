# Contributing

## Toolchains

- JDK 17 for Gradle and Android builds.
- Node 20 for `Insight Package Store`.
- Android SDK / emulator for device and instrumentation validation.

## Local Setup

### Android

```bash
./gradlew assembleDebug lint test
```

Release builds require an explicit HTTPS Package Store endpoint:

```bash
./gradlew -PreleasePackStoreBaseUrl=https://your-backend.example/ assembleRelease
```

Signed release APKs also require these signing inputs:

```bash
export RELEASE_STORE_FILE=/absolute/path/to/release.jks
export RELEASE_STORE_PASSWORD=replace-me
export RELEASE_KEY_ALIAS=upload
export RELEASE_KEY_PASSWORD=replace-me
./gradlew -PreleasePackStoreBaseUrl=https://your-backend.example/ :app:assembleRelease :app:lintRelease
```

See `docs/release/android-apk-packaging.md` for the full packaging flow.

### Package Store

```bash
cd "Insight Package Store"
nvm use
npm ci
npm run build
npm test
npm run start:dev
```

### Container Option

Use `.devcontainer/devcontainer.json` for a shared Node/JDK environment.

## Verification Baseline

Run these before merging meaningful changes:

```bash
./gradlew assembleDebug lint test
cd "Insight Package Store" && npm ci && npm run build && npm test
cd backend && npm ci && npm run build && npm test
```

## Current Release Blockers

- ZIM reader still needs real device smoke testing.
- Split ZIM download/install support is not end-to-end complete.

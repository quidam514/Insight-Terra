# Dependencies

## Gradle Audit Commands

```bash
./gradlew assembleDebug lint test
./gradlew -PreleasePackStoreBaseUrl=https://your-backend.example/ :app:assembleRelease :app:lintRelease
```

Signed APK packaging additionally requires:

```bash
export RELEASE_STORE_FILE=/absolute/path/to/release.jks
export RELEASE_STORE_PASSWORD=replace-me
export RELEASE_KEY_ALIAS=upload
export RELEASE_KEY_PASSWORD=replace-me
./gradlew -PreleasePackStoreBaseUrl=https://your-backend.example/ :app:assembleRelease :app:lintRelease
```

## Node Audit Commands

```bash
cd backend
npm outdated
npm audit --audit-level=high

cd "Insight Package Store"
npm outdated
npm audit --audit-level=high
```

## Current Policy

- Apply patch upgrades opportunistically after the existing build/test baseline passes.
- Apply minor upgrades in bounded batches with follow-up verification.
- Review major upgrades individually for API and behavior changes.
- Use CI and Dependabot automation for recurring audit visibility.

## Pinned Baseline

- Android Gradle Plugin: `8.5.2`
- Kotlin: `1.9.24`
- Compose BOM: `2024.06.00`
- Hilt: `2.52`
- Room: `2.6.1`
- OkHttp: `4.12.0`
- Retrofit: `2.11.0`
- Node runtime for Package Store: `20`

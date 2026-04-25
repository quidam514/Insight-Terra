# Contributing

## Before You Open A PR

1. Sync your local toolchain and environment from `BUILD.md`.
2. Run the verification baseline below.
3. Update docs when contracts or workflows change (`README.md`, `BUILD.md`, `RELEASE.md`, `ARCHITECTURE.md`, `FRONTEND.md`, `BACKEND.md`, `ROADMAP.md`).

## Verification Baseline

Android:

```bash
./gradlew assembleDebug test lint detekt testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest
```

Backend:

```bash
cd backend
npm ci
npm run build
npm test
```

Package Store:

```bash
cd "Insight Package Store"
npm ci
npm run build
npm test
npm run verify:sources
```

## Release-Sensitive Changes

If your change affects release behavior, also verify instructions in `RELEASE.md`, especially:

- release package-store endpoint requirements
- signing inputs and artifact paths
- release lint/build command behavior

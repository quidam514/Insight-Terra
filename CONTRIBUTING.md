# Contributing

Status date: 2026-05-14. Use this as a concise contributor checklist. For detailed local-model handoff rules, read `docs/Project Status/00_READ_FIRST.md` after the package is generated.

## Before You Open A PR

1. Sync your local toolchain and environment from `BUILD.md`.
2. Run the verification baseline below.
3. Update docs when contracts or workflows change (`README.md`, `BUILD.md`, `RELEASE.md`, `ARCHITECTURE.md`, `FRONTEND.md`, `BACKEND.md`, `ROADMAP.md`).
4. Review `git diff` and `git status --short`; do not mix unrelated dirty-tree work into the same change.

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
- real-device GGUF, package download, and mesh smoke evidence expectations

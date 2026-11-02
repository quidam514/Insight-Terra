# Insight Terra

Insight Terra is an offline-first Android field assistant. The app combines local LLM chat, offline maps, mesh messaging, and package-managed model/map/knowledge content.

## Current Status

Latest audit: [2026-11-02 application and package validation](docs/AUDIT_2026-11-02.md). It records the current repairs, verification evidence, and remaining release limits; the handoff status below describes the earlier baseline.

Status date: 2026-05-14. Current HEAD is `ee52fc7` (`Add startup and import hardening, catalog parity tests`) on branch `main`. The working tree is dirty with in-progress Android runtime, maps/archive, onboarding UI, package-lock, and test changes; treat the current files as source of truth and review `git status --short` before continuing development.

The canonical next-work roadmap is `docs/next_updates.md`. The long-form handoff package for smaller local models is `docs/Project Status/00_READ_FIRST.md`.

## Design and Architecture

See `design.md` for a focused design overview, component boundaries, runtime flow, and cross-module responsibilities.

## Current Product Surface

- Onboarding gate for first-run setup
- Home dashboard
- Agent chat (`chat`)
- Insight Mesh (`meshchat`)
- Maps (`maps`) and fullscreen maps (`maps/fullscreen`)
- Settings (`settings`) with package store entry
- Local Packs (`packs`) and Store (`insight-store`) flows

## Project Design Principles

- Offline-first behavior for core workflows.
- Shared catalog contract (`shared/package-store`) used by both Node services.
- Strong offline fallback behavior when package metadata endpoints are unavailable.
- Explicit runtime validation through automated suites.

## Repository Layout

- `app/` - Android entrypoint and navigation shell
- `core/` - shared data/runtime modules (`common`, `data`, `llm`, `network`, `storage`, `ui`, `vision`)
- `feature/` - user-facing features (`chat`, `meshchat`, `maps`, `onboarding`, `packs`, `settings`)
- `backend/` - Node backend service
- `Insight Package Store/` - Node package store service
- `shared/package-store/` - shared catalog and HTTP contract used by both Node services
- `scripts/` - Android build helpers
- `tools/plant_id/` - Plant ID conversion tooling
- `third_party/llama.cpp-b8565/` - vendored native runtime source used by `core/llm`

## Runtime Summary

- Android shell hosts feature routes in a Compose single-activity app (`app/`).
- `core/network` handles package catalog operations and download resolution.
- `core/data` stores runtime preferences, model/map state, and app content metadata.
- `backend/` and `Insight Package Store/` provide catalog and package endpoint parity via shared `shared/package-store` routes.

## Quick Start

### Android app

```bash
. ./scripts/setup-android-build-env.sh
./gradlew :app:assembleDebug
```

Windows PowerShell equivalent:

```powershell
.\gradlew.bat :app:assembleDebug
```

### Backend service

```bash
cd backend
npm ci
npm run dev
```

### Package Store service

```bash
cd "Insight Package Store"
npm ci
npm run start:dev
```

### Build and validation (recommended)

```bash
./gradlew test
./gradlew lint detekt
./gradlew testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest
./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true

cd backend
npm ci && npm test

cd ../"Insight Package Store"
npm ci && npm test && npm run verify:sources
```

## Common Verification

```bash
./gradlew assembleDebug test lint detekt testFeatureSuite
./gradlew :feature:meshchat:testDebugUnitTest

cd backend
npm test

cd "../Insight Package Store"
npm test
npm run verify:sources
```

## Documentation

- `BUILD.md` - local setup, build, and test commands
- `RELEASE.md` - release checklist, signing, and artifact verification
- `ARCHITECTURE.md` - module boundaries and data flow
- `FRONTEND.md` - routes, shell behavior, and UI contracts
- `BACKEND.md` - backend and package-store API/runtime contract
- `ROADMAP.md` - active unresolved work
- `PRIVACY.md` - privacy and network-surface policy
- `docs/offline/OFFLINE_CONTRACT.md` - offline behavior requirements
- `design.md` - design overview and architectural rationale
- `docs/next_updates.md` - detailed current roadmap and task cards
- `docs/Project Status/00_READ_FIRST.md` - handoff entrypoint for local weak-model sessions

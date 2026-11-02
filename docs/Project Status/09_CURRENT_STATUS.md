# Current Status

## Summary

As of 2026-05-14, Insight Terra is a feature-rich Android-first offline field assistant with optional Node package services. The repository is actively developed and currently dirty. Backend and package-store Node tests passed after this handoff package was created, but Android, native runtime, maps, onboarding, and device flows still need targeted verification. The biggest partial feature risk is offline archive-map rendering: archive metadata/readers/provider code exists, but package-store basemap publication and renderer registration are not confirmed.

## What Works

| Area | Evidence |
|---|---|
| Android module structure | `settings.gradle.kts` includes app/core/feature modules |
| Compose app shell | `MainActivity.kt` defines routes and shell chrome |
| Startup loading/onboarding gate | `SurvivalAppRoot`, `shouldShowStartupLoading`, `shouldShowOnboarding` |
| Room persistence | `SurvivalDatabase.kt` version 12 with schemas 7-12 |
| Node package route sharing | `backend/src/app.ts`, `Insight Package Store/src/index.ts`, `shared/package-store/service.mts` |
| Backend Node verification | `npm test` in `backend` passed 22/22 on 2026-05-14 |
| Package Store Node verification | `npm test` in `Insight Package Store` passed 26/26 on 2026-05-14 |
| CI command definitions | `.github/workflows/ci.yml` |
| Embedded catalog fallback | `EmbeddedPackageStoreCatalog.kt`, package-store parity tests |
| Mesh transport code | `feature/meshchat/transport/**` |
| Offline tile reader tests | `OfflineTileReadersTest.kt` exists |

## What Is Partial

| Area | What Works | What Is Missing | Evidence |
|---|---|---|---|
| Offline archive maps | Archive fields, tile readers, provider, focused tests | Confirmed `MapRenderCoordinator` registration, package-store basemap entries, Android fallback basemap parity | `OfflineArchiveTileProvider.kt`, `OfflineTileReaders.kt`, `packManifest.mts` |
| ZIM knowledge vault | Split validation and package metadata wording | Article extraction, indexing, search, citations | `VaultRepository.kt`, `ZimArchiveValidatorTest.kt` |
| Durable downloads | Onboarding uses WorkManager | Store/settings/maps shared durable operation model | `OnboardingPackProvisionWorker.kt`, feature docs |
| Release readiness | Build scripts and CI exist | Physical runtime/package/mesh smoke and live endpoint evidence | `RELEASE.md`, `ROADMAP.md` |
| Setup recovery | Setup readiness computed | Direct tested repair actions for each missing requirement | `MainActivity.kt`, `FRONTEND.md` |

## What Is Broken or Risky

| Area | Problem | Evidence | Impact |
|---|---|---|---|
| Working tree | Dirty source and lockfiles | `git status --short` | Android/runtime verification status is uncertain |
| Archive maps | Feature may be overclaimed | Provider/readers exist without confirmed full wiring | User could expect unsupported maps to render |
| Real-device runtime | No recorded physical GGUF smoke | `ROADMAP.md`, `RELEASE.md` | Release blocker |
| Physical mesh | No recorded two-device field run | `ROADMAP.md` | Release blocker |
| Large screens | Large files and detekt baselines | `feature/chat`, `feature/maps`, `feature/packs`, settings | Refactor risk |

## What Is Unconfirmed

| Area | Why Unconfirmed | How to Verify |
|---|---|---|
| Full targeted Android test pass on dirty tree | Android/Gradle tests were not rerun after docs/package creation | Run commands in `06_BUILD_RUN_TEST_DEBUG.md` |
| Archive renderer registration | Source scan did not find provider usage in renderer | Inspect `MapRenderCoordinator.kt` and run maps tests |
| Production deployment shape | No deployment manifest found | Inspect infrastructure/deployment context outside repo |
| Device traffic privacy evidence | No capture record found | Run device traffic review during release validation |

## Most Recent Development Direction

Recent commits focus on startup/import hardening, catalog parity tests, onboarding/permission fixes, package-store path hardening, and quality cleanup. Current dirty files continue work in app shell, onboarding, maps, LLM, data/network, tests, and Node lockfiles.

## Immediate Next Best Actions

1. Run `git status --short` and classify dirty files.
2. Run targeted Android tests for dirty modules.
3. Decide whether archive maps are completed now or explicitly de-scoped.
4. Record all verification output in `audit-notes/session_log.md`.

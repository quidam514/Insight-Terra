# Current State

Audit date: 2026-05-14
Repository: `E:\CODEX\insight-terra`
Git branch: `main` at `ee52fc7` (`Add startup and import hardening, catalog parity tests`)

This document describes the current repo state as verified from source code, build files, scripts, tests, and existing documentation. When documentation disagrees with code, code is treated as source of truth.

## 2026-05-14 Status Update

- Working tree is dirty. Modified areas include app shell/onboarding UI, Android package/runtime tests, `core/data`, `core/llm`, `core/network`, `feature/maps`, `feature/chat`, and Node lockfiles.
- Offline map archive support is partial in the current tree: common/runtime archive metadata and tile readers exist, but renderer integration and package-store basemap publication are not confirmed.
- `docs/next_updates.md` is the required detailed roadmap after the existing Markdown gate; `docs/Project Status/00_READ_FIRST.md` is the required local-model handoff entrypoint.
- A pre-flight repository-size scan timed out after 120 seconds during this documentation pass; later inventory used Git and `rg --files` instead.

## Project Overview

Insight Terra is currently an offline-first Android field assistant. The working app combines local chat, package-managed model/map/knowledge assets, offline maps, mesh messaging, settings, onboarding, and package store flows.

The project appears intended to become a release-ready Android app for field use where the primary capabilities keep working offline, while package download, catalog refresh, and external content discovery use the network when available.

Current maturity: feature-rich internal beta. The app has substantial implementation and tests, but release hardening is not complete because real-device validation, release packaging, background resiliency, and some documentation alignment still have gaps.

## Main Technologies

| Area | Current implementation |
| --- | --- |
| Android app | Kotlin, Jetpack Compose, Hilt, Navigation Compose |
| Persistence | Room, DataStore, app-internal file storage |
| Background work | WorkManager for onboarding package provisioning |
| Local inference | Native llama.cpp bridge through CMake/JNI with stub fallback |
| Offline maps | MapLibre, MBTiles/PMTiles/GeoJSON handling |
| Mesh messaging | BLE, foreground service, debug local broker, Nostr relay transport |
| Vision | Local bitmap heuristics and bundled TFLite plant recognition assets |
| Backend services | Node.js, TypeScript, Fastify, shared package-store route module |
| Tests | Gradle unit tests, Android instrumentation tests, Node test suites |
| CI | GitHub Actions for Android, backend, and package-store service |

Current verified version evidence from `gradle/libs.versions.toml`: Android Gradle Plugin `8.10.0`, Kotlin `2.1.20`, Compose BOM `2026.04.01`, Hilt `2.58`, Room `2.8.4`, MapLibre `13.0.1`, OkHttp `4.12.0`, TensorFlow Lite `2.16.1`.

## Main Executable And Build Targets

| Target | Evidence | Purpose |
| --- | --- | --- |
| Android app | `settings.gradle.kts`, `app/build.gradle.kts` | Main product, applicationId `com.vasyl.survivalai` |
| Package Store service | `Insight Package Store/package.json` | Catalog/download service using shared package-store routes |
| Backend API service | `backend/package.json` | API service exposing package-store routes at root and `/api/v1` |
| Native llama runtime | `core/llm/src/main/cpp/CMakeLists.txt` | JNI bridge to vendored/reference llama.cpp or stub bridge |
| Local release APK script | `scripts/build-local-install-apk.sh` | Builds release APK with embedded package-store fallback and debug signing |
| Mesh debug broker | `scripts/insight-mesh-debug-broker.py` | Local HTTP broker for emulator mesh smoke testing |

## Runtime Dependencies And Integrations

| Dependency or integration | Current use |
| --- | --- |
| Package store base URL | Android `core:network` uses `PACK_STORE_BASE_URL`; debug defaults to `https://offline.invalid/`; release requires HTTPS unless explicitly allowing embedded fallback |
| Hugging Face | Android package discovery/download URL building through `HuggingFaceApiService` and package manifests |
| geoBoundaries | Shared package-store map overlay generation and Android regional map catalog flows |
| Wikimedia/Kiwix ZIM index pages | Shared knowledge-vault source catalog discovers ZIM options by parsing HTML |
| Nostr relays | Mesh internet transport defaults to several public relay URLs |
| MapLibre | Initialized in `SurvivalApp.onCreate()` and used by maps feature |
| Android BLE/location/camera/notifications | Mesh, maps, chat attachments, onboarding permissions |

## Repository Structure

| Path | Current purpose | Status |
| --- | --- | --- |
| `app/` | Android application shell, startup, navigation, home dashboard, app-level tests | Active |
| `core/common/` | Shared domain models and helpers | Active |
| `core/data/` | Room database, DataStore preferences, repositories for packs, vault, maps, chat, mesh | Active |
| `core/llm/` | Native LLM engine, preflight/smoke checks, prompt templates, GGUF parsing | Active |
| `core/network/` | Package store client, embedded fallback catalog, Hugging Face client, download verification | Active |
| `core/storage/` | App storage paths and device capability monitors | Active |
| `core/ui/` | Shared Compose theme/components | Active |
| `core/vision/` | Image analysis and plant recognition assets/services | Active |
| `feature/chat/` | Chat UI, local inference flow, attachments, RAG context, plant chat orchestration | Active |
| `feature/maps/` | Offline maps, saved places, tracks, imports/exports, regional downloader, navigation preview | Active but large and complex |
| `feature/meshchat/` | Mesh messaging UI, BLE/debug/Nostr transport, foreground service | Active |
| `feature/onboarding/` | First-run permissions and package provisioning | Active |
| `feature/packs/` | Packs and Insight Store UI for local and remote package management | Active but large and complex |
| `feature/settings/` | Settings, model/map/vision selection, diagnostics, package-store screen | Active but large and coupled |
| `backend/` | Fastify backend service with versioned package-store routes | Active |
| `Insight Package Store/` | Fastify package-store service with unversioned routes | Active |
| `shared/package-store/` | Shared catalog, routes, validation, generated map overlays | Active source shared by both Node services |
| `scripts/` | Build, cleanup, Android env, mesh smoke scripts | Active |
| `tools/plant_id/` | Developer conversion tool for plant TFLite assets | Active developer utility |
| `third_party/llama.cpp-b8565/` | Vendored native inference source | Active runtime dependency |
| `.worktrees/` | Local Git worktrees for prior feature branches | Local dev artifact, ignored |

## Important Config Files

| File | Current role |
| --- | --- |
| `settings.gradle.kts` | Declares Android modules |
| `build.gradle.kts` | Root Gradle plugin/dependency/test/detekt conventions |
| `gradle/libs.versions.toml` | Central dependency versions |
| `app/src/main/AndroidManifest.xml` | App permissions, `SurvivalApp`, `MainActivity`, FileProvider |
| `core/network/build.gradle.kts` | Package-store base URL policy and release guard |
| `.github/workflows/ci.yml` | Android/backend/package-store CI |
| `.github/dependabot.yml` | Gradle, backend npm, and Package Store npm dependency updates |
| `backend/src/config/env.ts` | Backend env validation |
| `Insight Package Store/src/config/env.ts` | Package Store env validation |

## Documentation Reality Checks

| Documented claim | Current code reality |
| --- | --- |
| `README.md` and `design.md` refer to `BUILD.md` | `BUILD.md` now exists with verified Android, backend, Package Store, release, and cleanup commands |
| `FRONTEND.md` says shell readiness depends on active chat model and render-ready map pack | `MainViewModel` computes setup readiness from active model and render-ready map availability; `SurvivalAppRoot` keeps onboarding as the entry gate and surfaces setup status through the shell/home recovery UI |
| ZIM support appears in plans and package catalogs | `VaultRepository` supports package metadata and document excerpts; article-level ZIM extraction/vector retrieval is explicitly not implemented |
| Mesh is implemented as BLE/debug/Nostr transport | Code implements all three, but `ROADMAP.md` still lists physical multi-device validation as missing |
| Release flow exists | Release scripts and CI exist, but release readiness still depends on signing, live package-store URL, real-device runtime/package validation, and smoke records |
| Offline archive maps are planned in superpowers docs | Code now contains partial archive metadata/readers, but source scan did not confirm renderer registration or shared package-store basemap entries |

## Current Build And Verification Surface

CI currently runs:

- Android: `./gradlew assembleDebug test lint :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true`
- Package Store: `npm ci`, `npm run build`, `npm test`, `npm audit --audit-level=high`
- Backend: `npm ci`, `npm run build`, `npm test`, `npm audit --audit-level=high`

Android instrumentation tests exist for app navigation, package provisioning, real package downloads, and runtime preflight. Real package/runtime validation appears present as code but not recorded as a completed release gate in the repo.

## Current Risk Summary

Highest-value hardening should focus on:

- Continuing to align startup readiness and recovery actions with documented setup expectations.
- Keeping Android embedded catalog and shared Node package catalog parity tests in CI.
- Making downloads and background operations resilient to process death.
- Reducing feature coupling and very large ViewModel/screen files without changing behavior.
- Adding missing release, real-device, mesh, and package install smoke evidence.
- Keeping implementation docs current as hardening work lands.

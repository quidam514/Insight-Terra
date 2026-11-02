# Module Inventory

Audit date: 2026-05-14

Status legend:

- Stable: coherent implementation with tests and clear boundaries.
- Functional but needs hardening: implemented and wired, but has reliability, size, validation, or maintainability risks.
- Partially implemented: wired surface exists, but core behavior is incomplete or intentionally limited.
- Broken: code path appears unable to work in current state.
- Duplicate/legacy: overlaps another active path or is stale.
- Unused/abandoned: present but not wired into current app/runtime.
- Unknown: needs deeper inspection before relying on it.

## Android App Shell

| Module | Status | Purpose | Main files | Inputs | Outputs | Dependencies | Weaknesses | Recommended hardening | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| App startup and navigation | Functional but needs hardening | Initializes app, MapLibre, mesh starter, Compose shell, route graph | `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt`, `MainActivity.kt` | Android launch, app preferences, active agent, map catalog, device capability | Main UI route tree | Hilt, Compose Navigation, DataStore, MapLibre, mesh service | Setup readiness is surfaced but recovery actions are still spread across home/settings/packs | Add direct model/map repair actions and startup state tests | P0 |
| Home dashboard | Functional but needs hardening | Aggregates field readiness, quick actions, recent activity | `app/src/main/java/com/vasyl/survivalai/home/HomeScreen.kt`, `HomeModels.kt` | Battery, storage, GPS, preflight, packs, vault, sessions, saved locations | Dashboard UI and navigation callbacks | Core data/storage/llm/vision/maps | Very large UI/ViewModel surface; many service dependencies | Extract dashboard state assembly and action handlers without changing UI behavior | P2 |
| Runtime package entry point | Stable | Test-only Hilt access to runtime package services | `app/src/androidTest/java/com/vasyl/survivalai/RuntimePackageEntryPoint.kt` | Instrumentation tests | Service handles | Hilt | No app runtime concern | Keep aligned with package/runtime test needs | P3 |

## Core Modules

| Module | Status | Purpose | Main files | Inputs | Outputs | Dependencies | Weaknesses | Recommended hardening | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `core:common` | Stable | Shared domain models/helpers | `core/common/src/main/java/...` | App/domain data | Typed common models | Kotlin | Low risk | Keep as shared model boundary | P3 |
| `core:data` Room database | Functional but needs hardening | Persistent app data for agents, chat, packs, vault, maps, mesh | `SurvivalDatabase.kt`, DAO/entity files, `SurvivalDatabaseMigrations.kt` | Repository writes, imports, messages, settings | Room tables and flows | Room, Hilt | Migration registry coverage exists; full migration execution fixtures are still absent | Add Room migration execution tests with historical DB fixtures | P1 |
| Preferences repository | Stable | DataStore-backed app preferences | `DataStoreAppPreferencesRepository.kt` | User settings, onboarding state, selected packs, mesh settings | Preference flows and updates | DataStore protobuf | Emits defaults on read IO exceptions; broad settings file | Add corruption/recovery diagnostics and targeted tests for critical setup flags | P2 |
| Storage manager | Stable | Owns app-internal file paths | `StorageManager.kt` | App context | Model/map/vault/upload/export/diagnostic directories | Android file APIs | Cross-platform mostly irrelevant for Android, but path assumptions affect tests/tools | Keep all file path creation through this module | P2 |
| Packs repository | Functional but needs hardening | Imports/removes LLM, map, vision, and knowledge packages | `PacksRepository.kt` | Local files, downloaded package descriptors | Installed packages, active preference updates, lifecycle callbacks | Room, StorageManager, map lifecycle, GGUF/ZIM validators | Complex install logic; partial package formats; cleanup/process-death risks | Add transactional install records and more failure-mode tests for interrupted installs | P0 |
| Vault repository | Partially implemented | Imports documents and builds RAG context from excerpts/package metadata | `VaultRepository.kt` | PDF/DOCX/TXT/MD/chat upload files, queries | Document records, excerpts, prompt context | Room, file extractors | ZIM article-level extraction/vector search is not implemented; oversized files are bounded but typed error taxonomy is incomplete | Keep docs explicit and add better ingestion error taxonomy | P1 |
| Maps repository | Functional but needs hardening | Saved locations, recent searches, trails, navigation override, backtrack trail | `MapsRepository.kt` | GPS/location/user map actions | Room records and JSON/CSV files | Room, StorageManager, serializers | Mixed Room and file persistence; concurrency handled with mutexes but file corruption recovery is limited | Add file corruption recovery tests and bounded history policies | P1 |
| LLM runtime | Functional but needs hardening | Native inference, preflight, smoke tests, prompt templates, GGUF metadata | `NativeLlamaEngine.kt`, `NativeBridge.kt`, `ModelPreflightService.kt`, `ModelSmokeTestService.kt`, `core/llm/src/main/cpp/CMakeLists.txt` | GGUF path, prompt requests, runtime settings | Token stream, preflight/smoke status | JNI, llama.cpp, coroutines | Real runtime depends on vendored/reference source and device validation; stub fallback can hide missing native setup outside tests | Keep runtime preflight visible and record real-device smoke results as release gate | P0 |
| Network/package-store client | Functional but needs hardening | Catalog, generated options, downloads, verification, embedded fallback | `PackageStoreRepository.kt`, `PackService.kt`, `EmbeddedPackageStoreCatalog.kt` | Base URL, package IDs/options, download requests | Catalog state, downloaded files | Retrofit, OkHttp, shared contract by convention | Android embedded catalog has parity coverage; downloads outside onboarding are not process-resilient | Move long downloads to durable work | P0 |
| Hugging Face client | Functional but needs hardening | Search compatible models and resolve download URLs | `HuggingFaceApiService.kt`, related repository files | Search query, repo id, optional auth token | Model metadata and download options | Retrofit/OkHttp | Optional auth path has no clear UI wiring; remote schema/rate-limit risks | Add UI/auth decision and contract tests with mocked responses | P2 |
| Vision and plant recognition | Functional but needs hardening | Image heuristics and bundled TFLite plant assets | `VisionAnalyzer.kt`, `TflitePlantRecognitionService.kt`, `PlantIdAssetManager.kt` | Images, installed/bundled plant assets | Captions, tags, plant candidates, asset status | TensorFlow Lite, DataStore | Plant conversion source is a dev workflow; runtime depends on bundled asset integrity | Keep asset hash checks and add user-facing recovery for missing/corrupt assets | P1 |

## Feature Modules

| Module | Status | Purpose | Main files | Inputs | Outputs | Dependencies | Weaknesses | Recommended hardening | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `feature:chat` | Functional but needs hardening | Local assistant chat, sessions, attachments, RAG context, plant/location support | `ChatScreen.kt`, chat support/orchestrator files | User text, files, images, location, active agent/model | Chat messages, exports, inference responses | Core data/llm/vision, `feature:maps` location provider | Large file; cross-feature dependency on maps; many error branches | Extract send pipeline/coordinators and move location provider boundary into shared/core module | P1 |
| `feature:maps` | Functional but needs hardening | Offline map display, saved places, tracks, regional downloads, imports/exports, navigation preview | `MapsScreen.kt`, `MapsViewModel.kt`, `MapsInterchangeRepository.kt`, map lifecycle/resolver files | GPS, map packs, imports, package-store options | Map UI, saved locations/tracks, exported files, chat context | MapLibre, core data/network/storage | Very large UI; import parsers can consume large files; regional download jobs are ViewModel-bound | Add import limits, parser streaming where practical, and durable regional download state | P0 |
| `feature:meshchat` | Functional but needs hardening | Mesh messaging over BLE, debug local, and Nostr | `HybridMeshTransportManager.kt`, `BleMeshTransportManager.kt`, `NostrRelayManager.kt`, `DefaultMeshChatRepository.kt`, UI files | Permissions, peers, messages, relays, BLE events | Conversations, messages, receipts, peer/location/topology state | BLE, WebSockets, Room, foreground service | Physical multi-device validation still open; complex permission/service lifecycle | Add repeatable two-device smoke evidence and lifecycle fault tests | P0 |
| `feature:onboarding` | Functional but needs hardening | First-run setup, permissions, recommended package provisioning | `OnboardingScreen.kt`, `OnboardingViewModel.kt`, `OnboardingPackProvisionWorker.kt` | User permissions, catalog, device capability | Seeded packages/settings and `onboardingComplete` | WorkManager, package store, packs repo | If catalog unavailable, setup is blocked; app shell later only checks onboarding flag | Align onboarding completion with runtime readiness and fallback messaging | P0 |
| `feature:packs` | Functional but needs hardening | Local packs, Insight Store, HF discovery, map/ZIM source selectors, generated map downloads | `PacksScreen.kt` | Catalogs, HF search, device capability, local package state | Installed/removed/downloaded packages and UI status | Core data/network/storage, map lifecycle | Very large file; many async operations; broad state; limited tests for full UI flow | Split state/actions by lane and add package install regression tests | P1 |
| `feature:settings` | Functional but needs hardening | App settings, agents, package selection, runtime diagnostics, mesh settings, package-store screen | `SettingsScreen.kt`, `SettingsViewModel.kt`, `PackageStoreScreen.kt` | User settings, models, maps, diagnostics requests | Preference updates, diagnostics export, import/remove operations | Core data/llm/vision/storage/network, feature packs UI state | Large ViewModel suppressions; package store screen overlaps packs/Insight Store responsibilities | Clarify settings vs store ownership and extract diagnostics/model settings services | P1 |

## Backend And Shared Services

| Module | Status | Purpose | Main files | Inputs | Outputs | Dependencies | Weaknesses | Recommended hardening | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `shared/package-store` routes | Stable | Shared package catalog, download URL, generated map overlays, source catalogs, capability endpoint | `shared/package-store/service.mts`, `catalog/*.mts` | HTTP requests, catalog manifests, external source catalogs | JSON catalog/options/download responses and generated overlays | Fastify-compatible types, zod, fs, fetch | Android fallback catalog is separately maintained but now parity-tested; some manifest hashes are intentionally empty | Generate Android fallback if catalog growth makes duplication costly | P2 |
| `backend` service | Stable | Fastify API service with shared routes at root and `/api/v1` | `backend/src/app.ts`, `server.ts`, `config/env.ts`, tests | HTTP requests, env config | Health and package-store API responses | Fastify, shared service | Release smoke evidence is not recorded | Add release smoke command output capture | P2 |
| `Insight Package Store` service | Stable | Fastify package-store service with unversioned shared routes | `Insight Package Store/src/index.ts`, config/tests | HTTP requests, env config | Catalog/download responses | Fastify, shared service | Path with spaces is handled in npm start, but increases script/tooling fragility | Keep quoted paths and include script smoke in release checklist | P2 |

## Scripts, Tools, And Local Artifacts

| Module | Status | Purpose | Main files | Weaknesses | Recommendation | Priority |
| --- | --- | --- | --- | --- | --- | --- |
| Android env setup | Stable | Finds SDK/JDK and writes `local.properties` when missing | `scripts/setup-android-build-env.sh` | Shell-specific; Windows users need WSL/Git Bash | Document required shell path in build docs | P2 |
| Local release APK script | Functional but needs hardening | Builds release with fallback and debug signing | `scripts/build-local-install-apk.sh` | Not a production signing path; fallback release needs explicit awareness | Keep as local smoke script and separate from production release command | P1 |
| Mesh two-device smoke | Functional but needs hardening | Automates debug broker and two emulator install/permission flow | `scripts/insight-mesh-two-device-smoke.ps1` | Leaves broker process for user cleanup; emulator-dependent | Add output capture and acceptance criteria to QA docs | P1 |
| Plant conversion tool | Active developer utility | Converts external PlantRecog model to TFLite assets | `tools/plant_id/*` | External `References/PlantRecog-2.0.0` is not present in current repo | Treat as maintainer tool, not runtime feature | P3 |
| `.worktrees/` | Local dev artifact | Parallel branches for map/ZIM work | `.worktrees/*` | Not part of main source; may confuse audits | Leave ignored; do not treat as product source | P3 |
| `node_modules/`, `dist/`, `.gradle/` | Local generated artifacts | Build outputs and dependency installs | backend/package-store/build dirs | Large local artifacts | Keep ignored and clean with existing script when needed | P3 |

## Duplicate Or Boundary-Leak Inventory

| Area | Classification | Evidence | Risk | Recommended action |
| --- | --- | --- | --- | --- |
| Package catalog data | Duplicate/legacy risk | Android `EmbeddedPackageStoreCatalog.kt` and Node `shared/package-store/catalog/packManifest.mts` both define fallback package data | Catalog drift and mismatched install behavior | Add contract test or generation step |
| Package store UI surfaces | Duplicate/legacy risk | `feature:packs` has Packs/Insight Store flows; `feature:settings` has `PackageStoreScreen.kt` and references packs UI state | Confusing ownership and repeated UI/state logic | Define single owner for store workflows and keep settings as entry/config surface |
| Chat-to-maps location provider | Boundary leak | `feature:chat` depends on `feature:maps` for `LocationContextProvider` | Feature coupling and harder modular testing | Move provider interface/implementation boundary to core/shared module |
| Backend capability endpoint | Partially implemented exposure | `/device/capability` exists in shared service and Retrofit, but Android uses local analyzer and does not submit capability in audited code | Backend logic not used by UI/runtime | Either wire telemetry intentionally or remove/de-scope endpoint from product docs |

## 2026-05-14 Module Status Corrections

| Module | Correction | Evidence | Action |
| --- | --- | --- | --- |
| `feature:maps` archive rendering | Partial, not release-ready | `OfflineArchiveTileProvider.kt` and `OfflineTileReaders.kt` exist; no confirmed `MapRenderCoordinator` usage found in source scan | Complete or de-scope before claiming MBTiles/PMTiles rendering |
| `shared/package-store` maps catalog | Does not publish planned Ontario basemap packages | `shared/package-store/catalog/packManifest.mts` has `maps-geofabrik-regional-extracts` but no `maps-basemap-ontario-*` ids | Add catalog entries only when payload URLs/checksums are real |
| `core:llm` native bridge | Stub fallback file is now `llama_bridge_unavailable.cpp`; deleted dirty file is `llama_bridge_stub.cpp` | `git status --short`, `core/llm/src/main/cpp/CMakeLists.txt` | Keep docs and tests on the current unavailable-runtime naming |

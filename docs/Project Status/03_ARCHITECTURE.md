# Architecture

## High-Level Summary

Insight Terra is an Android-first, offline-first application. The Android app hosts feature modules in a single Compose activity, stores local state through Room/DataStore and app-internal files, uses MapLibre for maps, uses a JNI bridge to llama.cpp for local inference, and optionally talks to Node Fastify services that expose shared package-store catalog/download routes.

## Entry Points

| Entry Point | File | Purpose | Evidence |
|---|---|---|---|
| Android app | `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt` | Compose shell, onboarding gate, routes | Source read |
| Android application | `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt` | MapLibre init and mesh service start-if-allowed | Source read |
| Backend service | `backend/src/server.ts` | Starts Fastify backend app | Source read |
| Backend app builder | `backend/src/app.ts` | Registers CORS, errors, health, catalog routes | Source read |
| Package Store service | `Insight Package Store/src/index.ts` | Starts package-store Fastify app | Source read |
| Shared package routes | `shared/package-store/service.mts` | Defines package/catalog/device routes | Source read |
| Native LLM bridge | `core/llm/src/main/cpp/CMakeLists.txt` | Selects real or unavailable native bridge | Source read |

## Major Areas

| Area | Responsibility | Key Files | Depends On | Evidence |
|---|---|---|---|---|
| App shell | Startup, onboarding gate, shell chrome, routes | `MainActivity.kt`, `SurvivalApp.kt` | Compose, Hilt, feature modules | Source |
| Persistence | Room DB, preferences, repositories | `SurvivalDatabase.kt`, repository files | Room, DataStore | Source |
| Package store client | Catalog, fallback, downloads | `PackageStoreRepository.kt`, `EmbeddedPackageStoreCatalog.kt` | Retrofit, OkHttp | Source |
| Local LLM | Preflight, smoke, native generation | `NativeLlamaEngine.kt`, `ModelSmokeTestService.kt` | JNI, llama.cpp | Source |
| Maps | Map UI/runtime, packs, imports, navigation preview | `MapsScreen.kt`, `MapRenderCoordinator.kt`, `OfflineMapPackResolver.kt` | MapLibre, core data/network | Source |
| Mesh | BLE/debug/Nostr messaging | `feature/meshchat/**` | Android BLE, WebSockets, Room | Source/test inventory |
| Node services | HTTP package APIs | `backend`, `Insight Package Store`, `shared/package-store` | Fastify, zod | Source/package scripts |

## Runtime Flow

1. Android starts `SurvivalApp.onCreate()`, initializes MapLibre, then calls `MeshForegroundServiceStarter.startIfAllowed()`.
2. `MainActivity.onCreate()` calls `setContent` and renders `SurvivalAppRoot`.
3. `MainViewModel` combines preferences, active agent, and map catalog state.
4. `SurvivalAppRoot` shows startup loading until preferences load.
5. If `onboardingComplete` is false, `OnboardingRoute` owns the screen.
6. Otherwise the app opens the main `NavHost` at `home`.
7. Feature screens read/write through repositories and shared runtime services.
8. Package catalog/download flows use `core/network`, then install through `core/data`.
9. Local chat generation uses preflight and `core/llm`.

## Data Flow

User actions enter Compose screens under `app/` or `feature/*`. Feature ViewModels call repositories in `core/data` and clients in `core/network`. Persistent user state is stored in Room, DataStore, and app-internal files through `StorageManager`. Node services serve package catalog data through shared routes; Android can fall back to embedded catalog data when remote catalog traffic is unavailable.

## State Management

- App preferences: DataStore via `AppPreferencesRepository`.
- Relational state: Room database `SurvivalDatabase` version 12.
- Long onboarding package work: WorkManager via `OnboardingPackProvisionWorker`.
- Map files/trails/searches: mixed Room and file-backed state under maps storage.
- Mesh messages/peers/conversations: Room-backed entities/DAOs.

## Persistence

| Storage | Evidence | Notes |
|---|---|---|
| Room | `SurvivalDatabase.kt`, schema JSON files 7-12 | Version 12, export schema true |
| DataStore | `DataStoreAppPreferencesRepository.kt` | Preferences and setup/settings state |
| App files | `StorageManager.kt` and repositories | Models, maps, vault, uploads, exports |
| Node local packages | `PACKS_DIR`, `packages/` | Optional local package assets and generated overlays |

## External I/O

| Service | Current Use | Evidence |
|---|---|---|
| Package Store backend | Catalog/download/map/knowledge options | `PackService.kt`, `shared/package-store/service.mts` |
| Hugging Face | Model discovery/download URLs | `HuggingFaceApiService.kt`, package manifest |
| Wikimedia/Kiwix | Knowledge vault ZIM catalog | `knowledgeVaultSourceCatalog.mts` |
| geoBoundaries | Generated map boundary overlays | `mapOverlayCatalog.mts` |
| Nostr relays | Mesh internet bridge | `feature/meshchat/transport/nostr` |

## Error Handling

Android repositories and ViewModels mix domain results with caught exceptions. Node services normalize errors to JSON through plugins/shared helpers with expected `400`, `404`, `409`, `429`, and `502` status classes. Long Android operations still need more consistent typed failure categories.

## Testing Approach

Gradle/JUnit/Robolectric local unit tests cover core and feature modules. Android instrumentation tests cover app navigation, package provisioning, runtime preflight, and real download paths. Node tests use `node --test` after TypeScript build. CI runs Android build/test/lint/release fallback, backend build/test/audit, and Package Store build/test/audit.

## Configuration Approach

- Android release signing reads Gradle properties or `RELEASE_*` environment variables.
- `core/network` sets `PACK_STORE_BASE_URL` from `debugPackStoreBaseUrl`, `releasePackStoreBaseUrl`, or `RELEASE_PACK_STORE_BASE_URL`.
- Node services read `HOST`, `PORT`, `PACKS_DIR`, `PACK_STORE_PUBLIC_BASE_URL`, `CORS_ALLOWED_ORIGINS`, and `OUTBOUND_HTTP_TIMEOUT_MS`.
- `LLAMA_CPP_SOURCE_DIR` can override native llama source location.

## Important Boundaries

- Keep `shared/package-store` as the package API source of truth.
- Keep shared domain types in `core/common`.
- Keep file path creation through `core/storage`.
- Do not add feature-to-feature dependencies unless an existing boundary already does it and the impact is documented.
- Do not claim archive-backed maps are complete until renderer and catalog wiring are verified.

## Architecture Risks

| Risk | Evidence | Impact |
|---|---|---|
| Dirty tree | `git status --short` | Unknown verification status |
| Partial archive maps | Archive readers/provider exist; no confirmed renderer/catalog wiring | Feature overclaim risk |
| Large feature screens | Detekt baselines and file sizes | Risky refactors |
| Metadata-only ZIM | `VaultRepository` wording/tests | Chat may not retrieve ZIM article text |
| Release fallback | `core/network/build.gradle.kts` | Fallback build can pass while live endpoint fails |

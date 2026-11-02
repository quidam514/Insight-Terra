# Repository Map

## Top-Level Structure

| Path | Purpose | Key Files | Notes |
|---|---|---|---|
| `app/` | Android application shell, navigation, home, app tests | `MainActivity.kt`, `SurvivalApp.kt`, `app/build.gradle.kts` | Dirty in current tree |
| `core/common/` | Shared domain models and pure helpers | `PackModels.kt`, `OfflineMapPackModels.kt` | Owns common map/archive model types |
| `core/data/` | Room database, DataStore, repositories | `SurvivalDatabase.kt`, `PacksRepository.kt`, `VaultRepository.kt`, `OfflineMapPackInspector.kt` | Dirty in current tree |
| `core/llm/` | Native llama runtime bridge and preflight/smoke services | `NativeLlamaEngine.kt`, `CMakeLists.txt`, `llama_bridge.cpp` | Dirty in current tree; stub fallback file deleted |
| `core/network/` | Retrofit/OkHttp package-store client and embedded fallback catalog | `PackageStoreRepository.kt`, `EmbeddedPackageStoreCatalog.kt`, `build.gradle.kts` | Release URL guard lives here |
| `core/storage/` | App storage paths and device capability helpers | `StorageManager.kt`, `DeviceCapabilityAnalyzer.kt` | Keep file path creation centralized |
| `core/ui/` | Shared Compose components and theme tokens | `TerraVisuals.kt`, `AppTheme.kt` | Use before adding local UI primitives |
| `core/vision/` | Vision analyzer and bundled plant recognition assets | `VisionAnalyzer.kt`, `TflitePlantRecognitionService.kt` | Uses TFLite assets |
| `feature/chat/` | Local assistant chat, sessions, attachments, RAG, plant/location context | `ChatScreen.kt`, `ChatMessageActions.kt`, tests | Large surface; dirty in current tree |
| `feature/maps/` | Offline maps, MapLibre runtime, imports/exports, regional downloads | `MapsScreen.kt`, `MapRenderCoordinator.kt`, `OfflineTileReaders.kt` | Archive rendering partial |
| `feature/meshchat/` | Insight Mesh UI, repositories, BLE/debug/Nostr transports | `HybridMeshTransportManager.kt`, `MeshScreens.kt` | Physical validation still open |
| `feature/onboarding/` | First-run setup and package provisioning | `OnboardingScreen.kt`, `OnboardingPackProvisionWorker.kt` | Dirty in current tree |
| `feature/packs/` | Local packs and Insight Store UI | `PacksScreen.kt` | Large surface |
| `feature/settings/` | Settings, diagnostics, runtime selection, package-store entry | `SettingsScreen.kt`, `SettingsViewModel.kt` | Overlaps package-store concepts |
| `backend/` | Fastify backend with health and versioned package-store routes | `src/app.ts`, `src/server.ts`, `package.json` | Lockfile dirty |
| `Insight Package Store/` | Fastify package-store service | `src/index.ts`, `scripts/verifySources.ts`, `package.json` | Path contains spaces; lockfile dirty |
| `shared/package-store/` | Shared catalog, HTTP handlers, source catalogs, security/path helpers | `service.mts`, `catalog/packManifest.mts` | Package API source of truth |
| `scripts/` | Build, cleanup, Android env, mesh smoke helpers | `setup-android-build-env.sh`, `build-local-install-apk.sh` | Shell-specific |
| `tools/plant_id/` | Developer utility for plant model conversion | Python/tooling files | Runtime does not depend on source references |
| `third_party/llama.cpp-b8565/` | Vendored llama.cpp source | CMake project | Native runtime dependency |
| `.github/` | CI and dependency update config | `workflows/ci.yml`, `dependabot.yml` | CI uses Java 17 and Node 20 |

## Important Configuration Files

| File | Purpose | Notes |
|---|---|---|
| `settings.gradle.kts` | Declares Android modules | Single Gradle root with app/core/feature modules |
| `build.gradle.kts` | Root plugins, detekt config, feature test suite | Defines `testFeatureSuite` |
| `gradle/libs.versions.toml` | Dependency versions | Source for version claims |
| `gradle.properties` | Gradle JVM/Android flags | JVM max heap 4 GB |
| `app/build.gradle.kts` | Android app config, signing, dependencies | Release signing env names live here |
| `core/network/build.gradle.kts` | `PACK_STORE_BASE_URL` and release fallback policy | Release packaging fails without HTTPS URL or explicit fallback |
| `core/llm/src/main/cpp/CMakeLists.txt` | Native bridge source selection | Uses vendored, references, or configured llama source |
| `.github/workflows/ci.yml` | CI build/test/audit commands | Use as command evidence |
| `backend/.env.example` | Backend env variables | No secret values |
| `Insight Package Store/.env.example` | Package Store env variables | No secret values |

## Generated, Temporary, or Ignored Areas

| Path | Reason to Avoid |
|---|---|
| `.git/` | Version-control internals |
| `.gradle/`, `.kotlin/`, `build/` | Generated Gradle/Kotlin/build output |
| `node_modules/`, `dist/` | Node dependencies/build output |
| `.worktrees/` | Local development worktrees, not product source |
| `app/build/`, module `build/` dirs | Generated Android output |
| `local.properties` | Local SDK path; ignored |
| `release.keystore` | Local ignored keystore; do not rely on it for production signing |

## Ownership Map

| Area | What Owns What |
|---|---|
| `app/` | App startup, navigation, shell chrome, Home dashboard, app-level instrumentation |
| `core/common` | Shared models that feature modules may depend on |
| `core/data` | Persistent state, DB schema, repositories, install lifecycle |
| `core/network` | Package-store HTTP, embedded fallback, download verification |
| `feature/*` | User workflows; features should not own shared persistence primitives |
| `shared/package-store` | Node package route and catalog contract |
| `backend` and `Insight Package Store` | Service shells around shared route behavior |

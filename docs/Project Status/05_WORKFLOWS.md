# Workflows

## Workflow: Launch and Startup

### Purpose
Start the Android app, initialize runtime services, and route the user to onboarding or the main shell.

### Trigger
Android launches `MainActivity`.

### Step-by-Step Flow
1. `SurvivalApp.onCreate()` initializes MapLibre.
2. `SurvivalApp.onCreate()` calls `MeshForegroundServiceStarter.startIfAllowed()`.
3. `MainActivity.onCreate()` renders `SurvivalAppRoot`.
4. `MainViewModel` observes preferences, active agent, and map catalog.
5. `SurvivalAppRoot` shows loading until preferences are loaded.
6. If `onboardingComplete` is false, `OnboardingRoute` is shown.
7. If onboarding is complete, Compose Navigation starts at `home`.

### Important Files
| File | Role |
|---|---|
| `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt` | Application initialization |
| `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt` | Main shell and route graph |
| `core/data/src/main/java/.../AppPreferencesRepository.kt` | Preferences source |
| `core/data/src/main/java/.../MapPackLifecycleManager.kt` | Render-ready map state |

### Failure Modes
- Preferences fail or delay loading: startup loading remains.
- Onboarding flag is false: main app is not shown.
- Setup readiness false after onboarding: shell opens but route status shows setup state.

### Verification Method
`./gradlew :app:testDebugUnitTest`

## Workflow: Onboarding Package Provisioning

### Purpose
Collect permissions, choose recommended starter packages, download/install content, and mark setup complete.

### Trigger
First app launch when `onboardingComplete` is false.

### Step-by-Step Flow
1. `OnboardingViewModel` assesses permissions/device capability.
2. Package catalog is requested through `PackageStoreRepository`.
3. User continues with selected package set.
4. `OnboardingPackProvisionWorker` is enqueued.
5. Worker downloads package payloads through network repository.
6. Worker installs through `PacksRepository`.
7. Preferences are seeded and onboarding completes.

### Important Files
| File | Role |
|---|---|
| `feature/onboarding/src/main/java/.../OnboardingViewModel.kt` | Onboarding state/actions |
| `feature/onboarding/src/main/java/.../OnboardingPackProvisionWorker.kt` | Durable setup worker |
| `core/network/src/main/java/.../PackageStoreRepository.kt` | Catalog/download client |
| `core/data/src/main/java/.../PacksRepository.kt` | Package install lifecycle |

### Failure Modes
- Remote catalog unavailable without clear fallback messaging.
- Download/install interruption outside onboarding paths.
- Required model/map missing after onboarding.

### Verification Method
`./gradlew :feature:onboarding:testDebugUnitTest`

## Workflow: Chat Generation

### Purpose
Generate local assistant responses using the active agent, local model, attachments, RAG context, and optional plant/location context.

### Trigger
User sends a message in Chat.

### Step-by-Step Flow
1. Chat screen loads active agent/session.
2. User message and attachments are captured.
3. Model preflight checks the active model path/runtime status.
4. User message is saved.
5. Attachments are copied/processed.
6. `VaultRepository` builds document/package context.
7. Prompt template and agent context are assembled.
8. `NativeLlamaEngine` streams tokens.
9. Assistant message is updated in Room.

### Important Files
| File | Role |
|---|---|
| `feature/chat/src/main/java/.../ChatScreen.kt` | UI and ViewModel surface |
| `feature/chat/src/main/java/.../AgentPromptContextBuilder.kt` | Prompt context |
| `core/llm/src/main/java/.../ModelPreflightService.kt` | Readiness checks |
| `core/llm/src/main/java/.../NativeLlamaEngine.kt` | Native generation |
| `core/data/src/main/java/.../VaultRepository.kt` | RAG context |

### Failure Modes
- Active model missing or runtime unavailable.
- ZIM package only contributes metadata, not article text.
- Large Chat screen makes unrelated refactors risky.

### Verification Method
`./gradlew :feature:chat:testDebugUnitTest :core:llm:testDebugUnitTest`

## Workflow: Maps and Map Packages

### Purpose
Render offline map state, saved places/tracks, generated boundary overlays, and map-to-chat context.

### Trigger
User opens `maps` or `maps/fullscreen`.

### Step-by-Step Flow
1. `MapsScreen` and ViewModel observe location, packs, saved state, and package options.
2. `MapPackLifecycleManager` classifies installed map packs.
3. `OfflineMapPackResolver` converts active pack state into `MapPackRuntime`.
4. `MapRenderCoordinator` renders MapLibre state.
5. Supporting overlays, saved places, tracks, mesh overlays, and navigation previews are layered.
6. User can send map context to Chat.

### Important Files
| File | Role |
|---|---|
| `feature/maps/src/main/java/.../MapsScreen.kt` | Main maps screen/ViewModel |
| `feature/maps/src/main/java/.../MapRenderCoordinator.kt` | MapLibre side effects |
| `feature/maps/src/main/java/.../OfflineMapPackResolver.kt` | Runtime pack conversion |
| `core/data/src/main/java/.../OfflineMapPackInspector.kt` | Validation/classification |
| `feature/maps/src/main/java/.../OfflineTileReaders.kt` | Partial archive tile reader code |

### Failure Modes
- Archive-backed maps are partial and not release-ready until renderer/catalog wiring is confirmed.
- Generated/regional downloads are not fully durable.
- Import errors need stronger taxonomy.

### Verification Method
`./gradlew :feature:maps:testDebugUnitTest :core:data:testDebugUnitTest`

## Workflow: Node Package Catalog APIs

### Purpose
Expose package catalog, map source options, knowledge source options, download URLs, generated overlays, and device capability assessment.

### Trigger
Android client or external caller requests Fastify routes.

### Step-by-Step Flow
1. Backend or Package Store app builder loads env.
2. CORS, security headers, and errors are registered.
3. Shared package catalog routes are registered.
4. Requests execute shared route handlers in `shared/package-store/service.mts`.
5. Direct downloads stream local package assets or return upstream URLs.
6. Generated map overlays are cached and served as GeoJSON.

### Important Files
| File | Role |
|---|---|
| `backend/src/app.ts` | Backend app builder |
| `Insight Package Store/src/index.ts` | Package Store app builder |
| `shared/package-store/service.mts` | Route handlers |
| `shared/package-store/catalog/packManifest.mts` | Catalog manifest |

### Failure Modes
- Production missing `PACK_STORE_PUBLIC_BASE_URL`.
- Shared manifest lacks planned archive basemap packages.
- External source schema changes can break generated catalogs.

### Verification Method
`cd backend && npm run build && npm test`; `cd "Insight Package Store" && npm run build && npm test`

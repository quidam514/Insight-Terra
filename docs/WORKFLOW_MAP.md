# Workflow Map

Audit date: 2026-05-14
Source of truth: Android app code, shared package-store routes, Node service code, tests, and scripts.

Current note: this workflow map describes confirmed runtime flows. Partial offline archive-map code exists in the current tree, but it is not included as a complete workflow until renderer integration and package catalog publication are confirmed.

## Launch And Startup

```mermaid
flowchart TD
    A["User opens Insight Terra"] --> B["Android launches MainActivity"]
    B --> C["SurvivalApp.onCreate()"]
    C --> D["MapLibre initialized"]
    C --> E["MeshForegroundServiceStarter.startIfAllowed()"]
    B --> F["MainActivity.setContent()"]
    F --> G["SurvivalAppRoot observes MainViewModel"]
    G --> H{"Preferences loaded?"}
    H -- "No" --> I["Startup loading surface"]
    H -- "Yes" --> J{"onboardingComplete?"}
    J -- "No" --> K["OnboardingRoute"]
    J -- "Yes" --> L["Main NavHost at home"]
```

Current startup gate in code:

- Preferences must be loaded.
- `onboardingComplete` must be true.

`MainViewModel` also computes setup readiness from active model and render-ready map availability. `SurvivalAppRoot` does not hard-block the main shell on `setupReady`; it keeps the onboarding gate as the entry gate and surfaces setup status through the shell and home recovery UI.

## Onboarding And Provisioning

```mermaid
flowchart TD
    A["Onboarding screen opens"] --> B["Permissions and device capability assessed"]
    B --> C["Package store catalog requested"]
    C --> D{"Catalog available?"}
    D -- "Yes" --> E["Recommended model, vision, and map selections prepared"]
    D -- "No" --> F["Blocking setup error shown"]
    E --> G["User continues"]
    G --> H["WorkManager unique pack provision work enqueued"]
    H --> I["PackageStoreRepository downloads payloads"]
    I --> J["PacksRepository installs packages"]
    J --> K["Default agent, vision, and map preferences seeded"]
    K --> L["onboardingComplete set true"]
    L --> M["Main app shell opens"]
```

Primary files:

- `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`
- `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingViewModel.kt`
- `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingPackProvisionWorker.kt`
- `core/network/src/main/java/com/vasyl/survivalai/core/network/PackageStoreRepository.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/PacksRepository.kt`

## Main Navigation

The main shell is hosted by `MainActivity` and Compose Navigation.

| Route | Current screen | Chrome behavior |
| --- | --- | --- |
| `home` | Home dashboard | Top and bottom bars visible |
| `chat` | Chat assistant | Top and bottom bars visible |
| `meshchat` | Mesh chat root | Top and bottom bars visible |
| `meshchat/nearby` | Nearby mesh peers | Top and bottom bars visible |
| `meshchat/settings` | Mesh settings | Top and bottom bars visible |
| `meshchat/conversation/{conversationId}` | Mesh conversation | Top and bottom bars visible |
| `maps` | Maps screen | Top bar hidden, bottom bar visible |
| `maps/fullscreen` | Fullscreen maps | Top and bottom bars hidden |
| `settings` | Settings | Top and bottom bars visible |
| `settings/package-store` | Package store settings screen | Top and bottom bars visible |
| `packs` | Packs manager | Top and bottom bars visible |
| `insight-store` | Store/discovery surface | Top and bottom bars visible |

Primary files:

- `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`

## Home Dashboard Workflow

```mermaid
flowchart TD
    A["HomeScreen loads"] --> B["HomeViewModel observes app state"]
    B --> C["Battery, storage, GPS, preflight, packs, vault, sessions, saved locations"]
    C --> D["Dashboard cards and quick actions render"]
    D --> E{"User selects action"}
    E --> F["Chat"]
    E --> G["Maps"]
    E --> H["Downloads/Packs"]
    E --> I["My files/Insight Store"]
```

Home does not own the underlying services; it aggregates state from repositories and monitors.

## Chat Workflow

```mermaid
flowchart TD
    A["User opens Chat"] --> B["Active agent/session loaded"]
    B --> C["User enters text and optional image/file/location attachments"]
    C --> D["Model preflight checked"]
    D --> E{"Active model ready?"}
    E -- "No" --> F["Input restored and user-facing error shown"]
    E -- "Yes" --> G["User message saved"]
    G --> H["Attachments processed"]
    H --> I["Vision, plant, file ingestion, and location context prepared when enabled"]
    I --> J["VaultRepository builds RAG context from imported docs and knowledge package metadata"]
    J --> K["Prompt template + agent instructions + context envelope built"]
    K --> L["NativeLlamaEngine streams tokens"]
    L --> M["Assistant message updated in Room"]
    M --> N["Draft and shared context cleared"]
```

Current boundaries:

- Chat persistence: `core:data` chat repositories and Room DAOs.
- Inference: `core:llm`.
- RAG excerpts and uploaded files: `VaultRepository`.
- Location context: provided by `feature:maps`.
- Vision/plant: `core:vision` plus chat orchestration.

Known behavior:

- If model preflight fails, chat blocks generation and restores draft/attachments.
- RAG context uses imported document excerpts and knowledge package metadata; article-level ZIM retrieval is not implemented.
- Native runtime unavailability is surfaced through preflight/smoke checks and generation errors.

## Maps Workflow

```mermaid
flowchart TD
    A["User opens Maps"] --> B["MapsViewModel starts GPS tracking if permitted"]
    B --> C["Map pack lifecycle and resolver determine renderable source"]
    C --> D["MapLibre/offline map UI renders"]
    D --> E{"User action"}
    E --> F["Search/saved places"]
    E --> G["Backtrack/trail recording"]
    E --> H["Import/export places or tracks"]
    E --> I["Regional package download"]
    E --> J["Send map context to chat"]
```

Current data flow:

- Saved locations are persisted through Room.
- Search recents, navigation override, tracks, and backtrack trail are file-backed JSON/CSV under the app maps directory.
- Regional downloads call package-store catalog/options, download selected payloads, then install through `PacksRepository`.
- Map-to-chat context uses `SharedContextAttachmentRepository`.

## Mesh Chat Workflow

```mermaid
flowchart TD
    A["App starts or Mesh screen opens"] --> B["Mesh runtime evaluates permissions and settings"]
    B --> C["HybridMeshTransportManager starts transports"]
    C --> D["Debug local, BLE, and/or Nostr transports become available"]
    D --> E["Repository observes peers, conversations, messages"]
    E --> F{"User sends message"}
    F --> G["Message persisted and queued"]
    G --> H["Transport selected: debug local, BLE, Nostr, or broadcast"]
    H --> I["Receipts/topology/profile/location updates processed"]
```

Current boundaries:

- Persistent mesh state: Room via `core:data`.
- Transport runtime: `feature:meshchat`.
- BLE service: Android Bluetooth/GATT/advertising/scanning.
- Internet relay: Nostr WebSocket relays.
- Emulator path: host debug broker script.

Physical multi-device validation is still tracked as an open release risk in project roadmap docs.

## Package Store And Packs Workflow

```mermaid
flowchart TD
    A["Packs or Insight Store opens"] --> B["PackageStoreRepository loads catalog"]
    B --> C{"Remote package store reachable?"}
    C -- "Yes" --> D["Remote catalog/options used"]
    C -- "No or offline.invalid" --> E["Embedded fallback catalog used"]
    D --> F["User selects pack or generated option"]
    E --> F
    F --> G["Download URL requested or generated"]
    G --> H["Payload downloaded with retry/resume and SHA verification"]
    H --> I["PacksRepository installs into app storage"]
    I --> J["Preferences and lifecycle managers updated"]
```

Backend route flow:

```mermaid
flowchart LR
    A["Android client"] --> B["backend Fastify service"]
    A --> C["Insight Package Store Fastify service"]
    B --> D["shared/package-store/service.mts"]
    C --> D
    D --> E["Shared manifests, generated overlays, source catalogs"]
```

The backend service exposes shared routes at both root and `/api/v1`. The Package Store service exposes unversioned routes.

## Import And Export Workflows

| Area | Current workflow |
| --- | --- |
| Chat export | Chat session support writes export files under `chat_exports` |
| Chat file upload | Files are copied into app uploads storage and text excerpts are ingested when supported |
| Vault documents | PDF/DOCX/TXT/MD imports create document records and excerpts |
| Maps places/tracks | GeoJSON/JSON/GPX/KML/KMZ import and export through `MapsInterchangeRepository` |
| Diagnostics | Settings builds diagnostics export text from app settings, package, runtime, storage, and smoke/preflight state |

Large import paths are functional but need stricter file size and parser guardrails.

## Error And Logging Workflow

| Layer | Current behavior |
| --- | --- |
| Android repositories | Many operations return domain results, but some service paths still throw `error()`/`check()` exceptions that callers catch |
| ViewModels | Most user-facing flows catch failures and update error/message state |
| Package downloads | Retry/resume/SHA verification with cleanup on failure |
| Node services | Fastify error plugin returns normalized `{ "error": { "code", "message" } }` responses |
| CI | Runs unit/lint/build/audit checks |
| Diagnostics | Settings includes runtime/preflight/smoke and app state export helpers |

The main missing pieces are consistent structured error boundaries across all long-running Android operations, durable package/map operation state, and a clear finish-or-de-scope decision for partial archive-backed offline map rendering.

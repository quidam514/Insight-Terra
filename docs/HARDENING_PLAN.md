# Hardening Plan

Audit date: 2026-05-14

Priorities:

- P0: Stabilize current app behavior and release blockers.
- P1: Harden existing modules with clear reliability impact.
- P2: Improve maintainability, diagnostics, and contributor workflow.
- P3: Low-risk polish or cleanup after higher priorities.

## 2026-05-14 New P0 Items

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Dirty-tree reconciliation | Multiple runtime and test areas are modified without a recorded fresh verification pass in this documentation session | `git status --short`, `git diff --stat` | Local model may build plans on uncommitted or partially verified work | Classify each dirty file as intended/preserve/defer, then run focused tests and record results | All modified files from `git status --short` | Medium | P0 |
| Partial archive map pipeline | Archive descriptors/readers exist but renderer/catalog wiring is unconfirmed | `OfflineArchiveTileProvider.kt`, `OfflineTileReaders.kt`, `MapRuntimeModels.kt`, `packManifest.mts` | Offline archive maps may be mistaken for complete | Finish package manifest, Android fallback, inspector, resolver, renderer registration, and tests, or explicitly de-scope | `core/common`, `core/data`, `feature/maps`, `shared/package-store`, `core/network` | High | P0 |

## Startup Reliability

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Startup readiness recovery | Main shell still opens after onboarding even if required assets are missing | `MainViewModel` computes setup readiness from model and map state; shell/home surface setup status | Users can reach chat/maps with missing runtime assets unless they follow recovery actions | Add explicit setup recovery actions for model/map/vision requirements without disrupting the current shell | `MainActivity.kt`, `feature/onboarding/*`, home dashboard tests | Medium | P0 |
| Preference recovery diagnostics | Preferences loading now renders a startup surface | DataStore IO failures fall back to defaults without a dedicated diagnostics event | Corrupt preference recovery can be hard to diagnose | Add preference corruption diagnostics and retry/export context | `DataStoreAppPreferencesRepository.kt`, settings diagnostics | Medium | P1 |
| First-run catalog failure | Onboarding blocks when catalog fetch fails | `OnboardingViewModel` sets blocking error and defers model/vision/map selections | Offline first-run has poor recovery unless embedded path is available and clear | Ensure embedded fallback path is always visible and distinguish remote failure from no packages | `OnboardingViewModel.kt`, `PackageStoreRepository.kt`, onboarding UI tests | Medium | P0 |

## Build And Release Reliability

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Build guide maintenance | `BUILD.md` now exists | Build commands can drift as CI/scripts change | Contributors can follow stale commands if docs are not kept current | Keep `BUILD.md` aligned with CI and release scripts during build changes | `BUILD.md`, `README.md`, `RELEASE.md` | Low | P2 |
| Live release validation | Release can be built with embedded fallback when explicitly allowed | `core/network/build.gradle.kts`, CI uses `-PallowEmbeddedPackStoreReleaseFallback=true`; live job is conditional | A release candidate may pass fallback build but fail live package-store assumptions | Make release checklist require one live package-store assemble/lint/smoke run | `RELEASE.md`, `.github/workflows/ci.yml`, release scripts | Medium | P0 |
| Dependency update follow-through | Dependabot now covers Gradle, backend npm, and Package Store npm | `.github/dependabot.yml` has all three ecosystems | Dependency PRs still need CI and audit review | Monitor dependency PRs and keep audit thresholds aligned with CI | `.github/dependabot.yml`, `.github/workflows/ci.yml` | Low | P2 |
| Path-with-spaces service | Package Store directory has spaces | NPM start quotes dist path; scripts must keep quoting | Tooling/scripts can break if paths are not quoted | Add script smoke check and avoid unquoted shell paths | `Insight Package Store/package.json`, release docs/scripts | Low | P2 |

## Error Handling

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Mixed exception/result patterns | Some repositories throw with `error()`/`check()` while ViewModels catch broadly | Imports, package installs, map parsing, and service helpers contain throwing paths | Inconsistent UI errors and harder tests | Introduce typed failure results for long operations and normalize at repository boundaries | `PacksRepository.kt`, `MapsInterchangeRepository.kt`, `VaultRepository.kt`, feature ViewModels | Medium | P1 |
| Import failure detail | Oversized maps/vault imports now fail early | Corrupt/unsupported/parse-failed errors are still not consistently typed | Users may see vague failure messages for non-size failures | Add import error categories: unsupported, corrupt, parse failed, storage failed | `MapsInterchangeRepository.kt`, `VaultRepository.kt`, maps/chat/settings UI | Medium | P1 |
| Package install rollback | Complex install flows touch files, DB, preferences, and lifecycle managers | `PacksRepository` installs/removes multiple package types and invokes lifecycle callbacks | Partial installs can leave inconsistent state | Add staged install records, atomic finalization, and cleanup verification tests | `PacksRepository.kt`, Room pack entities/DAO, map lifecycle tests | High | P0 |

## Logging And Diagnostics

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Diagnostics are settings-centered | Settings builds export text, but startup/download/import failures are not all captured | `SettingsViewModel` diagnostics export logic exists | Harder field debugging after failures | Add structured diagnostic events for startup, package operations, imports, mesh transport state | `SettingsViewModel.kt`, core data diagnostics model, repositories | Medium | P1 |
| Mesh transport visibility | Multiple transports can fail independently | Hybrid transport, BLE, debug local, and Nostr managers each maintain availability | User may not know whether BLE, relay, or permissions caused failure | Surface active transport, last failure, and permission state in mesh settings/diagnostics | `feature/meshchat/*`, settings diagnostics | Medium | P1 |
| Native runtime evidence | Runtime tests exist but release evidence is not recorded | `RuntimePreflightTest`, roadmap blocker | Hard to prove device readiness | Add release smoke output capture template and archive location | `RELEASE.md`, `scripts/`, docs QA checklist | Low | P0 |

## Data Validation

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Import parser resilience | Map/vault import paths now use bounded reads | Parsers still process accepted files in memory | Large but under-limit files can still be slow | Add parser timeouts/streaming where practical and typed parse failures | `MapsInterchangeRepository.kt`, `VaultRepository.kt`, UI import launchers | Medium | P1 |
| Package hash coverage | Some manifest entries have empty top-level SHA values | Shared `packManifest.mts` includes entries with empty `sha256` | Release-critical downloads may rely on weaker validation | Require SHA for release direct packages or enforce part-level verification explicitly | `shared/package-store/catalog/packManifest.mts`, package verifier tests | Medium | P1 |
| Preference/data corruption | DataStore catches IO and emits defaults; map file stores may corrupt | Preferences and maps file-backed state | Silent reset or feature breakage | Add corruption markers, backup/restore for map files, and user-visible recovery | `DataStoreAppPreferencesRepository.kt`, `MapsRepository.kt` | Medium | P1 |

## API And Service Boundaries

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Embedded catalog drift | Android fallback catalog duplicates shared Node manifest | `embeddedCatalogParity.test.ts` now guards shared fields and caught/fixed one drift | Manual duplication can still be tedious | Generate Android embedded catalog from shared manifest if catalog growth makes parity tests insufficient | `core/network/*`, `shared/package-store/catalog/*`, CI scripts | Medium | P2 |
| Cross-feature location dependency | Chat depends on maps feature for location context provider | `feature:chat` build depends on `feature:maps` | Feature coupling and harder isolated tests | Move interface to core/common or core/data and bind maps implementation separately | `feature/chat/build.gradle.kts`, `feature/maps/*`, new/shared interface location | Medium | P1 |
| Capability endpoint ambiguity | Backend route and Retrofit method exist but app uses local analyzer | `/device/capability`, `PackService.submitCapability`, Android analyzer | Unused backend API and possible privacy confusion | Decide whether to wire explicit opt-in telemetry or de-scope endpoint from app docs | `shared/package-store/service.mts`, `core/network`, onboarding/packs docs | Low | P2 |

## UI State Handling

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Very large screens/ViewModels | Main features contain multi-thousand-line files | `MapsScreen.kt`, `PacksScreen.kt`, `ChatScreen.kt`, `HomeScreen.kt`, `SettingsViewModel.kt` suppressions | Hard to review, test, and safely extend | Extract reducers/coordinators/components around existing behavior | Feature screen/ViewModel files and tests | High | P1 |
| Store state ownership | Packs and settings both expose package-store concepts | `feature:packs` plus `feature:settings/PackageStoreScreen.kt` | Duplicate UX/state paths | Make one owner for package management and make other surfaces navigate/delegate | `feature/packs/*`, `feature/settings/*`, `MainActivity.kt` | Medium | P1 |
| Long operation progress | Some progress is screen-local | Store/regional downloads are ViewModel-driven | Progress can vanish on process death or navigation | Persist operation state and surface resumable jobs | `feature/packs`, `feature/maps`, `core/data`, WorkManager workers | High | P0 |

## Background Task Handling

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Downloads outside onboarding are not durable | Onboarding uses WorkManager; store/settings flows use repository calls from ViewModels | `OnboardingPackProvisionWorker`; packs/settings ViewModels | Interrupted package installs and lost status | Create shared package operation worker used by onboarding, packs, maps, and settings | `feature/onboarding`, `feature/packs`, `feature/maps`, `core/network`, `core/data` | High | P0 |
| Mesh foreground lifecycle complexity | App starts service if allowed; permissions/settings affect transports | `SurvivalApp`, `MeshForegroundServiceStarter`, transport managers | Field reliability depends on lifecycle edge cases | Add lifecycle tests and explicit restart/retry controls | `feature/meshchat/*`, app startup tests | Medium | P1 |

## Dependency Management

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Dependency update follow-through | Dependabot includes `/backend`, `/Insight Package Store`, and Gradle | `.github/dependabot.yml` | PRs can still be ignored or fail audits late | Keep dependency PRs reviewed and CI/audit thresholds consistent | `.github/dependabot.yml`, `.github/workflows/ci.yml` | Low | P2 |
| Native dependency provenance | Vendored llama.cpp source is active | `third_party/llama.cpp-b8565`, CMake fallback logic | Security and reproducibility require known source version | Document update process and checksum/source provenance | `third_party` notes, `BUILD.md`, release docs | Medium | P2 |
| External source schema drift | HF, geoBoundaries, Wikimedia pages can change | Network/shared catalog clients | Runtime breakages outside app releases | Add mocked schema tests and graceful fallback messages | `shared/package-store` tests, `core/network` tests | Medium | P1 |

## Test Coverage

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Migration execution coverage | Schemas 7-12 now have registry-step coverage | Full Room migration execution fixtures are not present | Upgrade SQL can still break despite registered steps | Add Room migration execution tests with historical DB fixtures when test infrastructure is available | `core/data/src/test` or Android migration fixtures | Medium | P1 |
| Full package install regression | Unit tests exist, but end-to-end package install is release blocker | `PackageProvisioningFlowTest`, `RealPackageDownloadDeviceTest`, roadmap | Broken package install blocks app value | Add repeatable emulator/local fixture test and separate real-download smoke | `app/src/androidTest`, `core/network` fixtures | Medium | P0 |
| Mesh physical smoke | Unit tests and emulator script exist | Roadmap still calls out physical validation | BLE field behavior unproven | Add two-device smoke checklist/script output capture | `scripts/`, `docs`, mesh tests | Medium | P0 |
| Import failure breadth | Oversized maps/vault tests exist | Corrupt and unsupported import UI behavior still needs coverage | Non-size failures can regress | Add corrupt/unsupported import tests at repository and ViewModel boundaries | `feature/maps` tests, `core/data` vault tests | Medium | P1 |

## Performance

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Import parsing can be memory-heavy | Accepted maps/vault files are still parsed in memory after bounded reads | Maps/vault repositories | Under-limit files can still be expensive | Stream where feasible and move long parsing to durable/background work | `MapsInterchangeRepository.kt`, `VaultRepository.kt` | Medium | P1 |
| Compose recomposition risk in large screens | Large stateful screens aggregate many flows | Chat/maps/packs/home/settings screens | UI jank and hard-to-profile updates | Split state and use stable UI models/components | Feature screen files | High | P2 |
| Native inference contention | Engine serializes generation with mutex | `NativeLlamaEngine` | Long-running generation blocks another request | Keep explicit busy status/cancel and test concurrency behavior | `NativeLlamaEngine.kt`, chat UI | Low | P2 |

## Security And Secrets

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Local keystore present | `release.keystore` exists locally but is ignored and untracked | `.gitignore`, git check | Accidental misuse or confusion | Keep ignored; document env-based production signing only | `RELEASE.md`, `BUILD.md` | Low | P1 |
| Optional remote tokens | HF auth token param exists | `HuggingFaceApiService` | Token handling unclear if UI is added later | Use DataStore/keystore-backed secret handling before exposing token UI | `core/network`, settings | Medium | P2 |
| Backend rate limits | Shared service mutation route has basic in-memory limiter | `shared/package-store/service.mts` | Multi-instance production rate limiting is weak | Use external/shared rate limit store if deployed beyond single instance | backend/package-store deployment config | Medium | P3 |

## File And Resource Paths

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Package Store path contains spaces | Directory name `Insight Package Store` | npm start quotes path | Fragile custom scripts | Keep quotes and add path-with-spaces checks in scripts | package-store scripts/docs | Low | P2 |
| Native source fallback paths | CMake checks explicit, vendored, and reference directories | `core/llm/src/main/cpp/CMakeLists.txt` | Builds may silently use stub if source missing | Fail release build if native runtime is stub unless explicitly allowed | CMake/Gradle config, runtime tests | Medium | P0 |
| Generated overlay cache | Shared service writes generated overlays under package store packages | `mapOverlayCatalog.mts` | Cache permissions/path issues can break map options | Add startup/cache write smoke in Node tests | `shared/package-store` tests | Low | P2 |

## Cross-Platform Issues

| Item | Problem | Evidence from repo | Impact | Recommended fix | Files likely involved | Difficulty | Priority |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Mixed shell scripts | Bash scripts plus PowerShell smoke script | `scripts/*.sh`, `scripts/*.ps1` | Windows contributors need clear shell guidance | Document Windows/WSL/Git Bash expectations | `BUILD.md`, script comments | Low | P2 |
| Devcontainer naming drift | Devcontainer still uses `survival-ai` naming and Package Store Dockerfile | `.devcontainer/devcontainer.json` | Confusing onboarding for contributors | Update names/docs only after verifying devcontainer use | `.devcontainer/devcontainer.json`, build docs | Low | P3 |

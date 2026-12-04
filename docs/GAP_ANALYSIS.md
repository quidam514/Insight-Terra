# Gap Analysis

Audit date: 2026-05-14

This analysis compares the current codebase, existing docs, tests, scripts, and build files. Code is treated as source of truth.

## 2026-05-14 Gate Update

The existing Markdown gate refreshed this file before any new Markdown files were created. New high-priority gaps discovered in this pass:

| Gap | Evidence | Current impact | Recommended action |
| --- | --- | --- | --- |
| Dirty working tree blocks clean status claims | `git status --short` lists 24 modified/deleted paths across Android, maps, LLM, Node lockfiles, and tests | Build/test status cannot be honestly called clean until the dirty tree is verified | Run targeted verification, preserve user changes, and record intent for each modified area |
| Offline archive map rendering is wired; device validation outstanding | `OfflineMapPackInspector` now emits `archivePath`/`archiveTileTemplate` for MBTiles/PMTiles, `MapRenderCoordinator` registers/clears `OfflineArchiveTileProvider`, and MapLibre HTTP is routed through the archive client; unit tests cover inspector/provider/reload keys; no physical-device run and no `maps-basemap-ontario-*` manifest entries yet | Archive basemaps are test-verified but not field-proven | Record an on-device offline archive render run and publish basemap manifest entries |
| Full repo size pre-flight command timed out | PowerShell recursive size scan timed out after 120 seconds | Raw repo-size evidence is incomplete | Use Git/`rg --files` inventory for future audits or run a bounded size command outside the critical path |

## Documented But Not Implemented Or Not Fully Wired

| Gap | Evidence | Current impact | Recommended action |
| --- | --- | --- | --- |
| Release smoke evidence is still not recorded | `BUILD.md` and `RELEASE.md` now contain verified command paths, but no captured real-device release run is checked in | Release operators have commands but not a completed release evidence bundle | Capture runtime, package download, mesh, and live package-store smoke output before release |
| Main shell readiness is model/map aware but non-blocking | `FRONTEND.md` describes setup readiness including active chat model and render-ready map; `MainViewModel` computes readiness from both; `SurvivalAppRoot` still uses onboarding as the entry gate | Users can enter the app with missing runtime assets, but the shell/home surfaces setup status | Continue improving recovery actions rather than adding a disruptive hard gate |
| Article-level ZIM retrieval is not implemented | `VaultRepository` explicitly notes article-level retrieval/vector search is not implemented; current RAG uses document excerpts and package metadata | Users may expect installed ZIM package contents to be searched when only metadata is available | Keep docs precise; plan ZIM index/extraction only as a future extension |
| Physical Insight Mesh validation is still open | `ROADMAP.md` lists physical multi-device validation; code has BLE/debug/Nostr transports and emulator script | Mesh implementation may pass tests but fail in field conditions | Run and record physical two-device smoke tests before release |
| Real-device GGUF package/runtime validation is not recorded as complete | `RuntimePreflightTest` and `RealPackageDownloadDeviceTest` exist; roadmap still lists real-device validation | Local inference can regress on device ABI/runtime/download conditions | Add release gate with captured test output on target devices |

## Implemented But Under-Documented

| Feature | Evidence | Risk | Recommended action |
| --- | --- | --- | --- |
| Nostr-backed mesh transport | `NostrRelayManager`, `NostrInternetTransportManager`, Nostr tests | Users/developers may not understand offline-vs-internet relay behavior | Document as optional internet bridge, separate from offline BLE/debug mesh |
| Generated map overlays from geoBoundaries | `shared/package-store/catalog/mapOverlayCatalog.mts`, route `/generated-map-overlays/:optionId`, regional downloader code | Hard to troubleshoot generated map downloads | Add verified operational notes to build/release docs |
| Plant asset installation and diagnostics | `PlantIdAssetManager`, settings diagnostics, chat plant cards | Feature can look like simple image heuristic when TFLite assets are active | Document runtime asset lifecycle and recovery behavior |
| Debug emulator mesh broker | `scripts/insight-mesh-debug-broker.py`, PowerShell smoke script | Useful QA path may be missed | Add to QA checklist with cleanup instructions and expected messages |
| Release guard for package-store base URL | `core/network/build.gradle.kts` release validation and `BUILD.md` release commands | Release builds still need a real endpoint smoke run before production | Capture one live endpoint assemble/lint run in release evidence |

## UI Elements Or Routes With Weak Backing

| Area | Evidence | Current weakness | Recommended action |
| --- | --- | --- | --- |
| Main app readiness | `MainViewModel.setupReady`; shell/home surfaces setup state | Readiness does not yet provide one-click repair for each missing requirement | Add explicit recovery actions for missing model/map/vision assets |
| Package downloads from store screens | ViewModel-driven downloads in `feature:packs` and settings package-store flows | Downloads may be interrupted by process death and lose UI state | Move long downloads/installs to durable WorkManager jobs with persisted progress |
| HF auth/search | Optional auth token support in network client but no clear settings/auth UI path from audit | Private/gated model support may be inconsistent | Decide public-only vs user token support; wire and test one path |
| Generated map jobs | Regional catalog and generated overlay download logic exists | Job history and failure recovery are likely screen-state bound | Persist generated download jobs and provide retry/resume status |

## Backend Logic Not Exposed In App

| Backend capability | Evidence | Current status | Recommended action |
| --- | --- | --- | --- |
| `/device/capability` endpoint | Shared service route and Retrofit `submitCapability`; Android local analyzer used elsewhere | Endpoint is tested but not used by app code found in audit | Either intentionally wire capability submission with privacy controls or remove from documented workflow |
| Versioned `/api/v1` backend routes | Backend exposes root and `/api/v1`; Android package-store client points to one base URL contract | Useful for external clients, not surfaced in Android app | Keep backend docs clear that Android does not require both route styles |

## Duplicated Logic

| Duplicate area | Evidence | Risk | Recommended action |
| --- | --- | --- | --- |
| Package manifests | `shared/package-store/catalog/packManifest.mts` and Android `EmbeddedPackageStoreCatalog.kt` remain separate source files | Offline fallback drift is now guarded by `embeddedCatalogParity.test.ts`, but the catalog is still manually duplicated | Prefer generation from shared manifest in a future pass if catalog size grows |
| Store UI responsibilities | `feature:packs/PacksScreen.kt` and `feature:settings/PackageStoreScreen.kt` | Repeated concepts and unclear user path | Keep `feature:packs` as package/store owner; make settings link into it or share one state/service layer |
| Device capability analysis | Android `DeviceCapabilityAnalyzer` and backend `/device/capability` compatibility route | Divergent recommendation behavior | Use one canonical compatibility contract or mark backend route as external helper only |
| Map package lifecycle awareness | Map lifecycle/resolver, packs repo, regional downloader, settings selection | State can become inconsistent after failed install/remove | Centralize package lifecycle state transitions and test rollback paths |

## Dead, Legacy, Or Local-Only Files

| Path | Classification | Evidence | Recommendation |
| --- | --- | --- | --- |
| `.worktrees/` | Local dev artifact | Git worktree list shows parallel branches; directory ignored | Exclude from product docs and audits except when checking branch history |
| `backend/dist/`, `Insight Package Store/dist/` | Generated artifacts | Build outputs present locally and ignored | Clean before release archives; do not edit manually |
| `backend/node_modules/`, `Insight Package Store/node_modules/` | Generated dependencies | Local installs present and ignored | Use `npm ci` in CI/release |
| `.gradle/`, module `build/` dirs | Generated artifacts | Local Gradle outputs | Use existing clean script when needed |
| `release.keystore` | Local ignored secret-like file | Present locally; ignored by `.gitignore`; not tracked by git | Keep untracked, avoid referencing as canonical production key |
| `tools/plant_id/` external reference path | Developer utility with missing external source folder | Tool docs reference `References/PlantRecog-2.0.0`, not present | Document prerequisites if tool is needed again |

No current production source file with material `TODO`/`FIXME` markers was found during the audit.

## Risky Dependencies And External Assumptions

| Area | Risk | Evidence | Recommended action |
| --- | --- | --- | --- |
| Native llama runtime | Build/runtime depends on vendored or reference llama.cpp source and device ABI behavior | CMake has real-source and stub branches; vendored `third_party/llama.cpp-b8565` exists | Keep real-runtime instrumentation tests as release gate |
| External catalogs | HF, geoBoundaries, Wikimedia/Kiwix pages can change schemas, rate limits, URLs | Network clients parse external API/HTML responses | Mock contract tests plus fallback behavior and clear UI error states |
| Public Nostr relays | Availability and moderation vary | Default relay list is hardcoded | Allow user settings/retry diagnostics and avoid treating relay availability as guaranteed |
| Package hashes | Some shared manifest entries have empty top-level SHA values | `packManifest.mts` has direct packages with empty `sha256` | Require hashes for release-critical direct artifacts or enforce part-level hashes only where explicitly supported |
| Dependency update coverage | Dependabot covers Gradle, backend npm, and Package Store npm | `.github/dependabot.yml` has entries for `/`, `/backend`, and `/Insight Package Store` | Monitor generated PRs and keep audit thresholds aligned with CI |

## Missing Error Handling Or Validation

| Area | Evidence | Impact | Recommended action |
| --- | --- | --- | --- |
| Large map/vault imports | Maps and vault imports now have bounded reads and oversized-input tests | Full typed import error taxonomy is still incomplete | Add typed unsupported/corrupt/parse-failed errors at ViewModel boundaries |
| Repository exceptions | Many paths use Kotlin `error()`/`check()` and rely on callers catching exceptions | Inconsistent user-facing error behavior | Normalize long-running service results into sealed result types at boundaries |
| File corruption recovery | Maps repository uses file-backed JSON/CSV state | Corrupt state files can break feature flows | Add fallback/backup handling and corruption tests |
| Process death during downloads | Onboarding uses WorkManager, but store/settings downloads are ViewModel-bound | Interrupted installs or lost progress | Use WorkManager for all long package operations |
| Startup loading recovery | `SurvivalAppRoot` now renders a loading surface while preferences load | Corrupt preference recovery still depends on repository default behavior and diagnostics are limited | Add explicit preference corruption diagnostics/retry path |

## Missing Tests

| Test gap | Existing evidence | Recommended test |
| --- | --- | --- |
| Startup readiness recovery | Navigation chrome/readiness tests exist; repair actions need more coverage | Unit test for model/map readiness and startup recovery actions after onboarding |
| Database migrations | Schemas 7-12 exist and migration registry coverage now checks every checked-in step | Full Room migration execution test with historical DB fixtures |
| Embedded vs shared catalog parity | Android and Node manifests duplicated, with Node parity test coverage | Optional generation step from shared manifest if manual duplication becomes noisy |
| Store download process death | Download code has retry/resume; UI jobs are ViewModel-bound | WorkManager continuation/interruption test |
| Large import failure behavior | Maps/vault oversized-input tests exist | Add corrupt and unsupported import UI-boundary tests |
| Physical mesh | Unit/emulator tools exist | Manual or automated two-device smoke with captured logs |
| Release build with live package store | CI has conditional live release job | Scheduled or release-branch smoke using real `RELEASE_PACK_STORE_BASE_URL` |

## Offline And User Feedback Gaps

| Area | Current behavior | Gap | Recommended action |
| --- | --- | --- | --- |
| Offline package store | Embedded fallback exists when remote unavailable | Users need clear distinction between embedded fallback and live catalog | Keep `sourceStatus` visible and actionable in store UI |
| Chat without model | Preflight blocks generation | Main shell can still open after onboarding flag | Add recovery CTA to install/select model |
| Maps without render-ready map | Map lifecycle/resolver exists and app setup status detects missing render-ready maps | Recovery still depends on user navigating to the right place | Add direct map repair action to package install path |
| Long downloads/imports | Progress exists in some flows | State may disappear if screen/process dies | Persist progress and show resumable jobs |
| Mesh transport availability | Transport availability exists | Multiple transport modes can confuse users | Surface active transport and permission/relay failures concisely |

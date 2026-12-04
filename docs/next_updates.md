# Next Updates

## Purpose
This file is the detailed execution roadmap for the next development and documentation updates.

## Generation Context
| Field | Value |
|---|---|
| Generated On | 2026-05-14 |
| Branch | `main` |
| Commit | `ee52fc7` |
| Working Tree | Dirty |
| Documentation Gate | Existing root and docs Markdown updated before this file: Yes |

## Existing Markdown Updated Before New Files
| File | Action Taken | Important Corrections | Remaining Issue |
|---|---|---|---|
| `README.md` | Updated | Added current dirty-tree status, handoff links, release validation command, and `third_party/llama.cpp-b8565` layout note | None |
| `ARCHITECTURE.md` | Updated | Added setup readiness, native runtime fallback, partial archive-map architecture note | Archive maps remain partial |
| `BACKEND.md` | Updated | Added current Node contract status, path-safety hardening, and package manifest gap | No production deployment manifest |
| `BUILD.md` | Updated | Added current status, map archive-reader focused test, and verification limitation | Full baseline still needs rerun |
| `CONTRIBUTING.md` | Updated | Added dirty-tree review rule and release evidence reminder | None |
| `design.md` | Updated | Added current handoff pointers and archive-map completion boundary | Archive map completion remains open |
| `FRONTEND.md` | Updated | Clarified onboarding gate, setup readiness surfacing, and UI risk notes | Large Compose surfaces remain |
| `PRIVACY.md` | Updated | Added device capability endpoint privacy note | Device-level traffic evidence missing |
| `RELEASE.md` | Updated | Added current release blockers and required evidence list | Release smoke evidence missing |
| `ROADMAP.md` | Updated | Added dirty-tree reconciliation and offline archive-map finish/de-scope blockers | Release blockers remain open |
| `docs/CURRENT_STATE.md` | Updated | Updated date, commit, dirty-tree state, versions, and archive-map partial status | Verification still pending |
| `docs/FEATURE_ROADMAP.md` | Updated | Added dirty-tree reconciliation and archive-map completion/de-scope work | Still value-oriented, not canonical task tracker |
| `docs/GAP_ANALYSIS.md` | Updated | Added dirty-tree, archive-map partial, and repo-size scan gaps | Existing lower-priority gaps remain |
| `docs/HARDENING_PLAN.md` | Updated | Added P0 dirty-tree and archive-map hardening items | Existing P1/P2 hardening remains |
| `docs/MODULE_INVENTORY.md` | Updated | Added corrections for maps archive, shared catalog, and LLM fallback naming | Module guide package still needed |
| `docs/NEXT_STEPS.md` | Updated | Marked as historical short list and added Pass 0 reconciliation | Superseded by this file for execution |
| `docs/WORKFLOW_MAP.md` | Updated | Clarified confirmed workflows vs partial archive-map code | Archive maps excluded from confirmed flow |
| `docs/offline/OFFLINE_CONTRACT.md` | Updated | Clarified MBTiles/PMTiles are outside required offline contract until wired | Airplane-mode smoke evidence missing |
| `docs/superpowers/plans/2026-04-24-onboarding-ui-audit-fixes.md` | Updated | Added historical/current status notice | Historical plan only |
| `docs/superpowers/plans/2026-04-25-insight-mesh-completion.md` | Updated | Added historical notice and physical validation reminder | Physical multi-device smoke remains |
| `docs/superpowers/plans/2026-04-25-maps-hardening-basemaps.md` | Updated | Added note that archive reader/provider code partially supersedes older future-work statement | Renderer/catalog archive work unconfirmed |
| `docs/superpowers/plans/2026-04-25-maps-module-complete-offline.md` | Updated | Added historical partial-status notice | Do not execute directly |
| `docs/superpowers/plans/2026-04-25-zim-rag-metadata-ingestion.md` | Updated | Added metadata-only status notice | Article extraction remains absent |
| `docs/superpowers/plans/2026-04-26-maps-complete-offline-rendering.md` | Updated | Added current partial archive-map implementation notice | Plan remains incomplete |
| `docs/superpowers/plans/2026-04-28-home-onboarding-refresh.md` | Updated | Added historical UI-plan notice | Current source must be checked first |
| `docs/superpowers/specs/2026-04-25-insight-mesh-completion-design.md` | Updated | Added current status notice | Physical validation remains |
| `docs/superpowers/specs/2026-04-25-maps-hardening-basemaps-design.md` | Updated | Added current status notice | Predates archive reader/provider work |
| `docs/superpowers/specs/2026-04-25-maps-module-complete-offline-design.md` | Updated | Added current status notice | Partly superseded |
| `docs/superpowers/specs/2026-04-25-zim-rag-metadata-ingestion-design.md` | Updated | Added current metadata-only status notice | No article search pipeline |
| `docs/superpowers/specs/2026-04-26-maps-complete-offline-rendering-design.md` | Updated | Added current partial implementation notice | Intended complete state is not confirmed |

## Current Project Status Summary
Insight Terra is an offline-first Android app with a Kotlin/Compose shell, Room/DataStore persistence, local llama.cpp runtime integration, MapLibre maps, BLE/debug/Nostr mesh messaging, local vision support, package management, and two Fastify Node services sharing `shared/package-store`. Evidence comes from `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`, `core/*`, `feature/*`, `backend/package.json`, `Insight Package Store/package.json`, `.github/workflows/ci.yml`, and current docs.

The repository is not clean. `git status --short` reports dirty Android, maps, LLM, data, network, onboarding, chat, test, and Node lockfile changes. Backend `npm test` passed 22/22 and Package Store `npm test` passed 26/26 on 2026-05-14 after this handoff package was created. The most important active uncertainty is partial offline archive-map work: archive metadata fields and tile readers exist, but renderer registration and package-store basemap publication are not confirmed by source scan. Release readiness is also blocked by missing real-device GGUF, package install, physical mesh, live release endpoint, and privacy traffic evidence.

## Identified Risks, Errors, Gaps, and Technical Debt
| ID | Area | Type | Severity | Evidence | Why It Matters |
|---|---|---|---|---|---|
| GAP-001 | Working tree | Risk | High | `git status --short` lists 24 modified/deleted code and lockfile paths before docs edits | No build/test/status claim is reliable until the dirty tree is classified and verified |
| GAP-002 | Maps archive rendering | Wired, needs device validation | High | Inspector emits archive descriptors, `MapRenderCoordinator` registers/clears `OfflineArchiveTileProvider`, MapLibre HTTP uses the archive-aware client; unit-tested; no on-device run and no `maps-basemap-ontario-*` manifest entries | Archive rendering is code-complete but unproven on hardware |
| GAP-003 | Package operations | Risk | High | Existing docs and code show onboarding uses WorkManager, while store/settings/maps downloads are still broader UI/repository operations | Interrupted downloads can leave unclear state or lost progress |
| GAP-004 | Release evidence | Gap | High | `ROADMAP.md`, `RELEASE.md`, `RuntimePreflightTest`, `RealPackageDownloadDeviceTest` | Release confidence needs physical/runtime evidence, not only compile/unit tests |
| GAP-005 | Mesh field validation | Gap | High | `feature/meshchat` has unit tests and transports, but roadmap still requires physical multi-device validation | BLE/service lifecycle cannot be proven by JVM tests alone |
| GAP-006 | ZIM retrieval | Partial feature | Medium | `VaultRepository` metadata wording and ZIM validation tests; no ZIM article extraction/index/search pipeline | Chat may only know installed source metadata, not article content |
| GAP-007 | Large feature surfaces | Debt | Medium | Detekt baselines and source files for `ChatScreen.kt`, `MapsScreen.kt`, `PacksScreen.kt`, settings | Risky to extend without focused extraction and tests |
| GAP-008 | Docs drift prevention | Debt | Medium | Historical superpowers plans had stale unchecked work and older status dates | Weak model may execute outdated plan steps unless docs are explicit |
| GAP-009 | Repo-size scan | Inspection failure | Low | Recursive PowerShell size scan timed out after 120 seconds | Audit evidence should use bounded inventory commands |
| GAP-010 | Production Node deployment | Unclear | Medium | Node package scripts and Dockerfiles exist; no checked-in production deployment manifest found | Operational release path remains environment-specific |

## Update Scope Boundaries
### In Scope
- Classify and verify the dirty working tree without reverting user work.
- Finish or explicitly de-scope partial offline archive-map rendering.
- Stabilize durable package operations and release evidence.
- Keep documentation current with each behavioral or verification change.
- Add targeted tests around changed modules before broad refactors.

### Out of Scope
- New unrelated product modules.
- Replacing Room, DataStore, Compose, MapLibre, Fastify, or llama.cpp.
- Removing working routes, package flows, maps features, chat behavior, mesh transports, or settings surfaces.
- Shipping a release based only on embedded package-store fallback.
- Claiming ZIM article retrieval before code extracts and searches articles.

## Prioritized Update Plan

### Priority 0 - Stabilize and Unblock
| Task ID | Task | Evidence | Files / Areas | Risk Reduced | Verification | Done Criteria |
|---|---|---|---|---|---|---|
| TASK-001 | Reconcile dirty working tree and record intent per dirty file | `git status --short`, `git diff --stat` | Modified app/core/feature/backend/package-store files | Prevents accidental overwrite or false status claims | `git status --short`; `git diff --check` | Every dirty path is classified and verification results are recorded |
| TASK-002 | Run focused verification for dirty Android modules | Dirty app/core/feature Kotlin changes | `app`, `core:data`, `core:llm`, `core:network`, `feature:maps`, `feature:onboarding`, `feature:chat` | Confirms current code compiles/tests after in-progress edits | `./gradlew :app:testDebugUnitTest :core:data:testDebugUnitTest :core:llm:testDebugUnitTest :core:network:testDebugUnitTest :feature:maps:testDebugUnitTest :feature:onboarding:testDebugUnitTest :feature:chat:testDebugUnitTest` | All targeted tasks pass or failures are logged with exact output |
| TASK-003 | Preserve Node service verification after package-lock changes | Dirty `backend/package-lock.json`, `Insight Package Store/package-lock.json`; both Node test suites passed on 2026-05-14 | `backend`, `Insight Package Store`, `shared/package-store` | Prevents stale status if Node files change again | Rerun `npm test` in both Node roots after further Node edits | Latest Node verification result is recorded in `09_CURRENT_STATUS.md` and session notes |
| TASK-004 | Decide partial archive-map status | Archive code exists but manifest/renderer wiring unconfirmed | `core/common`, `core/data`, `feature/maps`, `core/network`, `shared/package-store` | Prevents false offline-map claims | `rg -n "OfflineArchiveTileProvider|setOkHttpClient|maps-basemap" feature/maps shared core` plus focused tests | Status is either completed with tests or explicitly de-scoped in docs |
| TASK-005 | Record release evidence requirements in session log | Release docs and roadmap blockers | `RELEASE.md`, `docs/Project Status/audit-notes/session_log.md` | Keeps release blockers visible | Documentation review plus real-device commands when devices exist | Evidence table exists; missing evidence is tracked as blocker |

### Priority 1 - Complete Existing Partial Work
| Task ID | Task | Current State | Missing Work | Files / Areas | Verification | Done Criteria |
|---|---|---|---|---|---|---|
| TASK-006 | Complete or de-scope archive-backed maps | Metadata/readers/provider exist; renderer/catalog wiring unconfirmed | Package entries, Android fallback parity, inspector behavior, renderer registration, tests, docs | `feature/maps`, `core/common`, `core/data`, `core/network`, `shared/package-store` | `./gradlew :core:data:testDebugUnitTest :core:network:testDebugUnitTest :feature:maps:testDebugUnitTest`; `npm --prefix "Insight Package Store" test` | Archive maps are verified or clearly marked unsupported for release |
| TASK-007 | Durable package operation model | Onboarding uses WorkManager; other long operations are less durable | Shared operation state, retry/cancel, persisted progress | `feature:onboarding`, `feature:packs`, `feature:maps`, `feature:settings`, `core:data`, `core:network` | Feature module tests and selected instrumentation test | Downloads survive navigation/process interruption in tested path |
| TASK-008 | Setup recovery actions | Setup readiness exists and shell can show `SETUP` | Direct model/map repair actions and tests | `MainActivity.kt`, home dashboard, packs/store/settings/onboarding | `./gradlew :app:testDebugUnitTest :feature:onboarding:testDebugUnitTest` | Missing model/map state leads to explicit repair route/action |
| TASK-009 | ZIM article retrieval decision | Metadata-only wording is honest | Either implement article extraction/search or keep as metadata-only release limitation | `VaultRepository`, packs, chat RAG | `./gradlew :core:data:testDebugUnitTest :feature:chat:testDebugUnitTest` | No docs or prompts imply article search unless implemented |

### Priority 2 - Fix Documentation and Developer Experience Drift
| Task ID | Task | Evidence | Files | Verification | Done Criteria |
|---|---|---|---|---|---|
| TASK-010 | Keep root docs synchronized with status package | Existing Markdown gate updated all root/docs files | Root `*.md`, `docs/**/*.md`, `docs/Project Status/*` | Link and forbidden-marker scans | No stale command/status conflicts |
| TASK-011 | Add release smoke output locations | Release evidence gaps in `ROADMAP.md` and `RELEASE.md` | `RELEASE.md`, scripts, session log | Docs review and device-command records | Real-device outputs have a named capture location |
| TASK-012 | Document native runtime provenance | Vendored `third_party/llama.cpp-b8565`; CMake fallback path | `BUILD.md`, `RELEASE.md`, status package | `rg -n "llama.cpp-b8565|LLAMA_CPP_SOURCE_DIR"` | Source/update process is explicit |

### Priority 3 - Integrations and External Services
| Task ID | Integration | Status | Required Work | Risk | Verification |
|---|---|---|---|---|---|
| TASK-013 | Package Store live endpoint | Planned for release, environment-scoped | Configure `RELEASE_PACK_STORE_BASE_URL` and live release build | Fallback build may hide live endpoint errors | `./gradlew :app:assembleRelease :app:lintRelease` with live HTTPS URL |
| TASK-014 | Hugging Face model discovery/auth | Public discovery wired; optional auth unclear | Decide public-only vs secure opt-in token flow | Token handling/privacy risk | Mock 401/403/429 tests and redaction checks |
| TASK-015 | Device capability endpoint | Node endpoint implemented; Android local analyzer is current source | Either keep endpoint backend-only or add explicit opt-in Android submission | Privacy confusion | API tests and Android privacy review |
| TASK-016 | Nostr relay management | Relay-aware mesh transport exists | Make relay settings/diagnostics user-verifiable only after field validation | Field reliability and privacy | Mesh unit tests plus physical smoke |

### Priority 4 - Refactor, Maintainability, and Cleanup
| Task ID | Task | Reason | Safe Approach | Verification |
|---|---|---|---|---|
| TASK-017 | Extract chat send pipeline | `ChatScreen.kt` is large and multi-responsibility | Extract pure coordinator behind existing tests | `./gradlew :feature:chat:testDebugUnitTest` |
| TASK-018 | Extract maps runtime helpers | `MapsScreen.kt` remains very large | Move pure policies/render helpers one slice at a time | `./gradlew :feature:maps:testDebugUnitTest` |
| TASK-019 | Extract package-store lanes | Packs/settings store concepts overlap | Define owner and move UI state in small slices | `./gradlew :feature:packs:testDebugUnitTest :feature:settings:testDebugUnitTest` |
| TASK-020 | Add diagnostics archive redaction tests | Release/support needs safe field evidence | Add event capture and redaction tests first | Relevant settings/core tests |

## Detailed Task Cards

### TASK-001: Reconcile Dirty Working Tree
| Field | Detail |
|---|---|
| Priority | P0 |
| Status | Ready |
| Evidence | `git status --short`, `git diff --stat` |
| Objective | Produce a file-by-file intent map for all dirty paths before any implementation work. |
| Scope | Inspection and documentation only unless a verification failure is caused by a docs typo. |
| Non-Scope | Reverting, deleting, or rewriting user changes. |
| Files to Inspect First | All paths from `git status --short`; `docs/Project Status/audit-notes/session_log.md` |
| Files Likely to Change | Handoff docs only |
| Step-by-Step Plan | 1. Run `git status --short`. 2. Run `git diff --stat`. 3. For each dirty file, mark intended, generated, needs review, or blocked. 4. Record classification in the session log. |
| Verification Commands | `git status --short`; `git diff --check` |
| Rollback Plan | Revert only docs added by this task if needed; do not touch source changes. |
| Definition of Done | Every dirty path has an owner/status note and no unrelated source edits were made. |

### TASK-004: Decide Partial Archive-Map Status
| Field | Detail |
|---|---|
| Priority | P0 |
| Status | Ready |
| Evidence | `OfflineArchiveTileProvider.kt`, `OfflineTileReaders.kt`, `MapRuntimeModels.kt`, `OfflineMapPackModels.kt`, `shared/package-store/catalog/packManifest.mts` |
| Objective | Determine whether archive-backed maps should be completed now or explicitly marked unsupported for release. |
| Scope | Maps archive validation, renderer integration evidence, package manifest evidence, focused tests, docs. |
| Non-Scope | Replacing MapLibre or adding unverified external basemap URLs. |
| Files to Inspect First | `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`; `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProvider.kt`; `shared/package-store/catalog/packManifest.mts`; `core/network/src/main/java/com/vasyl/survivalai/core/network/repository/EmbeddedPackageStoreCatalog.kt` |
| Files Likely to Change | Depends on decision; if de-scoping, docs only; if completing, maps/core/network/shared tests and source. |
| Step-by-Step Plan | 1. Search renderer and manifest wiring. 2. Run focused map tests. 3. If code is already wired, document exact evidence. 4. If not wired, decide finish vs de-scope before touching source. |
| Verification Commands | `rg -n "OfflineArchiveTileProvider|setOkHttpClient|maps-basemap" feature/maps shared core`; `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.OfflineTileReadersTest` |
| Rollback Plan | If implementation attempt fails, preserve source and mark archive rendering partial with exact blockers. |
| Definition of Done | Status is unambiguous in `09_CURRENT_STATUS.md`, `10_GAPS_RISKS_TECH_DEBT.md`, and relevant map docs. |

### TASK-007: Durable Package Operations
| Field | Detail |
|---|---|
| Priority | P1 |
| Status | Ready after TASK-001 and TASK-002 |
| Evidence | `OnboardingPackProvisionWorker.kt`, package install docs, maps regional download flow, packs/settings UI flows |
| Objective | Move long package/map install operations to durable persisted work state. |
| Scope | Existing package operations only. |
| Non-Scope | New package categories or new external services. |
| Files to Inspect First | `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingPackProvisionWorker.kt`; `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/PacksRepository.kt`; `feature/packs`; `feature/maps`; `feature/settings` |
| Files Likely to Change | `core/data`, `feature/onboarding`, `feature/packs`, `feature/maps`, `feature/settings`, tests |
| Step-by-Step Plan | 1. Document current long-operation entry points. 2. Add persisted job model or WorkManager-backed progress seam. 3. Convert one flow at a time. 4. Add interruption/retry tests. |
| Verification Commands | `./gradlew :feature:onboarding:testDebugUnitTest :feature:packs:testDebugUnitTest :feature:maps:testDebugUnitTest` |
| Rollback Plan | Keep old flow paths until replacement tests pass; revert only the new durable operation slice if needed. |
| Definition of Done | At least one package operation survives navigation and exposes retryable failure state in tests. |

### TASK-011: Add Release Smoke Output Locations
| Field | Detail |
|---|---|
| Priority | P2 |
| Status | Ready |
| Evidence | `RELEASE.md`, `ROADMAP.md`, `app/src/androidTest/java/.../RuntimePreflightTest.kt`, `RealPackageDownloadDeviceTest.kt` |
| Objective | Make release evidence capture repeatable for runtime, package download, mesh, and live endpoint checks. |
| Scope | Docs and scripts only unless a test command is broken. |
| Non-Scope | Running physical-device validation without a connected device. |
| Files to Inspect First | `RELEASE.md`; `scripts/insight-mesh-two-device-smoke.ps1`; app instrumentation tests |
| Files Likely to Change | `RELEASE.md`, status package audit notes |
| Step-by-Step Plan | 1. List each release smoke command. 2. Define where output is recorded. 3. Run available non-device commands. 4. Mark device-only checks blocked when no device is connected. |
| Verification Commands | `./gradlew :app:connectedDebugAndroidTest`; `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.annotation=com.vasyl.survivalai.RealDownloadTest` |
| Rollback Plan | Restore previous docs wording if capture path is not adopted. |
| Definition of Done | Release checklist names exact command and output evidence for each blocker. |

## Recommended Execution Order
1. TASK-001: Reconcile dirty working tree.
2. TASK-002: Run focused Android verification for dirty modules.
3. TASK-004: Decide partial archive-map status.
4. TASK-005: Record release evidence requirements.
5. TASK-006: Complete or de-scope archive-backed maps.
6. TASK-007: Start durable package operation work.

## Blockers and Escalation Points
| Blocker | Impact | What Must Be Verified | Escalation Condition |
|---|---|---|---|
| Dirty source files are unrelated to requested docs | Risk of overwriting user work | File-by-file dirty status | Stop if a source change needs reversal; ask the owner |
| Gradle targeted tests fail | Current code status cannot be called passing | Exact failing task and output | Stop implementation and add failure to gap table |
| Node tests fail after future lockfile or service changes | Backend/package-store status becomes unclear | Exact npm failure output | Stop service changes and record failure |
| Archive maps are half-wired | Feature overclaim risk | Renderer registration, manifest entries, Android fallback parity, tests | De-scope if completion requires unverified payload URLs |
| No physical device available | Release evidence incomplete | Device/emulator availability | Mark device smoke blocked, do not fake evidence |

## Do Not Do Yet
| Item | Reason | Required Evidence Before Starting |
|---|---|---|
| Public release distribution | Live endpoint, signing, device runtime, package, mesh, and privacy evidence are missing | Recorded release smoke outputs |
| ZIM article search claims | Current verified behavior is metadata awareness, not article retrieval | Tests proving article extraction/search and citations |
| New product modules | Stabilization and partial archive-map work are higher priority | Clean targeted verification and updated status docs |
| Broad UI redesign | Large surfaces already carry maintainability risk | Focused behavior tests and clear design scope |
| Remote device capability telemetry | Privacy boundary is unclear | Explicit opt-in design and redaction tests |

## Documentation Updates Required After Each Task
| Task / Area | Docs to Update |
|---|---|
| Dirty-tree reconciliation | `docs/Project Status/09_CURRENT_STATUS.md`, `docs/Project Status/audit-notes/session_log.md` |
| Verification failures | `docs/Project Status/10_GAPS_RISKS_TECH_DEBT.md`, `docs/Project Status/audit-notes/repository_audit.md` |
| Archive maps | `docs/Project Status/04_FEATURE_INVENTORY.md`, `docs/Project Status/module-guides/maps.md`, `ARCHITECTURE.md`, relevant superpowers maps docs |
| Package operations | `docs/Project Status/05_WORKFLOWS.md`, `docs/Project Status/04_FEATURE_INVENTORY.md`, `docs/Project Status/10_GAPS_RISKS_TECH_DEBT.md` |
| Release evidence | `RELEASE.md`, `ROADMAP.md`, `docs/Project Status/09_CURRENT_STATUS.md`, session log |
| Environment or command changes | `BUILD.md`, `docs/Project Status/06_BUILD_RUN_TEST_DEBUG.md`, `docs/Project Status/07_DEPENDENCIES_AND_ENVIRONMENT.md` |

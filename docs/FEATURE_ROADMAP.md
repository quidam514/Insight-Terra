# Feature Roadmap

Audit date: 2026-05-14

This roadmap only includes upgrades that extend currently wired modules. It avoids disconnected feature ideas and assumes the existing Android-first architecture remains intact.

## Current Execution Note

Use `docs/next_updates.md` for task execution. This file remains a value-oriented roadmap. The current dirty tree makes stabilization and reconciliation the first priority before additional feature work.

## Value-Added Feature Plan

| Order | Feature | Why it adds value | Existing module extended | Backend changes | UI changes | Required tests | Risk |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Setup recovery and readiness center | Turns app-level setup status into direct repair actions after incomplete setup or missing assets | App startup, onboarding, home, packs | None required | Startup/home recovery actions for model/map/vision | Startup readiness unit tests, onboarding recovery tests, navigation smoke | Medium |
| 2 | Dirty-tree reconciliation and verification | Prevents new work from building on unverified partial changes | App, core, maps, onboarding, Node lockfiles | None | No direct UI changes | Targeted Gradle/Node tests plus `git diff --check` | High |
| 3 | Durable package operations | Makes downloads/installs survive navigation and process death | Onboarding, packs, settings, maps regional downloads | Optional status endpoint not required | Shared progress/job UI reused by packs/maps/onboarding | WorkManager continuation tests, interrupted download/install tests | High |
| 4 | Catalog parity validation | Keeps offline embedded fallback aligned with shared package store | `core:network`, `shared/package-store` | Parity test added; generation remains optional | No direct UI changes | CI parity test comparing Android fallback and shared manifest | Medium |
| 4 | Safer import pipeline | Prevents crashes and gives clear failure messages for large/corrupt files | Maps import/export, vault/chat document ingestion | None | Import messages still need typed non-size failures | Oversized tests added; corrupt/unsupported tests remain | Medium |
| 5 | Mesh field validation dashboard | Turns complex transport state into actionable status | Meshchat, settings diagnostics | None | Mesh settings status for BLE/debug/Nostr, last error, relay state, permission state | Transport availability/lifecycle tests, two-device smoke checklist | Medium |
| 6 | Finish or de-scope offline map archive rendering | Current source contains partial archive metadata/readers without confirmed full renderer/catalog integration | Maps, core common/data, package-store manifest, Android fallback catalog | Catalog entries if supported | Maps downloader/status labels | Tile reader, resolver, renderer, package-store parity tests | High |
| 7 | ZIM article indexing and search | Converts installed ZIM packages from metadata-only awareness into real offline knowledge retrieval | Vault repository, chat RAG, packs knowledge packages | Optional package metadata versioning | Vault indexing status and chat source citations | ZIM fixture index tests, RAG ranking tests, chat citation tests | High |
| 7 | Map package job history | Makes generated/regional map downloads visible, retryable, and auditable | Maps regional downloader, package store, packs | Optional generated overlay metadata improvements | Job list with retry/cancel/open installed map | Download retry/process-death tests | Medium |
| 8 | Release QA command suite | Makes release readiness repeatable | Scripts, CI, Android tests, backend tests | Add smoke scripts for services | No product UI | End-to-end command that runs backend/package store/android smoke steps | Medium |
| 9 | Diagnostics archive | Gives field operators and developers one export for package/runtime/map/mesh/import failures | Settings diagnostics, repositories | None | Export diagnostics with recent operation events | Unit tests for redaction and event capture | Medium |
| 10 | Public/private HF model source decision | Clarifies whether the app supports only public compatible models or authenticated gated models | Packs/Insight Store, network | None unless proxying tokens is chosen | If supported, secure token entry; otherwise public-only messaging | Mock API tests for 401/403/429 and token redaction | Medium |

## Phase 1 - Stabilize Current App

Goal: make the app launch and core existing workflows recover predictably from missing packages, failed setup, and release-critical runtime failures.

| Task | Files/modules affected | Dependencies | Expected outcome | Validation method |
| --- | --- | --- | --- | --- |
| Extend setup readiness recovery actions | `MainActivity.kt`, `feature/onboarding`, home dashboard | Existing preflight/map lifecycle state | Users get explicit repair actions when active model/map requirements are not met | Unit tests for startup state; app navigation smoke |
| Add startup loading/recovery state | `MainActivity.kt`, preferences repository | None | Implemented loading surface; preference corruption diagnostics remain | Unit test for loading state |
| Require native runtime readiness for release builds | `core/llm` Gradle/CMake/runtime tests | Vendored llama.cpp source | Release cannot silently ship stub runtime | Release build check plus `RuntimePreflightTest` |
| Add migration tests for Room schemas | `core/data` test source, schema files | Existing schemas 7-12 | Registry-step coverage implemented; execution fixtures remain | Registry test now covers checked-in schema steps |
| Add package catalog parity check | `core/network`, `shared/package-store`, CI | Shared manifest and Android fallback | Implemented; parity test caught and fixed one drift | CI parity test |
| Document verified build path | `BUILD.md`, `README.md`, `RELEASE.md` | Current scripts and CI commands | Implemented; keep current as scripts change | Run documented commands or mark environment prerequisites |

## Phase 2 - Harden Existing Modules

Goal: improve reliability without changing product architecture.

| Task | Files/modules affected | Dependencies | Expected outcome | Validation method |
| --- | --- | --- | --- | --- |
| Move package downloads/installs to durable WorkManager operations | `feature:onboarding`, `feature:packs`, `feature:maps`, `feature:settings`, `core:data`, `core:network` | Phase 1 readiness decisions | Downloads survive navigation/process death and share progress state | WorkManager tests with interruption/resume |
| Add typed import validation | `MapsInterchangeRepository.kt`, `VaultRepository.kt`, chat/maps UI | None | Oversized files fail early; typed corrupt/unsupported errors remain | Oversized/corrupt fixture tests |
| Add install rollback and cleanup tests | `PacksRepository.kt`, pack DAO/entities, map lifecycle | Durable operation model helpful but not required | Invalid GGUF cleanup covered; broader rollback tests remain | Failure injection tests |
| Surface mesh transport diagnostics | `feature:meshchat`, settings diagnostics | Existing transport availability state | Users can see BLE/debug/Nostr availability and last failures | Transport lifecycle tests and settings UI test |
| Improve file corruption recovery | `MapsRepository.kt`, preferences repository | None | Corrupt local map preference/history files do not break the feature | Corruption fixture tests |
| Monitor dependency update PRs | `.github/dependabot.yml`, `.github/workflows/ci.yml` | Dependabot entries | Gradle, backend npm, and package-store npm updates stay reviewed | Dependabot PRs pass CI and audit checks |

## Phase 3 - Extend Core Features

Goal: deepen current workflows after the base is stable.

| Task | Files/modules affected | Dependencies | Expected outcome | Validation method |
| --- | --- | --- | --- | --- |
| Build setup recovery center into Home/Packs | Home dashboard, packs, settings | Phase 1 readiness state | One clear place to install/select missing required assets | UI state tests and navigation smoke |
| Persist map regional/generated job history | `feature:maps`, `core:data`, package store repository | Durable operations | Users can retry/cancel/open generated regional maps | Job persistence tests |
| Extract chat send pipeline coordinator | `feature:chat`, chat tests | Existing behavior snapshots | Chat code becomes easier to test without behavior regressions | Existing chat tests plus new coordinator tests |
| Extract package store lanes from Packs screen | `feature:packs`, settings store screen | Durable operations | Store UI is easier to maintain and reuse | UI logic tests per lane |
| Add diagnostics archive with redaction | Settings diagnostics, package/import/mesh operations | Event capture from Phase 2 | Field failures can be exported safely | Redaction/unit tests |

## Phase 4 - Advanced Features

Goal: add larger value once core reliability is proven.

| Task | Files/modules affected | Dependencies | Expected outcome | Validation method |
| --- | --- | --- | --- | --- |
| Implement ZIM article indexing and offline retrieval | `VaultRepository`, new index storage, chat RAG, packs knowledge packages | Stable package install and import validation | Installed ZIM packages provide searchable offline article context | Fixture ZIM indexing tests and chat citation tests |
| Add richer map intelligence from installed packs | Maps resolver/lifecycle, chat map context, generated overlays | Stable map job history | Map packs produce better context and status in maps/chat | Offline map fixture tests |
| Add secure optional HF token support or explicitly public-only mode | Packs/Insight Store, settings, network | Product decision on auth | Compatible model discovery behavior is clear and safe | Mock API tests and token redaction tests |
| Add configurable Nostr relay management | Mesh settings, transport manager | Mesh diagnostics | Users can inspect/adjust internet bridge relays | Relay config tests and UI tests |

## Phase 5 - Release Readiness

Goal: make a release candidate repeatable and auditable.

| Task | Files/modules affected | Dependencies | Expected outcome | Validation method |
| --- | --- | --- | --- | --- |
| Run full Android CI command locally and in CI | Gradle modules | Phase 1-2 fixes | Debug/release/lint/unit checks pass | `./gradlew assembleDebug test lint :app:assembleRelease :app:lintRelease` |
| Run backend and package-store build/test/audit | `backend`, `Insight Package Store` | Dependency updates | Services are buildable and secure at high audit threshold | `npm ci && npm run build && npm test && npm audit --audit-level=high` in each service |
| Run live package-store release build | Android release config, package-store service | Real `RELEASE_PACK_STORE_BASE_URL` | Release build works without embedded fallback | Release Gradle command without fallback property |
| Run real-device package/runtime smoke | App instrumentation tests | Device, network, target packages | GGUF download/install/smoke works on target hardware | Captured `RuntimePreflightTest` and `RealPackageDownloadDeviceTest` output |
| Run physical mesh smoke | Mesh feature, scripts | Two devices or emulators plus broker for debug path | BLE/debug/Nostr behavior is verified | Captured smoke checklist/logs |
| Verify installer/signing path | Release script/docs/signing env | Production signing material outside repo | APK/AAB can be signed and verified | Signing command output and `apksigner verify` |
| Final docs QA | Current docs | All previous phases | Docs match code and release steps | Link check and docs review against source |

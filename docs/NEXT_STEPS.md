# Next Steps

Audit date: 2026-05-14

This is the practical implementation order for future Codex passes. Each pass should preserve current behavior and avoid speculative feature work.

This file is now a short historical next-steps list. Use `docs/next_updates.md` as the canonical detailed roadmap after this documentation package is generated.

## Immediate Pass 0: Reconcile Dirty Working Tree

Purpose: protect current in-progress user work and establish verified status before new implementation.

Tasks:

1. Run `git status --short` and classify every modified/deleted file as intended, generated, stale, or needing review.
2. Run targeted tests for modified areas: app shell/onboarding, maps, core data, core llm, core network, backend, and Package Store.
3. Record pass/fail results in `docs/Project Status/09_CURRENT_STATUS.md`.

Validation:

```bash
git status --short
./gradlew :app:testDebugUnitTest :feature:onboarding:testDebugUnitTest :feature:maps:testDebugUnitTest :core:data:testDebugUnitTest :core:llm:testDebugUnitTest :core:network:testDebugUnitTest
cd backend && npm run build && npm test
cd "../Insight Package Store" && npm run build && npm test
```

Acceptance criteria:

- Dirty files are understood and preserved.
- No release/status doc claims a clean tree until the tree is actually clean.
- Partial archive-map work is explicitly tracked.

## Completed In This Implementation Pass

These items from the audit roadmap now have code or documentation coverage:

- App-level setup readiness now requires both a usable active chat model and a render-ready map pack.
- Startup now renders a loading surface while preferences load.
- `BUILD.md` exists and `RELEASE.md` links to it.
- Backend npm dependency monitoring is included in Dependabot.
- Android embedded package catalog parity is covered by a Package Store test.
- A real embedded catalog drift was fixed for the map source catalog file name.
- Maps KMZ/text imports and vault/chat document ingestion have bounded read limits.
- Oversized maps/vault imports have focused tests.
- Room migration registry coverage checks every checked-in schema step.
- Invalid downloaded GGUF installs are tested to leave no registered pack or copied payload.

## Immediate Pass 1: Setup Recovery Actions

Purpose: turn setup status into direct repair actions.

Tasks:

1. Add direct recovery actions for each missing setup requirement surfaced by app/home readiness.
2. Expand tests around setup status and recovery navigation.
3. Add preference corruption diagnostics/retry behavior.

Likely files:

- `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
- `app/src/test/java/com/vasyl/survivalai/*`
- `app/src/main/java/com/vasyl/survivalai/app/home/*`
- `feature/packs/src/main/java/...`
- `feature/settings/src/main/java/...`

Validation:

```bash
./gradlew :app:testDebugUnitTest
./gradlew assembleDebug
git diff --check
```

Acceptance criteria:

- App startup behavior is intentional and tested.
- Missing model/map requirements lead to a direct repair action.
- Preference load/corruption failures have visible recovery or diagnostics.

## Immediate Pass 2: Durable Downloads And Operation Progress

Purpose: make long package operations survive navigation and process death.

Tasks:

1. Introduce a shared durable package operation model in Room or WorkManager progress state.
2. Reuse the same worker path for onboarding, packs, settings package store, and maps regional downloads.
3. Persist progress, final status, failure category, and retry/cancel actions.
4. Keep existing UI behavior while replacing screen-local long-running jobs.

Likely files:

- `feature/onboarding/src/main/java/.../OnboardingPackProvisionWorker.kt`
- `feature/packs/src/main/java/.../PacksScreen.kt`
- `feature/maps/src/main/java/.../MapsViewModel.kt`
- `feature/settings/src/main/java/.../PackageStoreScreen.kt`
- `core/data/src/main/java/...`
- `core/network/src/main/java/.../PackageStoreRepository.kt`

Validation:

```bash
./gradlew :feature:onboarding:testDebugUnitTest :feature:packs:testDebugUnitTest :feature:maps:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
git diff --check
```

Acceptance criteria:

- A download/install can be observed after navigation away and back.
- Interrupted jobs produce retryable failure state.
- Existing onboarding provisioning behavior remains intact.

## Immediate Pass 3: Import Error Taxonomy

Purpose: finish the import safety work beyond size limits.

Tasks:

1. Add typed errors for unsupported, corrupt, parse-failed, storage-failed, and oversized imports.
2. Map typed errors to concise UI messages.
3. Add corrupt/unsupported fixtures for maps and vault/chat uploads.

Likely files:

- `feature/maps/src/main/java/.../MapsViewModel.kt`
- `feature/maps/src/main/java/.../MapsInterchangeRepository.kt`
- `core/data/src/main/java/.../VaultRepository.kt`
- `feature/chat/src/main/java/.../ChatScreen.kt`
- `feature/maps/src/test/*`
- `core/data/src/test/*`

Validation:

```bash
./gradlew :feature:maps:testDebugUnitTest :core:data:testDebugUnitTest :feature:chat:testDebugUnitTest
git diff --check
```

Acceptance criteria:

- Oversized imports fail before full parsing.
- Corrupt imports do not crash ViewModels.
- Users receive clear failure messages.

## Immediate Pass 4: Mesh And Runtime Release Evidence

Purpose: turn existing tests/scripts into repeatable release gates.

Tasks:

1. Add a release QA checklist section for runtime preflight, real package download, and mesh two-device smoke.
2. Capture expected commands and output artifacts.
3. Add backend/package-store live smoke commands for release candidates.
4. Monitor backend and package-store dependency update PRs against the existing CI audit checks.

Likely files:

- `RELEASE.md`
- `scripts/insight-mesh-two-device-smoke.ps1`
- `.github/dependabot.yml`
- `app/src/androidTest/java/com/vasyl/survivalai/*`

Validation:

```bash
./gradlew :app:connectedDebugAndroidTest
cd backend && npm run build && npm test && npm audit --audit-level=high
cd "../Insight Package Store" && npm run build && npm test && npm audit --audit-level=high
git diff --check
```

Acceptance criteria:

- Release QA has concrete commands and pass/fail evidence locations.
- Backend dependencies are monitored.
- Mesh and runtime smoke are not just aspirational roadmap items.

## Later Refactor Passes

Do these only after the stabilization work above is green.

| Pass | Scope | Goal | Guardrail |
| --- | --- | --- | --- |
| Chat send pipeline extraction | `feature:chat` | Separate send orchestration from Compose UI | Preserve all current tests and visible behavior |
| Maps state/action extraction | `feature:maps` | Reduce `MapsScreen.kt` and isolate import/download/navigation coordinators | No map feature rewrite |
| Packs lane extraction | `feature:packs` | Split HF, package-store, local packs, generated maps into tested state lanes | Keep existing routes and labels |
| Settings ownership cleanup | `feature:settings`, `feature:packs` | Remove package-store duplication and clarify navigation ownership | Do not remove working settings entry points |
| ZIM article indexing | `core:data`, chat RAG, packs | Move from metadata-only ZIM awareness to real offline article retrieval | Requires fixtures, performance limits, and citation tests |

## Baseline Commands For Future Passes

Use these as the starting verification set, then narrow or expand based on changed files.

```bash
./gradlew test
./gradlew assembleDebug
./gradlew lint
./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true
cd backend && npm ci && npm run build && npm test && npm audit --audit-level=high
cd "../Insight Package Store" && npm ci && npm run build && npm test && npm audit --audit-level=high
git diff --check
```

For Android instrumentation and real-device validation:

```bash
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.annotation=com.vasyl.survivalai.RealDownloadTest
```

For mesh emulator smoke on Windows PowerShell:

```powershell
.\scripts\insight-mesh-two-device-smoke.ps1
```

## Work Not Recommended Yet

Avoid these until the current app is stable:

- New unrelated product modules.
- Cosmetic-only redesigns of large screens.
- Replacing Room/DataStore/storage architecture.
- Rewriting maps, chat, or mesh from scratch.
- Claiming ZIM article search is implemented before an index/extraction pipeline exists.
- Shipping a release based only on embedded package-store fallback.

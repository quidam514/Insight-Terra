# Future Development Plan

## Planning Basis

Evidence sources used:
- `git status --short` and `git diff --stat` show dirty active work.
- `settings.gradle.kts`, Gradle files, and package scripts show stack and commands.
- Current source shows partial archive-map code.
- Root/docs Markdown updates show release and documentation gaps.
- Commit history shows recent focus on startup, imports, package verification, onboarding, and catalog parity.

## Priority 0: Stabilization

| Task | Reason | Evidence | Files | Verification |
|---|---|---|---|---|
| Classify dirty tree | Prevent overwriting or misreporting user work | `git status --short` | Dirty paths | `git status --short`; `git diff --check` |
| Run focused verification | Current status is unverified | Dirty Kotlin/Node files | App/core/feature/backend/package-store | Commands in `06_BUILD_RUN_TEST_DEBUG.md` |
| Decide archive-map status | Partial feature can be overclaimed | Archive readers/provider without confirmed full wiring | `feature/maps`, `core/*`, `shared/package-store` | Maps/core/network/package-store tests |
| Record release blockers | Release cannot proceed on docs alone | `ROADMAP.md`, `RELEASE.md` | Release docs/status docs | Documentation review |

## Priority 1: Complete Existing Partial Work

| Task | Current State | Missing Pieces | Files | Verification |
|---|---|---|---|---|
| Archive-backed maps | Fields/readers/provider/tests exist | Catalog entries, Android fallback parity, renderer registration, policy decision | `feature/maps`, `core/common`, `core/data`, `core/network`, `shared/package-store` | `./gradlew :feature:maps:testDebugUnitTest :core:data:testDebugUnitTest :core:network:testDebugUnitTest`; Package Store tests |
| Durable package operations | Onboarding worker exists | Store/settings/maps durable shared operation state | `feature/onboarding`, `feature/packs`, `feature/maps`, `feature/settings`, `core/data` | Feature tests plus instrumentation where available |
| Setup recovery | Readiness computed | Tested direct repair actions | `MainActivity.kt`, home, packs/store/settings | App/onboarding tests |
| ZIM retrieval | Metadata awareness | Article extraction/search or explicit de-scope | `VaultRepository`, chat, packs | Core data/chat tests |

## Priority 2: Upcoming Integrations

| Integration | Evidence It Is Planned | Required Work | Risk | Verification |
|---|---|---|---|---|
| Live package endpoint | Release Gradle property/env and CI live job | Configure real HTTPS URL and run release build | Fallback can hide live failures | `./gradlew :app:assembleRelease :app:lintRelease` without fallback |
| Hugging Face auth | Optional auth token client path | Product decision and secure token storage if supported | Secrets/privacy risk | Mocked auth/rate-limit tests |
| Device capability submission | Backend endpoint and Retrofit model | Explicit opt-in flow or docs de-scope | Privacy confusion | API tests and Android privacy review |
| Nostr relay management | Nostr transport exists | User-facing relay diagnostics/config only after field validation | Reliability/privacy risk | Mesh unit and field smoke |

## Priority 3: New Feature Additions

No new unrelated product features should start until Priority 0 and archive-map status are resolved. Evidence supports completing existing package, maps, release, and diagnostics work before adding new modules.

## Priority 4: Refactor and Maintainability

| Task | Reason | Safe Approach | Files | Verification |
|---|---|---|---|---|
| Chat pipeline extraction | Reduce `ChatScreen.kt` risk | Extract pure coordinator with tests first | `feature/chat` | `./gradlew :feature:chat:testDebugUnitTest` |
| Maps helper extraction | Reduce `MapsScreen.kt` risk | Move one pure policy/helper at a time | `feature/maps` | `./gradlew :feature:maps:testDebugUnitTest` |
| Packs/settings store ownership | Reduce duplicated workflows | Define owner, route/delegate from other surface | `feature/packs`, `feature/settings` | Feature tests |
| Diagnostics archive | Improve field debugging | Add redaction tests before export changes | settings/core data | Settings tests |

## Do Not Do Yet

- Do not ship production release without live endpoint and device evidence.
- Do not claim ZIM article retrieval before extraction/search tests exist.
- Do not claim MBTiles/PMTiles map rendering before renderer/catalog wiring is verified.
- Do not replace core architecture.
- Do not delete or revert dirty user changes.

## Recommended Execution Order

1. Reconcile dirty tree.
2. Run targeted tests.
3. Verify Node lockfile changes.
4. Resolve archive-map partial state.
5. Record release evidence blockers.
6. Start durable package operations.
7. Refactor large screens only after behavior is stable.

## Definition of Done

Each task is complete when:
1. The relevant verification command passes or exact failure is documented.
2. No previously passing tests are broken.
3. Handoff docs reflect the behavior and verification state.
4. No new unresolved gaps are introduced without a `GAP-*` entry.

# Gaps, Risks, and Technical Debt

## Active Table

| ID | Area | Type | Severity | Evidence | Recommended Action |
|---|---|---|---|---|---|
| GAP-001 | Working tree | Risk | High | `git status --short` before docs showed 24 dirty source/lockfile paths | Classify and verify every dirty path |
| GAP-002 | Archive maps | Partial feature | High | Archive metadata/readers/provider exist; manifest and renderer wiring not confirmed | Finish or de-scope before release claims |
| GAP-003 | Package operations | Risk | High | Onboarding worker exists; broader downloads are not documented as durable | Add shared durable operation model |
| GAP-004 | Real-device GGUF | Gap | High | `ROADMAP.md` release blocker | Run and capture physical-device GGUF smoke |
| GAP-005 | Physical mesh | Gap | High | `ROADMAP.md` release blocker | Run and capture two-device mesh smoke |
| GAP-006 | Live release endpoint | Gap | High | `core/network/build.gradle.kts`, `RELEASE.md` | Validate release build with real HTTPS endpoint |
| GAP-007 | ZIM article retrieval | Partial feature | Medium | Vault docs/tests only confirm metadata awareness | Implement extraction/search or keep limitation visible |
| GAP-008 | Large Compose surfaces | Debt | Medium | Detekt baselines and source size | Extract pure coordinators behind tests |
| GAP-009 | Package-store UI ownership | Debt | Medium | Packs and settings both expose store concepts | Define owner and delegate from secondary surfaces |
| GAP-010 | Device capability endpoint | Privacy/unclear | Medium | Backend route exists; Android uses local analyzer | Keep backend-only or add explicit opt-in design |
| GAP-011 | External source drift | Risk | Medium | HF/Wikimedia/geoBoundaries integrations | Add mocked schema tests and graceful errors |
| GAP-012 | Repo-size inspection | Inspection gap | Low | Pre-flight recursive size scan timed out | Use bounded inventory commands |

## Severity Definitions

| Severity | Meaning |
|---|---|
| High | Blocks build, tests, release, core workflows, security, or data integrity |
| Medium | Causes incomplete behavior, maintainability risk, or confusing development |
| Low | Cleanup, polish, minor consistency, or non-blocking improvement |

## Resolved Items

| ID | Area | Resolution | Commit or Evidence |
|---|---|---|---|
| RES-001 | Existing Markdown gate | Every existing root and `docs/` Markdown file was updated before `docs/next_updates.md` | `git diff --name-only -- '*.md' ':(glob)docs/**/*.md'` after gate |
| RES-002 | Documentation status pointers | Root docs now point to `docs/next_updates.md` and status package | Root Markdown updates |

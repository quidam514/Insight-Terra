# Pre-Release Audit And Hardening Design

Date: 2026-04-20

## Goal

Run a pre-release stabilization pass that materially improves the shipped Android product surface of INSIGHT TERRA by auditing, fixing, and re-verifying the active app shell and its supporting integrations.

## Scope

The first audit wave targets the active Android build graph:

- `app`
- `core:common`
- `core:data`
- `core:llm`
- `core:network`
- `core:storage`
- `core:ui`
- `core:vision`
- `feature:chat`
- `feature:maps`
- `feature:onboarding`
- `feature:packs`
- `feature:settings`

The pass includes supporting verification of `backend/` and `Insight Package Store/` when Android workflows depend on them, especially for catalog, package, download, install, or runtime support behavior.

Knowledge-vault and library behavior are treated as active data and retrieval flows surfaced through Settings, installed content, repositories, and chat grounding. They are not treated as missing standalone tabs.

## Current Context

Existing repository documentation shows the shipped shell is centered on `Home`, `Chat`, `Maps`, `Settings`, onboarding, and package provisioning. Current docs also indicate that:

- onboarding gates entry into the main shell
- package-store and local package management are secondary in-app routes
- chat, maps, installed content, and settings share state through `core:data`, `core:network`, `core:llm`, and `core:storage`
- plant handling is attachment-driven from chat rather than a separate mode

An operational constraint was discovered during design exploration: the workspace root currently does not expose active `.git` metadata, so this pass must run in-place rather than inside a dedicated git worktree. Design, plan, and audit artifacts should still be written into the repository.

## Primary Outcomes

This pass is successful when the repository is materially stronger in the following ways:

- the Android build graph is more stable and easier to verify
- major workflow defects are patched rather than only documented
- routing between tabs, settings, packs, store, and consumer modules is bidirectionally correct
- settings controls persist through their owning repository and change runtime behavior in the correct module
- installed content is registered, surfaced, routed, consumed, and removed cleanly
- chat, vision, plant ID, retrieval, and model-selection flows behave as one cohesive stack
- the repository contains a real pre-release audit trail with findings, patch history, and verification evidence

## Execution Architecture

The audit runs as an iterative repair loop rather than a passive review:

1. Build a repository risk map and ownership inventory.
2. Establish a verification baseline with build, test, lint, and static-analysis tasks.
3. Trace critical workflows end to end.
4. Patch root causes immediately when defects are found.
5. Re-run targeted verification after each meaningful patch set.
6. Fold each finding, patch, and result into tracking artifacts.
7. Loop until major broken flows are materially reduced and the release picture is clearer.

This structure keeps the audit grounded in evidence, avoids speculative cleanup, and ensures documentation reflects real repository state rather than assumptions.

## Ownership Maps

The audit is organized around three explicit matrices.

### Routing Matrix

Track primary and secondary navigation in both directions, including:

- `onboarding -> home`
- `home <-> chat`
- `home <-> maps`
- `home <-> settings`
- `settings <-> packs`
- `settings <-> store`
- `maps <-> chat`
- installed-content entry points back into parent features
- feature-specific settings entry points and return paths

The routing matrix must verify not only that a destination can be opened, but also that the owning feature can return to a coherent state afterward.

### Settings Propagation Matrix

For every user-facing setting, record:

`UI control -> ViewModel/action -> repository/persistence -> runtime consumer`

This matrix is meant to expose:

- UI-only controls with no runtime consumer
- persisted values that are never read back
- values read by the wrong module
- stale defaults that override saved user choices
- lifecycle boundaries where changes should apply immediately but do not

### Installed-Content Ownership Matrix

For every supported content class, record:

`catalog source -> download/install record -> storage location -> registration owner -> consuming module/runtime`

This includes models, map packs, knowledge packs, and document-backed content. The matrix must make ownership explicit so that install, activation, runtime use, and uninstall behavior stay consistent.

## Feature Audit Units

### Onboarding And Initial Provisioning

Audit onboarding gating, recommendation logic, package selection, completion persistence, and immediate registration of onboarded content into its owning modules.

### Chat Runtime Cohesion

Audit session creation, persistence, message restoration, runtime model selection, prompt assembly, attachment flow, image analysis, plant-ID handoff, retrieval context, and failure fallback behavior.

### Maps Runtime Cohesion

Audit permissions, live location, saved places, map rendering, offline pack recognition, map-to-chat context sharing, and map-related settings propagation.

### Settings And Diagnostics

Audit settings cards, sub-pages, selectors, diagnostics summaries, agent/model surfaces, and every navigation edge from the settings hub into dependent workflows.

### Packs And Store Lifecycle

Audit catalog fetch, compatibility filtering, download, progress, install, activation, deletion, persistence after restart, and bidirectional navigation between package-management surfaces and their consumer modules.

## Verification Strategy

Verification begins with the Android baseline and expands from there:

- `./gradlew clean`
- `./gradlew assembleDebug`
- `./gradlew test`
- `./gradlew lint`
- `./gradlew detekt`
- focused module tasks where they surface failures faster than full-suite reruns

If `backend/` or `Insight Package Store/` are required to validate a broken Android flow, their verification commands should be added to the command log and treated as support-system evidence rather than separate product milestones.

After each meaningful patch set, run the smallest relevant verification first, then widen back out as confidence grows. Examples:

- targeted unit test for a repository or ViewModel change
- feature-module test task after a feature patch
- app assembly or lint after navigation or DI changes

## Patch Policy

The pass follows strict hardening rules:

- fix root causes instead of wrapping symptoms
- do not leave TODO-based pseudo-fixes where real implementation is feasible
- do not suppress failures without replacing them with correct handling
- do not keep decorative controls that imply unsupported functionality
- do not break offline-first behavior to get a green result
- preserve existing module boundaries unless a boundary is clearly broken and must be repaired
- prefer minimal, cohesive edits that align with existing patterns

## Required Artifacts

The audit must produce and maintain these files:

- `docs/tracking/pre_release_audit_report.md`
- `docs/tracking/pre_release_test_matrix.md`
- `docs/tracking/pre_release_patch_log.md`

These artifacts should capture:

- scope and modules checked
- workflows checked
- routing matrix
- settings propagation matrix
- installed-content ownership matrix
- findings and severity
- patches applied
- verification commands and results
- remaining known gaps
- final release-confidence assessment

## Risks And Constraints

- the repository root is currently not an active git worktree, so commit-based checkpoints are unavailable unless git metadata is restored
- real-device or emulator runtime validation may be partially constrained by local environment availability
- standalone library and vault feature modules are outside the active Android build graph, so verification must trace their behavior through shared data and chat/settings consumers
- supporting services exist, but Android release confidence remains the primary optimization target for this wave

## Exit Criteria

This design considers the first audit wave complete when:

- major build, test, lint, or static-analysis blockers are either fixed or explicitly narrowed and documented
- major workflow defects in shipped Android surfaces are patched and re-verified
- routing between tabs, settings, packs, store, and consumer modules is materially stronger and documented
- settings propagation is traced from UI to runtime consumer for the critical controls
- installed-content ownership and consumption paths are documented and improved where broken
- chat, maps, package, and onboarding flows are less fragile and backed by stronger verification evidence
- the repository contains a useful pre-release audit trail that a later release pass can continue from

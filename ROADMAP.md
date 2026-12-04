# Roadmap

Only active, unresolved items are tracked here.

Status date: 2026-05-14. This short roadmap is superseded for execution by `docs/next_updates.md`; keep this file as the high-level release blocker list.

## 0) Reconcile In-Flight Working Tree

- Why it matters: the repo has uncommitted changes across Android runtime, maps archive support, onboarding UI, package locks, and tests.
- Current blocker: no clean verification run is recorded for the dirty tree in this documentation pass yet.
- Relevant files: `app/`, `core/data`, `core/llm`, `core/network`, `feature/maps`, `feature/onboarding`, Node lockfiles.
- Done when: intended code changes are either committed or explicitly preserved, and targeted Android/Node verification results are recorded in the handoff docs.

## 0A) Offline Map Archive Rendering — Wired, Awaiting Device Validation

- Why it matters: `MapPackRuntime`, `OfflineMapValidationDescriptor`, `OfflineArchiveTileProvider`, and tile readers exist, and the renderer integration is now wired: the inspector emits archive descriptors, `MapRenderCoordinator` registers/clears the provider, and MapLibre routes reserved-host tile requests through the archive-aware OkHttp client. Unit tests cover the inspector, provider, and reload keys.
- Current blocker: no physical-device run has validated archive tile rendering, and the package manifest still lacks `maps-basemap-ontario-*` entries.
- Relevant modules: `core/common`, `core/data`, `feature/maps`, `shared/package-store`, `core/network`.
- Done when: at least one device renders an archive-backed basemap offline, and store manifest entries for archive basemaps are published.

## 1) Real-Device GGUF Runtime Validation

- Why it matters: compile/test success does not prove on-device inference reliability.
- Current blocker: no recorded physical-device GGUF smoke run in this repository state.
- Relevant modules: `core/llm`, `feature/chat`, `feature/settings`.
- Done when: at least one physical Android device runs a local GGUF model through chat and records pass/fail evidence.

## 2) Real-Device Knowledge Vault Retrieval Validation

- Why it matters: `.zim` ingestion and retrieval behavior is a release-critical offline capability.
- Current blocker: no recorded device-level ingestion plus retrieval walkthrough.
- Relevant modules: `core/data`, `feature/packs`, `feature/settings`, `feature/chat`.
- Done when: a device test proves import, indexing/registration, and retrieval-backed chat response behavior.

## 3) Insight Mesh Physical Multi-Device Validation

- Why it matters: mesh transport reliability cannot be validated by JVM tests alone.
- Current blocker: no complete field run across two or more physical devices.
- Relevant modules: `feature/meshchat`, `core/data` mesh entities/DAOs.
- Done when: BLE discovery, two-way delivery, queue flush after reconnect, and permission recovery are validated on real devices.

## 4) End-To-End Package Install Regression Coverage

- Why it matters: package ingestion failures break model/maps/vault workflows across the app.
- Current blocker: no dedicated end-to-end regression suite for install/update/remove flows.
- Relevant modules: `feature/packs`, `core/data`, `core/network`, `shared/package-store`.
- Done when: repeatable regression tests cover install success, failure recovery, and cleanup behavior.

## 5) Production Release Rehearsal

- Why it matters: final release confidence requires signing plus live endpoint verification.
- Current blocker: production signing secrets and final release endpoint are environment-scoped.
- Relevant modules/files: `app/build.gradle.kts`, `core/network/build.gradle.kts`, `RELEASE.md`.
- Done when: signed `:app:assembleRelease` and `:app:lintRelease` run successfully against a real HTTPS package endpoint.

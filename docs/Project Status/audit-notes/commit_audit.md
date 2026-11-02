# Commit Audit

## Basis

Commit history was inspected with compact logs, recent stat summaries, and file-level change frequency. Current code state remains the source of truth.

## Development Phases

| Phase | Evidence | Summary |
|---|---|---|
| Foundation | Early Gradle, Android, and package-store files in history | Repository established as Android app with supporting Node package services |
| Offline package expansion | Commits touching package manifests, pack download, and source options | Pack catalog and local install flows became central |
| Maps and knowledge vault work | Repeated changes under `feature/maps`, `core/data`, and docs plans | Map rendering, archive sources, and vault metadata became active areas |
| Runtime hardening | Recent changes in `core/llm`, startup, and import/package-store tests | Native runtime and startup reliability are the current focus |
| Documentation refresh | Current session updated root docs, `docs/next_updates.md`, and handoff package | Docs now expose status and gaps for weak-model continuation |

## Recent Development Direction

Recent work is concentrated around startup/import hardening, package catalog parity, native LLM runtime selection, map pack inspection, chat export behavior, and onboarding readiness. Evidence includes the dirty working tree and HEAD commit `ee52fc7`.

## Risky Areas From History and Current State

| Area | Risk | Evidence |
|---|---|---|
| Native LLM bridge | Build can select unavailable native bridge | `core/llm` dirty files and CMake selection logic |
| Map archive rendering | Reader work exists without confirmed render wiring | `OfflineTileReaders.kt`, `OfflineArchiveTileProvider.kt`, docs gap |
| Package-store release endpoint | Local and CI tests do not prove live Android downloads | `.github/workflows/ci.yml`, release Gradle settings |
| Room migrations | Schema version and migrations are actively edited | `SurvivalDatabaseMigrations.kt` dirty |

## Dangerous Commits or Removals

No commit was classified as dangerous from history alone during this pass. The current dirty deletion of `core/llm/src/main/cpp/llama_bridge_stub.cpp` must be reviewed before native runtime changes continue.

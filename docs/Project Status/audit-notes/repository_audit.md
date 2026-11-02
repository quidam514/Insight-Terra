# Repository Audit

## Inspection Date

2026-05-14 on branch `main`, HEAD `ee52fc7`.

## Git State

The working tree was dirty before this documentation package was created. Pre-existing changes included Android app, core data, native LLM, network Gradle, feature maps, feature chat, onboarding, backend lockfile, package-store lockfile, and one deleted native stub file. Documentation edits in this session were added on top of that state and did not revert user work.

## Project Type

| Area | Evidence |
|---|---|
| Android Kotlin multi-module app | `settings.gradle.kts`, `build.gradle.kts`, feature and core modules |
| Node/Fastify backend | `backend/package.json`, `backend/src/index.mts` |
| Node/Fastify package-store service | `Insight Package Store/package.json`, `Insight Package Store/src/index.mts` |
| Shared package-store library | `shared/package-store/service.mts` |

## Monorepo or Single Package

Monorepo-style repository. Evidence: Android Gradle modules plus separate Node package roots and shared TypeScript package-store code.

## CI/CD

Present. Evidence: `.github/workflows/ci.yml` runs Android Gradle checks, backend npm checks, package-store npm checks, npm audit, and conditional release endpoint validation.

## Key Config Files Found

| File | Purpose |
|---|---|
| `settings.gradle.kts` | Android module list |
| `gradle/libs.versions.toml` | Android dependency versions |
| `.github/workflows/ci.yml` | CI commands |
| `backend/package.json` | Backend Node scripts |
| `Insight Package Store/package.json` | Package-store Node scripts |
| `core/llm/src/main/cpp/CMakeLists.txt` | Native runtime source selection |
| `core/network/build.gradle.kts` | Release package-store URL policy |

## Top-Level Directory Summary

| Path | Purpose |
|---|---|
| `app/` | Android shell |
| `core/` | Shared Android modules |
| `feature/` | Android feature modules |
| `backend/` | Versioned package-store API |
| `Insight Package Store/` | Standalone package-store service |
| `shared/` | Shared TypeScript package-store logic |
| `docs/` | Repository documentation and handoff package |

## Existing Markdown Gate Status

Complete. Every root Markdown file and every Markdown file under `docs/` that existed before `docs/next_updates.md` was created was read and updated or marked historical.

## Stalls or Failures During Inspection

| Command / Check | Result | Impact |
|---|---|---|
| PowerShell repository size estimate excluding generated folders | Timed out after 120 seconds | Repo size was not recorded by that command; documentation continued with targeted inspection |
| Backend `npm test` | Passed 22/22 on 2026-05-14 | Confirms backend build and Node tests after docs creation |
| Package Store `npm test` | Passed 26/26 on 2026-05-14 | Confirms package-store build and Node tests after docs creation |
| Full Gradle and device test suite | Not run during this documentation-only pass | Runtime status is documented as unverified where no current test result exists |

## Active Blockers

| Blocker | Impact | Next Action |
|---|---|---|
| Dirty pre-existing source tree | Cannot separate user work from docs by simple status alone | Review source diffs before changing code |
| Archive map rendering not end-to-end verified | Offline archive map feature cannot be marked release-ready | Complete TASK-004 from `docs/next_updates.md` |

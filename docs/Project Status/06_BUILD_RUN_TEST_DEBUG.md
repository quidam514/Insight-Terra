# Build, Run, Test, and Debug Guide

## Environment Assumptions

| Requirement | Evidence | Notes |
|---|---|---|
| JDK 17 | `.github/workflows/ci.yml`, `BUILD.md` | CI uses Temurin 17 |
| Android SDK API 36 | `app/build.gradle.kts`, module Gradle files | `compileSdk = 36`, `targetSdk = 36` |
| Node 20 | `.github/workflows/ci.yml` | Backend and Package Store CI use Node 20 |
| npm | `package-lock.json`, package scripts | No pnpm/yarn lockfiles found |
| CMake 3.22.1 | `core/llm/build.gradle.kts` | Native bridge build |

## Install / Setup

| Command | Purpose | Notes |
|---|---|---|
| `. ./scripts/setup-android-build-env.sh` | Configure Android build environment on POSIX shell | From `BUILD.md` and CI |
| `npm ci` in `backend` | Install backend dependencies | From `backend/package.json` workflow |
| `npm ci` in `Insight Package Store` | Install package-store dependencies | From Package Store workflow |

## Build Commands

| Command | Purpose | Notes |
|---|---|---|
| `./gradlew :app:assembleDebug` | Build debug Android APK | From `BUILD.md` |
| `.\gradlew.bat :app:assembleDebug` | Windows PowerShell debug build | From `BUILD.md` |
| `./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=true` | Local fallback release validation | From `BUILD.md` and CI |
| `cd backend && npm run build` | Build backend TypeScript | From `backend/package.json` |
| `cd "Insight Package Store" && npm run build` | Build Package Store TypeScript | From package script |

## Run Commands

| Command | Purpose | Notes |
|---|---|---|
| `cd backend && npm run dev` | Backend dev server | `tsx watch src/server.ts` |
| `cd "Insight Package Store" && npm run start:dev` | Package Store dev server | Handles path with spaces |

## Test Commands

| Command | What It Tests | Notes |
|---|---|---|
| `./gradlew test` | Android JVM unit tests | Broad local test baseline |
| `./gradlew testFeatureSuite` | Feature module JVM tests | Root Gradle task |
| `./gradlew :feature:meshchat:testDebugUnitTest` | Mesh unit suite | Important transport regression suite |
| `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.OfflineTileReadersTest` | Offline tile reader/provider tests | Use for archive-map work |
| `./gradlew :app:connectedDebugAndroidTest` | Android instrumentation tests | Requires emulator/device |
| `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.annotation=com.vasyl.survivalai.RealDownloadTest` | Real package download instrumentation | Requires network/device |
| `cd backend && npm test` | Backend Node tests | `pretest` runs build; passed 22/22 on 2026-05-14 |
| `cd "Insight Package Store" && npm test` | Package Store tests | `pretest` runs build; passed 26/26 on 2026-05-14 |

## Lint / Format / Typecheck Commands

| Command | Purpose |
|---|---|
| `./gradlew lint` | Android lint |
| `./gradlew detekt` | Kotlin static analysis |
| `git diff --check` | Whitespace/diff check |
| `cd backend && npm audit --audit-level=high` | Backend high-severity audit |
| `cd "Insight Package Store" && npm audit --audit-level=high` | Package Store high-severity audit |
| `cd "Insight Package Store" && npm run verify:sources` | External package source verification |

## Targeted Verification Commands

| Change Area | Verification Command |
|---|---|
| App shell / startup | `./gradlew :app:testDebugUnitTest` |
| Onboarding | `./gradlew :feature:onboarding:testDebugUnitTest` |
| Chat | `./gradlew :feature:chat:testDebugUnitTest` |
| Maps | `./gradlew :feature:maps:testDebugUnitTest` |
| Core data | `./gradlew :core:data:testDebugUnitTest` |
| LLM runtime services | `./gradlew :core:llm:testDebugUnitTest` |
| Network/catalog client | `./gradlew :core:network:testDebugUnitTest` |
| Mesh | `./gradlew :feature:meshchat:testDebugUnitTest` |
| Backend | `cd backend && npm run build && npm test` |
| Package Store | `cd "Insight Package Store" && npm run build && npm test` |

## Debugging Common Failures

| Failure | Likely Cause | Fix Command or File |
|---|---|---|
| Release build fails requiring package URL | Missing `releasePackStoreBaseUrl` and fallback flag | Use `-PallowEmbeddedPackStoreReleaseFallback=true` only for local fallback validation |
| Package Store path breaks in shell | Directory contains spaces | Quote `"Insight Package Store"` |
| Native runtime unavailable | llama.cpp source not found or unsupported device | Check `third_party/llama.cpp-b8565`, `LLAMA_CPP_SOURCE_DIR`, runtime preflight |
| Instrumentation tests fail immediately | No emulator/device | Start device or mark test blocked |
| Archive map claims are confusing | Partial implementation | Inspect `OfflineArchiveTileProvider`, `MapRenderCoordinator`, `packManifest.mts` |

## Stalled Command Handling

If a command appears stalled:

1. Stop only that command.
2. Record command, duration, and last output.
3. Continue with a smaller targeted command.
4. Add the stall to `audit-notes/repository_audit.md`.

Known stall in this documentation pass: recursive PowerShell repo-size scan timed out after 120 seconds.

## Clean / Reset Commands

| Command | Purpose | Warning |
|---|---|---|
| `./scripts/clean-workspace.sh --dry-run` | Preview generated-output cleanup | Safe preview |
| `./scripts/clean-workspace.sh` | Remove generated Gradle/npm/native/build outputs | Do not run if inspecting build artifacts |

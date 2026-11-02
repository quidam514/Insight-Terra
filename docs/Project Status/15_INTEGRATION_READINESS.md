# Integration and Implementation Readiness

This file tracks external services, native runtimes, and cross-module implementations that need extra verification before release decisions.

## Integration Status

| Integration | Service / Package | Status | Evidence | Remaining Work | Risk |
|---|---|---|---|---|---|
| Android package store client | OkHttp, app repository layer | Partial | `core/network`, `core/data/repository`, release fallback flags in Gradle | Verify release endpoint and real download flow | Release builds can ship without a valid source if fallback is misused |
| Node package store API | Fastify, shared package-store service | Integrated for local tests | `shared/package-store/service.mts`, `backend/src`, `Insight Package Store/src` | Keep backend and package-store route parity tests passing | Route drift breaks clients |
| Offline archive maps | MapLibre, MBTiles, PMTiles, OkHttp | Partial | `OfflineArchiveTileProvider.kt`, `OfflineTileReaders.kt`, `OfflineTileReadersTest.kt` | Wire provider into render coordinator and publish real archive entries | UI can appear to support archive maps before rendering works |
| MapLibre runtime | MapLibre Android 13.0.1 | Partial | `feature/maps`, `core/common`, map readiness gates | Device rendering and lifecycle tests need current verification | Blank or stale maps on device |
| Native LLM runtime | llama.cpp / JNI | Partial | `core/llm/build.gradle.kts`, `core/llm/src/main/cpp/CMakeLists.txt`, `NativeLlamaEngine.kt` | Verify real GGUF smoke on device | Chat may fall back to unavailable native runtime |
| Mesh chat transport | Nearby Connections / foreground service | Partial | `feature/meshchat`, `core/data/repository/MeshRepository.kt`, `SurvivalApp.kt` | Physical multi-device verification | Simulated coverage may miss transport behavior |
| ZIM knowledge vault | Kiwix/ZIM-style archive metadata | Partial | `VaultRepository.kt`, package manifest source options | Add article extraction/search before claiming full knowledge retrieval | RAG can format metadata without article content |
| CI release build | GitHub Actions | Integrated with conditions | `.github/workflows/ci.yml` | Verify live release endpoint via conditional job | Release validation can be skipped without env configuration |

## Status Definitions

| Status | Meaning |
|---|---|
| Planned | Evidence exists in config, docs, comments, or manifests, but active code is not wired |
| Partial | Some code exists, but wiring or verification is incomplete |
| Integrated | Code path exists and has repository verification |
| Broken | Current evidence shows the path fails |

## Integration Work Required

### Integration: Offline Archive Maps

#### Current Evidence

`feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProvider.kt` and `OfflineTileReaders.kt` exist, and `OfflineTileReadersTest.kt` verifies tile-reader behavior. Current docs and source scans did not confirm provider wiring into `MapRenderCoordinator`.

#### Required Implementation Steps

1. Inspect `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`.
2. Add archive source selection only where catalog entries expose verified archive metadata.
3. Add tests that fail when archive metadata exists but the provider is not used.
4. Add or update catalog entries in `shared/package-store/catalog/packManifest.mts` only after fixture archives exist.
5. Run `./gradlew :feature:maps:testDebugUnitTest`.

#### Required Environment Variables

| Variable | Purpose | Where to Set |
|---|---|---|
| None confirmed for local archive rendering | Archive metadata comes from package manifests and installed pack files | Not applicable |

#### Verification

`./gradlew :feature:maps:testDebugUnitTest`

#### Failure Modes

- Archive metadata exists but render coordinator still uses style-only fallback.
- Catalog lists archive packs that are not actually available.
- Device renders a blank map when an archive file is missing or unreadable.

### Integration: Release Package Store

#### Current Evidence

`.github/workflows/ci.yml` runs backend and package-store tests, and `core/network/build.gradle.kts` requires HTTPS release configuration unless embedded fallback is explicitly allowed.

#### Required Implementation Steps

1. Confirm `RELEASE_PACK_STORE_BASE_URL` points to a reachable HTTPS endpoint.
2. Run backend tests with `npm test` from `backend`.
3. Run package-store tests with `npm test` from `Insight Package Store`.
4. Run Android release assembly with release fallback disabled.
5. Run a real-device package download smoke before release sign-off.

#### Required Environment Variables

| Variable | Purpose | Where to Set |
|---|---|---|
| `RELEASE_PACK_STORE_BASE_URL` | HTTPS package-store endpoint for release builds | CI or local shell |
| `RELEASE_STORE_FILE` | Android signing keystore path | CI secure variable or local Gradle property |
| `RELEASE_STORE_PASSWORD` | Android keystore password variable | CI secure variable or local Gradle property |
| `RELEASE_KEY_ALIAS` | Android signing key alias | CI secure variable or local Gradle property |
| `RELEASE_KEY_PASSWORD` | Android key password variable | CI secure variable or local Gradle property |

#### Verification

`./gradlew :app:assembleRelease :app:lintRelease -PallowEmbeddedPackStoreReleaseFallback=false`

#### Failure Modes

- Release build fails because HTTPS endpoint is missing.
- CI passes with embedded fallback enabled while release traffic is unverified.
- Download smoke test is skipped on real hardware.

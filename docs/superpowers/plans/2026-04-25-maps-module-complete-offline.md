# Maps Module Complete Offline Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is a historical staged plan. Some archive-boundary pieces are now present in code, but the broader plan is not complete. Do not execute unchecked boxes without reconciling current source and `docs/next_updates.md`.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Develop the existing maps module into a more complete offline map solution while preserving every current feature.

**Architecture:** Keep the current package-store, `MapsViewModel`, `OfflineMapPanel`, and `MapRenderCoordinator` architecture. Add capability metadata, fallback/runtime robustness, route replay alignment, and staged file extractions instead of replacing the map stack.

**Tech Stack:** Kotlin, Android Compose, MapLibre Android SDK, package-store repositories, Robolectric/JUnit4, Gradle.

---

## File Structure

- Modify `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt` for accepted map upload extensions.
- Modify `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/OfflineMapPackModels.kt` for additive map capability metadata.
- Modify `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt` for archive boundary validation and topography capability detection.
- Modify `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt` for inspector regression coverage.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRuntimeModels.kt` and `OfflineMapPackResolver.kt` to carry capability metadata into runtime.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt` for fallback blocking behavior and follow keys.
- Modify `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsOverlayLogicTest.kt` for fallback/follow policy tests.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapNavigationReplay.kt` for route-geometry replay.
- Modify `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapNavigationReplayTest.kt` for replay regression coverage.
- Later extraction-only tasks create focused files such as `MapsUiState.kt`, `MapViewportPolicy.kt`, `MapPipelineStatus.kt`, `OfflineMapPanel.kt`, `MapContextSummaries.kt`, and bottom-sheet presenter/model files.

### Task 1: Archive Input Boundary And Topography Metadata

- [ ] Add failing tests that `.mbtiles` and `.pmtiles` are accepted by `PackUploadType.Maps.allowedExtensions` while direct archive inspection remains invalid with actionable validation.
- [ ] Add failing tests that a local style with `raster-dem`, `hillshade`, and contour/source-layer naming sets topography capability flags.
- [ ] Implement additive `OfflineMapCapabilities` metadata and carry it through descriptors/runtime models.
- [ ] Keep archive renderability false until there is a mounted archive resource pipeline.
- [ ] Run focused core data tests and commit.

### Task 2: Nonblocking Fallback Grid And Overlay Runtime State

- [ ] Add failing tests showing `StyleLoadFailed` and `TileSourceFailed` do not show a blocking overlay when supporting overlays are available.
- [ ] Adjust `shouldShowBlockingMapOverlay` and status text to treat fallback grid plus overlays as usable degraded mode.
- [ ] Preserve blocking behavior for invalid packs with no usable overlay/grid context.
- [ ] Run focused maps overlay/status tests and commit.

### Task 3: Follow Mode Runtime Robustness

- [ ] Add/adjust tests for follow viewport behavior when heading-up or navigation target changes require immediate recenter/bearing update.
- [ ] Add `headingUp` and active navigation target identity/coordinates to the relevant `LaunchedEffect` keys.
- [ ] Keep current GPS movement thresholds and overlay overview preservation behavior.
- [ ] Run focused maps overlay tests and commit.

### Task 4: Route Replay Follows Rendered Geometry

- [ ] Add failing tests where replay is seeded with route points and advances toward the next route point before the final target.
- [ ] Add optional route point support to `NavigationReplayState` and `beginNavigationReplay`.
- [ ] Update `advanceNavigationReplay` and `toUi` to compute progress along remaining route geometry.
- [ ] Keep direct-to-target replay as fallback when no route points are supplied.
- [ ] Run focused navigation replay tests and commit.

### Task 5: Structural Extraction Without Behavior Changes

- [ ] Move `MapsUiState` and `RegionalMapDownloadUiState` into `MapsUiState.kt`.
- [ ] Move render-state reducer helpers into `MapRenderStateReducer.kt`.
- [ ] Move viewport/follow policies into `MapViewportPolicy.kt`.
- [ ] Move pipeline status helpers into `MapPipelineStatus.kt`.
- [ ] Move bottom-sheet models/presenter logic into focused files, leaving composables in `MapsBottomSheet.kt`.
- [ ] Run focused tests after each extraction and commit each slice.

### Task 6: Runtime Helper Extraction Without Behavior Changes

- [ ] Move `OfflineMapPanel` into `OfflineMapPanel.kt`.
- [ ] Move MapLibre source/layer construction helpers into `MapStyleSources.kt`.
- [ ] Move context-summary builders into `MapContextSummaries.kt`.
- [ ] Keep `MapsScreen.kt` as route/ViewModel entry and public screen binding.
- [ ] Run focused maps tests and commit each slice.

### Task 7: Final Verification

- [ ] Run `./gradlew --no-daemon :core:data:testDebugUnitTest`.
- [ ] Run `./gradlew --no-daemon :feature:maps:testDebugUnitTest`.
- [ ] Run `./gradlew --no-daemon :app:assembleDebug`.
- [ ] Inspect `git status --short` and commit remaining verified changes.

## Self-Review

- The plan keeps the current maps module and all current features.
- Archive formats are accepted at input boundaries but not falsely marked renderable.
- Topography support is represented as validation/runtime metadata and style-defined rendering, not a replacement renderer.
- Navigation improvements preserve synthetic offline preview fallback.
- Refactoring is staged after behavior fixes and avoids feature removal.

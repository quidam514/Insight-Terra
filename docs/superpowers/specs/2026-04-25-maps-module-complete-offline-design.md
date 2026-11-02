# Maps Module Complete Offline Design

## Current Status Notice

Status date: 2026-05-14. This design is partly superseded by current archive metadata and tile-reader work. It still correctly requires validation before claiming archive formats are renderable.

## Purpose

Develop the existing maps module into a complete offline map experience without replacing current features. The hardened MapLibre/offline-pack work remains an additive foundation: existing overlays, tactical grid fallback, saved places, tracks, mesh overlays, navigation preview, route simulation, diagnostics, regional downloads, import/export, and package-store lifecycle must keep working while basemap, topography, and runtime robustness improve.

## Scope

- Preserve the existing `feature:maps` module, routes, `MapsViewModel` public API, package-store flows, MapLibre renderer, and UI affordances.
- Add support metadata and validation for offline topographic styles: contours, hillshade, terrain/DEM, landcover, water, roads, and local tile/source references.
- Make archive formats (`.mbtiles`, `.pmtiles`) acceptable map-package inputs at the package boundary, while only marking them renderable when the app has a concrete MapLibre render path.
- Improve runtime fallback so style/tile failures do not unnecessarily block usable grid and overlay operation.
- Improve navigation correctness inside the existing offline preview model: label synthetic routing honestly, keep route replay aligned with route geometry, and keep follow mode responsive to heading/navigation changes.
- Refactor only in behavior-preserving stages that extract focused models, policies, presenters, runtime helpers, and controllers from large files.

## Architecture

The module keeps its current architecture: package-store-backed map packs feed `MapPackLifecycleManager`, `OfflineMapPackResolver` converts lifecycle state into `MapPackRuntime`, `MapsViewModel` exposes a stable `MapsUiState`, and `MapRenderCoordinator` owns MapLibre side effects. Additions happen at these boundaries instead of introducing a replacement map stack.

Validation becomes more descriptive. `OfflineMapValidationDescriptor` records capability flags for topography and local basemap content. Existing style-bundle rendering remains the primary render path. Archive packs are allowed through import/download classification, but remain non-renderable with actionable validation until a mounted archive tile source is implemented.

Runtime behavior becomes more fault-tolerant. If an active basemap has style/tile errors but fallback grid plus overlays remain usable, the UI should show warning/diagnostic state rather than a blocking overlay. Persistent runtime failures still report through lifecycle management and diagnostics.

Navigation remains offline-first. Current synthetic route previews are preserved as an offline bearing/preview fallback. Replay should follow the selected rendered route points when available, then fall back to direct-to-target motion. Future graph routing can be added behind the same route snapshot boundary without replacing current UI.

## Data Flow

1. Package store and user imports accept supported map packages, including style bundles, GeoJSON overlays, and archive files.
2. Inspector validates local/offline style resources, classifies topographic capabilities, and reports warnings/errors without changing valid existing packs.
3. Resolver carries validation metadata into `MapPackRuntime` and diagnostics.
4. Compose screen passes stable runtime inputs to `MapRenderCoordinator`.
5. Coordinator loads style bundles, overlays, navigation layers, saved places, mesh layers, and fallback grid in the current order.
6. Runtime failures update diagnostics and only block interaction when there is no usable fallback map surface.

## Error Handling

- Remote style, glyph, sprite, tile, and source URLs stay invalid for offline packs unless explicitly rewritten to local resources.
- Archive packs that cannot be rendered produce clear validation errors instead of silent activation.
- Topography capability detection is additive and warning-based unless a referenced local resource is missing.
- Missing glyphs/sprites/tile failures surface in diagnostics without hiding overlays when fallback rendering is active.
- GPS follow outside a pack should avoid hard dead-ends where possible by keeping grid/overlay operation available and showing diagnostics.

## Testing

- Unit tests for map import extension support and archive validation boundaries.
- Unit tests for topography capability detection from style sources/layers.
- Unit tests for nonblocking fallback/grid/overlay behavior on style and tile errors.
- Unit tests for follow effect policy keys where pure helper coverage is possible.
- Unit tests for navigation replay following route geometry.
- Existing `:feature:maps:testDebugUnitTest`, `:core:data:testDebugUnitTest`, and app assembly remain final verification after staged fixes.

## Refactoring Strategy

Refactor after behavior guards exist. Extract pure policies first, then UI presenters, then renderer helpers, then ViewModel controllers. Each extraction must keep public API and tests stable. Do not delete legacy or hidden features during cleanup; move/quarantine them only when needed.

## Out Of Scope For This Pass

- Replacing MapLibre with another renderer.
- Dropping tactical grid, overlays, navigation preview, route simulation, saved places, mesh, or downloader features.
- Claiming `.mbtiles`/`.pmtiles` renderability without an implemented MapLibre archive tile-source pipeline.
- Online routing or donor navigation UI replacement.

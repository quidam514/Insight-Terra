# Maps Complete Offline Rendering Design

## Current Status Notice

Status date: 2026-05-14. This design describes the intended complete archive-rendering state. Current code has some archive metadata, reader, provider, and test pieces, but package-store basemap publication and renderer registration are not confirmed.

## Purpose

Complete the existing offline maps module without replacing or downgrading the MapLibre-first implementation that is already in place. The new work makes production downloadable basemaps visible through the package store and enables archive-backed offline basemap rendering as a supplement to the existing style-bundle, GeoJSON overlay, tactical grid, saved-place, mesh, route preview, route replay, diagnostics, and Chat handoff flows.

## Scope

- Preserve `feature:maps`, `MapsViewModel`, `OfflineMapPackResolver`, `MapRenderCoordinator`, package-store install flows, tactical grid fallback, generated boundary overlays, saved locations, tracks, mesh overlays, route preview, replay, diagnostics, and map-to-Chat attachments.
- Add production region-scale basemap entries as separate package-store map packs instead of changing the existing `maps-geofabrik-regional-extracts` boundary-overlay catalog.
- Make MapLibre style bundles, MBTiles, and PMTiles catalog entries visible as offline basemap choices when the app can validate and render them.
- Implement archive rendering through a narrow local tile pipeline that feeds MapLibre tile requests from installed offline archives.
- Keep validation strict: archive packs are renderable only when the archive exists, the style/source metadata can be resolved, and the runtime has a supported local request path.
- Keep generated GeoJSON boundary packages as supporting overlays, not primary basemaps.

## Prior Context To Preserve

- `2cd8591 surface mesh contacts and map telemetry` added mesh overlay and map telemetry integration.
- `61ebf39 document maps hardening design` and `14db6ea plan maps hardening implementation` defined the hardened MapLibre basemap/overlay direction.
- `746a12c`, `a853241`, `143e874`, `d80f2dd`, `b48ae14`, `edeec02`, and `045b6be` incrementally hardened validation, surfaced direct basemap downloads, refreshed overlays on content changes, fixed late location activation, kept attribution visible, and classified offline map capabilities.
- `ad9c49b harden offline maps module` landed the latest committed hardening work, including saved-location integrity, invalid sidecar filtering, stale GPS cleanup, follow-mode context refresh, and structured map-to-Chat handoff.
- The historical `8b57820 plan complete offline maps module` required the hardened updates to be additive, not a replacement for the broader offline maps module.

## Architecture

The package-store catalog remains the source of downloadable map options. Full basemaps are top-level `maps` packages with `direct_download` delivery. Boundary overlays remain in the existing external `maps-geofabrik-regional-extracts` catalog and continue to generate GeoJSON payloads through the current overlay pipeline.

The install lifecycle remains unchanged: package-store downloads enter `PacksRepository`, map packs are validated by `OfflineMapPackInspector`, active-capable packs are managed by `MapPackLifecycleManager`, and `OfflineMapPackResolver` converts selected pack state into `MapPackRuntime` for the renderer.

Archive rendering adds one new runtime seam. Archive-backed packs carry an archive path and an archive tile URL template in validation/runtime descriptors. `MapRenderCoordinator` registers an offline archive tile provider before loading the MapLibre style. The provider handles only a reserved local tile host and delegates all other requests to the normal MapLibre networking path. This keeps global networking side effects narrow and avoids replacing the existing MapLibre host.

## Components

- `shared/package-store/catalog/packManifest.mts`: add production basemap entries as separate top-level direct-download map packs for style-bundle, MBTiles, and PMTiles payloads.
- `core/network/.../EmbeddedPackageStoreCatalog.kt`: mirror supported production basemap metadata for offline package-store fallback.
- `feature/maps/.../MapsRegionalCatalogRepository.kt`: broaden direct basemap detection from style bundles to supported archive formats once rendering exists.
- `core/common/.../OfflineMapPackModels.kt`: carry archive metadata and capability metadata in `OfflineMapValidationDescriptor` without breaking existing style/overlay fields.
- `core/common/.../PackModels.kt`: accept `.mbtiles` and `.pmtiles` at the map import boundary.
- `core/data/.../OfflineMapPackInspector.kt`: validate direct archives, archive-in-style-bundle directories, style references, sidecar overlays, bounds, zoom, and topographic capabilities.
- `feature/maps/.../OfflineMapPackResolver.kt` and `MapRuntimeModels.kt`: resolve archive metadata into `MapPackRuntime` and include it in reload identity.
- `feature/maps/.../OfflineArchiveTileProvider.kt`: provide a narrow reserved-host tile request pipeline.
- `feature/maps/.../MbtilesTileReader.kt`: read MBTiles metadata and tile blobs with XYZ-to-TMS conversion support.
- `feature/maps/.../PmtilesTileReader.kt`: read PMTiles metadata and tile blobs through a bounded local reader implementation.
- `feature/maps/.../MapRenderCoordinator.kt`: register archive providers before style load and unregister stale archive handles on pack switches or detach.

## Data Flow

1. The package store exposes direct-download style-bundle, MBTiles, and PMTiles basemap packs alongside the existing boundary-overlay catalog.
2. Maps downloader surfaces those packs as offline basemap options with clear labels and warnings.
3. Download/install stores the selected pack through the existing package lifecycle.
4. `OfflineMapPackInspector` validates the installed payload and records style, overlay, archive, bounds, zoom, and capability metadata.
5. `MapPackLifecycleManager` marks only validated primary packs as active-capable.
6. `OfflineMapPackResolver` creates `MapPackRuntime` with style JSON and archive tile template metadata.
7. `MapRenderCoordinator` registers the offline archive provider, loads the MapLibre style, and layers saved places, tracks, mesh, generated overlays, and route/navigation overlays exactly as before.

## Error Handling

- Missing or corrupt archive files produce invalid pack descriptors with actionable errors.
- Unsupported remote style, glyph, sprite, tile, and source URLs remain invalid for offline packs unless explicitly rewritten to local resources or the reserved archive tile URL.
- Archive tile requests are limited to a reserved local host and registered pack ids; path traversal and arbitrary file reads are rejected.
- MBTiles Y-coordinate scheme is handled explicitly so MapLibre XYZ requests can read common TMS-stored archives.
- PMTiles failures are reported as pack validation/runtime diagnostics rather than silent map blanking.
- Runtime tile failures keep tactical grid and supporting overlays usable when possible and surface diagnostics instead of blocking the entire map screen.

## Testing

- Package-store tests prove production basemap entries are present and do not alter the boundary-overlay catalog contract.
- Android embedded catalog tests prove fallback metadata matches the live catalog shape.
- Core data tests cover direct `.mbtiles` and `.pmtiles` acceptance, archive style directory validation, missing archive rejection, preserved style-bundle validation, valid sidecar overlay exposure, malformed sidecar rejection, and topographic capability detection.
- Feature maps resolver tests cover archive metadata propagation and invalid archive runtime rejection.
- Tile reader tests cover MBTiles metadata, XYZ-to-TMS lookup, MIME detection, missing tiles, PMTiles header/index lookup, and malformed archive failures.
- Runtime tests cover reserved-host interception, delegation of non-archive requests, pack switch cleanup, and reload key changes when archive identity changes.
- Existing `:core:data:testDebugUnitTest`, `:feature:maps:testDebugUnitTest`, and `:app:assembleDebug` remain the final verification baseline.

## Out Of Scope

- Replacing MapLibre or reintroducing Organic Maps.
- Removing tactical grid fallback, generated overlays, saved locations, tracks, mesh overlays, navigation preview, replay, diagnostics, downloader flows, import/export, or map-to-Chat handoff.
- Online routing, donor drop-in navigation UI, speech/navigation services, or donor marker-view overlays.
- Claiming production data publication for regions whose payload URLs/checksums are not present in the package-store manifest.

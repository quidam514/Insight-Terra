# Maps Hardening And Basemap Support Design

## Current Status Notice

Status date: 2026-05-14. This design is historical context. It predates current in-progress archive reader/provider code, so verify current `feature/maps` source before treating any archive-rendering statement as current.

## Purpose

Harden the current MapLibre maps module and make production offline basemaps real, while preserving the existing offline-first package-store architecture. Boundary overlay downloads remain overlays; primary basemaps must be style-bundle packs that the app can validate, install, activate, and render through MapLibre.

## Scope

- Keep MapLibre as the only active maps runtime.
- Add first-class offline style-bundle basemap support through package metadata and existing pack install lifecycle.
- Keep generated geoBoundaries packages as supporting boundary overlays, not active primary maps.
- Fix concrete runtime gaps found during review: late permission location activation, stale overlay reload keys, and attribution visibility.
- De-emphasize or reject MBTiles/PMTiles as renderable primary packs unless a concrete MapLibre render path exists in this pass.

## Architecture

The app continues to use package-store-backed map packs as the source of truth. A renderable basemap pack is a local bundle with a style JSON file and only local or relative resource references. `OfflineMapPackInspector` validates the bundle and records enough metadata for `MapPackLifecycleManager` to mark it as an active-capable primary map. Generated GeoJSON boundary packs continue to install as `GeoJsonOverlay` and appear through `supportingOverlayPacks`.

The MapLibre runtime remains centered on `MapRenderCoordinator`. The coordinator should load active style-bundle basemaps, layer saved places, tracks, mesh overlays, navigation, and generated boundary overlays above them, and fall back to the tactical grid only when no primary basemap is active.

## Data Flow

1. Package store exposes map source options with explicit basemap-vs-overlay semantics.
2. Download/install validates payload type and local style references.
3. Primary style-bundle basemaps can become `selectedMapPackId` and active map packs.
4. Boundary overlays install as non-primary supporting overlays.
5. Runtime reload keys include content fingerprints so updated overlays refresh even when ids and feature counts stay stable.

## Error Handling

- Invalid style bundles fail install with actionable errors instead of entering a misleading ready state.
- Remote style, tile, sprite, or glyph references are rejected for offline packs unless explicitly supported by a local transform.
- Unsupported MBTiles/PMTiles packs are not advertised as renderable primary maps.
- Location permission granted after the map is already loaded activates the MapLibre location component without requiring a screen reload.

## Testing

- Unit tests for map pack classification, style-bundle validation, and overlay-vs-basemap activation rules.
- Unit tests for late location-component activation policy.
- Unit tests for overlay reload fingerprint behavior.
- Existing feature maps tests and app assembly remain the final verification baseline.

## Out Of Scope

- Donor MapLibre `OfflineManager` region database import/export.
- Online routing, rerouting, speech, and donor drop-in navigation UI.
- Native PMTiles/MBTiles rendering unless a supported MapLibre resource pipeline is added later.

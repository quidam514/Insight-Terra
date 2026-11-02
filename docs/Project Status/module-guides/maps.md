# Module Guide: Maps

## Purpose

The maps feature displays map content, installed map pack state, interchange overlays, and planned archive-backed offline tiles through MapLibre-related code.

## Current Status

Partial. Map UI and tests exist, MBTiles/PMTiles readers exist, but archive tile provider wiring into the render coordinator is not confirmed.

## Important Files

| Path | Purpose |
|---|---|
| `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt` | Coordinates map rendering behavior |
| `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProvider.kt` | Provides archive-backed tiles |
| `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineTileReaders.kt` | MBTiles and PMTiles reader logic |
| `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OfflineTileReadersTest.kt` | Tile reader unit coverage |
| `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsViewModelLifecycleIntegrationTest.kt` | Lifecycle-oriented maps coverage |

## Public Interfaces

- Maps Compose screen and view model.
- Installed map pack readiness surfaced to the app shell.
- Package-store map-source options.

## Internal Flow

1. Package metadata advertises map source options.
2. Data layer records installed map pack state.
3. Maps view model reads readiness and source selection.
4. Render coordinator configures MapLibre and tile sources.
5. Archive readers serve tiles when wired to a verified archive source.

## Dependencies

### Internal Dependencies

`core:common`, `core:data`, `core:network`, and shared package manifest definitions.

### External Dependencies

MapLibre, OkHttp, AndroidX lifecycle, Kotlin coroutines.

## Data and State

Maps consumes installed pack metadata and selected source options. It should not own package download lifecycle state.

## Known Failure Modes

- Source catalog and renderer can drift, causing a selectable source that does not render.
- Archive readers can pass unit tests while provider wiring remains absent.
- Device rendering can fail even when JVM tests pass.

## Safe Change Rules

The weak model MAY safely:

- Add focused tests around source selection.
- Update UI labels for existing state.
- Add guard logic for missing archive files.

## Forbidden Changes

The weak model must NOT:

- Publish new archive pack entries without test fixtures and render verification.
- Treat unit-reader coverage as proof of device rendering.
- Change map readiness gates without reviewing app shell and data layer.

## Verification Commands

```powershell
./gradlew :feature:maps:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Related Documentation

- `15_INTEGRATION_READINESS.md`
- `docs/offline/OFFLINE_CONTRACT.md`

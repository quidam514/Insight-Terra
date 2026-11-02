# Maps Complete Offline Rendering Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is the closest historical plan to the current in-progress archive-map work. Current code confirms archive metadata fields, OkHttp dependency, `OfflineArchiveTileProvider`, and tile readers, but shared package-store basemap entries and MapLibre renderer registration are not confirmed. Treat this plan as partial and continue only through `docs/next_updates.md`.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Complete offline maps by adding production basemap catalog entries and archive-backed MapLibre rendering without removing any existing maps behavior.

**Architecture:** Keep the current package-store, pack lifecycle, resolver, and `MapRenderCoordinator` architecture. Add direct basemap catalog entries, strict archive validation metadata, and a narrow offline archive tile provider that MapLibre can request through a reserved local URL template while existing style bundles and GeoJSON overlays continue unchanged.

**Tech Stack:** Kotlin, Android Compose, MapLibre Android SDK, OkHttp, Android SQLite, TypeScript package-store catalog, Robolectric/JUnit4, Node test runner.

---

## File Structure

- Modify `shared/package-store/catalog/packManifest.mts` for production map basemap entries.
- Modify `Insight Package Store/tests/index.test.ts` for package-store catalog coverage.
- Modify `core/network/src/main/java/com/vasyl/survivalai/core/network/repository/EmbeddedPackageStoreCatalog.kt` for Android embedded fallback catalog parity.
- Modify `core/network/src/test/java/com/vasyl/survivalai/core/network/repository/PackageStoreRepositoryMappingTest.kt` for fallback mapping coverage.
- Modify `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt` for `.mbtiles` and `.pmtiles` import extensions.
- Modify `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/OfflineMapPackModels.kt` for archive metadata on validation descriptors.
- Modify `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt` for archive validation and style tile-template rewriting.
- Modify `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt` for archive validation tests.
- Modify `feature/maps/build.gradle.kts` to add an explicit OkHttp dependency for the MapLibre archive request pipeline.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRuntimeModels.kt` for archive metadata in runtime packs.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolver.kt` for archive path/runtime validation.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt` for direct archive basemap downloader visibility.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt` so archive identity participates in reload keys.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt` to register and clear archive tile providers around style loads.
- Create `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProvider.kt` for reserved-host archive tile interception.
- Create `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MbtilesTileReader.kt` for MBTiles metadata/tile reads.
- Create `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/PmtilesTileReader.kt` for bounded PMTiles metadata/tile reads.
- Add tests in `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProviderTest.kt`, `MbtilesTileReaderTest.kt`, `PmtilesTileReaderTest.kt`, and update existing maps resolver/downloader tests.

### Task 1: Catalog Basemap Publication

**Files:**
- Modify: `shared/package-store/catalog/packManifest.mts`
- Modify: `Insight Package Store/tests/index.test.ts`
- Modify: `core/network/src/main/java/com/vasyl/survivalai/core/network/repository/EmbeddedPackageStoreCatalog.kt`
- Modify: `core/network/src/test/java/com/vasyl/survivalai/core/network/repository/PackageStoreRepositoryMappingTest.kt`

- [ ] **Step 1: Write catalog tests**

Add tests asserting new map packs exist and the boundary catalog remains unchanged:

```ts
test("package manifest exposes production offline basemap packs without replacing boundary overlays", () => {
    const mapPacks = packManifest.filter((pack) => pack.category === "maps");

    assert.ok(mapPacks.some((pack) => pack.id === "maps-basemap-ontario-style-2026-04"));
    assert.ok(mapPacks.some((pack) => pack.id === "maps-basemap-ontario-mbtiles-2026-04"));
    assert.ok(mapPacks.some((pack) => pack.id === "maps-basemap-ontario-pmtiles-2026-04"));
    assert.ok(mapPacks.some((pack) => pack.id === "maps-geofabrik-regional-extracts" && pack.deliveryMode === "external_catalog"));
});
```

- [ ] **Step 2: Run package-store tests and verify failure**

Run: `npm --prefix "Insight Package Store" test`

Expected: FAIL because the three production basemap pack ids do not exist yet.

- [ ] **Step 3: Add catalog entries**

Add three top-level direct-download map entries using `PACK_STORE_PUBLIC_BASE_URL`-compatible URLs or stable configured URLs. Use these ids:

```ts
"maps-basemap-ontario-style-2026-04"
"maps-basemap-ontario-mbtiles-2026-04"
"maps-basemap-ontario-pmtiles-2026-04"
```

Each entry must use `category: "maps"`, `deliveryMode: "direct_download"`, `providerLabel: "Insight Terra"`, tags containing `"Maps"`, `"Basemap"`, and format-specific tags.

- [ ] **Step 4: Mirror Android embedded fallback entries**

Add matching embedded manifest entries with the same ids, titles, `formatSpec`, delivery mode, provider label, tags, and source URL fields.

- [ ] **Step 5: Run package-store and network tests**

Run: `npm --prefix "Insight Package Store" test`
Expected: PASS.

Run: `./gradlew.bat :core:network:testDebugUnitTest --tests com.vasyl.survivalai.core.network.repository.PackageStoreRepositoryMappingTest`
Expected: PASS.

### Task 2: Common Archive Metadata And Import Boundary

**Files:**
- Modify: `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt`
- Modify: `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/OfflineMapPackModels.kt`
- Modify: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt`

- [ ] **Step 1: Write failing common/core tests**

Add assertions that map imports allow archives and descriptors can carry archive metadata:

```kotlin
@Test
fun `maps upload type accepts archive formats`() {
    assertTrue(PackUploadType.Maps.allowedExtensions.contains("mbtiles"))
    assertTrue(PackUploadType.Maps.allowedExtensions.contains("pmtiles"))
}

@Test
fun `validation descriptor carries archive tile template`() {
    val descriptor = OfflineMapValidationDescriptor(
        tileSourceType = MapTileSourceType.MBTILES,
        archivePath = "/packs/ontario.mbtiles",
        archiveTileTemplate = "https://insight-offline.local/tiles/pack/{z}/{x}/{y}",
        isRenderable = true,
    )

    assertTrue(descriptor.isPrimaryMapRenderable)
    assertEquals("/packs/ontario.mbtiles", descriptor.archivePath)
}
```

- [ ] **Step 2: Run tests and verify failure**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests com.vasyl.survivalai.core.data.repository.OfflineMapPackInspectorTest`
Expected: FAIL because archive extensions and descriptor fields are missing.

- [ ] **Step 3: Add archive fields**

Update `PackUploadType.Maps.allowedExtensions` to `setOf("geojson", "json", "zip", "mbtiles", "pmtiles")`.

Add to `OfflineMapValidationDescriptor`:

```kotlin
val archivePath: String? = null,
val archiveTileTemplate: String? = null,
```

- [ ] **Step 4: Run focused tests**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests com.vasyl.survivalai.core.data.repository.OfflineMapPackInspectorTest`
Expected: PASS after imports and field references compile.

### Task 3: Archive Validation And Style Rewriting

**Files:**
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt`
- Modify: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt`

- [ ] **Step 1: Write failing archive validation tests**

Add tests for direct and style-wrapped archives:

```kotlin
@Test
fun `inspect accepts direct mbtiles archive as primary renderable basemap`() {
    val archive = File(tempDir, "ontario.mbtiles").apply { writeBytes(minimalMbtilesBytes()) }

    val descriptor = inspectOfflineMapTarget(archive)

    assertTrue(descriptor.isRenderable)
    assertEquals(MapTileSourceType.MBTILES, descriptor.tileSourceType)
    assertEquals(archive.absolutePath, descriptor.archivePath)
    assertTrue(descriptor.resolvedStyleJson.orEmpty().contains("insight-offline.local"))
}

@Test
fun `inspect accepts style directory backed by pmtiles archive`() {
    val directory = tempStyleBundle("pmtiles-style")
    File(directory, "tiles.pmtiles").writeBytes(minimalPmtilesBytes())

    val descriptor = inspectOfflineMapTarget(directory)

    assertTrue(descriptor.isRenderable)
    assertEquals(MapTileSourceType.PMTILES, descriptor.tileSourceType)
    assertTrue(descriptor.archiveTileTemplate.orEmpty().contains("{z}/{x}/{y}"))
}
```

- [ ] **Step 2: Run tests and verify failure**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests com.vasyl.survivalai.core.data.repository.OfflineMapPackInspectorTest`
Expected: FAIL because archive files are still rejected.

- [ ] **Step 3: Implement validation**

Update `inspectLocalTarget()` to accept direct `.mbtiles` and `.pmtiles` files. Add archive discovery for directories. For direct archives, synthesize a minimal MapLibre style JSON with a raster source pointing at the reserved archive URL template. For style directories, rewrite archive-backed source `tiles` to the reserved template and keep sprite/glyph/local overlay validation unchanged.

- [ ] **Step 4: Run core data tests**

Run: `./gradlew.bat :core:data:testDebugUnitTest`
Expected: PASS.

### Task 4: Runtime Archive Models And Downloader Surfacing

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRuntimeModels.kt`
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolver.kt`
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt`
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolverTest.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsRegionalDownloaderLogicTest.kt`

- [ ] **Step 1: Write failing runtime/downloader tests**

Add tests asserting archive metadata is propagated and archive packs appear as basemap options:

```kotlin
@Test
fun `direct mbtiles map pack is exposed as a basemap option`() {
    val pack = mapPackStoreSummary(
        id = "maps-basemap-ontario-mbtiles-2026-04",
        formatSpec = "MBTiles",
        tags = listOf("Maps", "Basemap", "MBTiles"),
    )

    assertTrue(pack.isDirectOfflineBasemapPack())
}
```

- [ ] **Step 2: Run tests and verify failure**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsRegionalDownloaderLogicTest --tests com.vasyl.survivalai.feature.maps.OfflineMapPackResolverTest`
Expected: FAIL because archive metadata is not in `MapPackRuntime` and direct basemap detection only accepts style bundles.

- [ ] **Step 3: Add runtime fields and direct archive detection**

Add `archivePath` and `archiveTileTemplate` to `MapPackRuntime`. Populate them from `OfflineMapValidationDescriptor` in `OfflineMapPackResolver`. Broaden `isDirectOfflineBasemapPack()` to accept `formatSpec` or tags containing `style`, `mbtiles`, or `pmtiles` plus `Basemap`.

- [ ] **Step 4: Run feature maps focused tests**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsRegionalDownloaderLogicTest --tests com.vasyl.survivalai.feature.maps.OfflineMapPackResolverTest`
Expected: PASS.

### Task 5: Offline Archive Tile Provider

**Files:**
- Modify: `feature/maps/build.gradle.kts`
- Create: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MbtilesTileReader.kt`
- Create: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/PmtilesTileReader.kt`
- Create: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProvider.kt`
- Create: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MbtilesTileReaderTest.kt`
- Create: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/PmtilesTileReaderTest.kt`
- Create: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OfflineArchiveTileProviderTest.kt`

- [ ] **Step 1: Write failing tile reader/provider tests**

Test MBTiles lookup, PMTiles lookup, reserved-host handling, and delegation for non-reserved URLs.

- [ ] **Step 2: Run tests and verify failure**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MbtilesTileReaderTest --tests com.vasyl.survivalai.feature.maps.PmtilesTileReaderTest --tests com.vasyl.survivalai.feature.maps.OfflineArchiveTileProviderTest`
Expected: FAIL because the classes do not exist.

- [ ] **Step 3: Implement readers and provider**

Add `implementation(libs.okhttp)` to `feature/maps/build.gradle.kts`. Implement `MbtilesTileReader` with Android SQLite reads from `metadata` and `tiles`, including XYZ-to-TMS fallback. Implement `PmtilesTileReader` as a bounded reader for local PMTiles entries required by tests. Implement `OfflineArchiveTileProvider` as an OkHttp interceptor/factory that serves only `https://insight-offline.local/tiles/{packId}/{z}/{x}/{y}` and delegates all other requests.

- [ ] **Step 4: Run tile provider tests**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MbtilesTileReaderTest --tests com.vasyl.survivalai.feature.maps.PmtilesTileReaderTest --tests com.vasyl.survivalai.feature.maps.OfflineArchiveTileProviderTest`
Expected: PASS.

### Task 6: MapLibre Runtime Integration

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsOverlayLogicTest.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinatorStateTest.kt`

- [ ] **Step 1: Write failing runtime tests**

Add pure tests proving archive reload keys include `archivePath` and `archiveTileTemplate`, and archive-backed packs do not remove supporting overlays.

- [ ] **Step 2: Run tests and verify failure**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsOverlayLogicTest --tests com.vasyl.survivalai.feature.maps.MapRenderCoordinatorStateTest`
Expected: FAIL before archive identity and provider registration are wired.

- [ ] **Step 3: Register archive provider in coordinator**

Before loading an archive-backed style, register the active pack archive with `OfflineArchiveTileProvider` and call MapLibre `HttpRequestUtil.setOkHttpClient(...)` with the provider-aware client. Clear stale archive registrations on pack switch, detach, and destroy. Keep all existing overlay, saved-place, mesh, attribution, route, location, and diagnostics calls in place.

- [ ] **Step 4: Run maps unit tests**

Run: `./gradlew.bat :feature:maps:testDebugUnitTest`
Expected: PASS.

### Task 7: Final Verification And Documentation Update

**Files:**
- Modify: `docs/superpowers/plans/2026-04-26-maps-complete-offline-rendering.md`
- Modify: `Temp/Updates/update_maps.md`
- Modify: `Temp/Updates/update_maps_implementation_report.md`
- Modify: `Temp/Updates/update_maps_validation_report.md`

- [ ] **Step 1: Run all verification**

Run: `npm --prefix "Insight Package Store" test`
Expected: PASS.

Run: `./gradlew.bat :core:network:testDebugUnitTest :core:data:testDebugUnitTest :feature:maps:testDebugUnitTest :app:assembleDebug`
Expected: PASS.

- [ ] **Step 2: Update maps documentation**

Record implemented catalog entries, archive validation/rendering behavior, verification output, and remaining limitations. Do not claim external region data publication unless the manifest contains usable URLs and checksums.

- [ ] **Step 3: Inspect status**

Run: `git status --short`
Expected: only maps/package-store/doc changes from this implementation plus pre-existing unrelated mesh changes.

## Self-Review

- Spec coverage: package-store catalog, Android fallback, import boundary, validation, resolver, runtime provider, MapLibre integration, tests, docs, and final verification are all covered.
- Placeholder scan: no placeholder sections remain.
- Type consistency: archive metadata names are consistently `archivePath` and `archiveTileTemplate` across descriptor and runtime model tasks.
- Scope: this is one large pass by user request; tasks are ordered to protect existing behavior before runtime integration.

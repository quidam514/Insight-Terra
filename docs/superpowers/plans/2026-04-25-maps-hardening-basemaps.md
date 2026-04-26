# Maps Hardening And Basemap Support Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Harden the MapLibre maps module and make offline style-bundle basemaps installable/selectable while keeping boundary downloads as overlays.

**Architecture:** Keep the existing package-store and `MapPackLifecycleManager` pipeline. Tighten validation so only style bundles with local renderable resources become primary maps, expose direct-download basemap packs through the Maps downloader alongside external overlay catalogs, and fix runtime reload/location/attribution gaps in the current MapLibre host.

**Tech Stack:** Kotlin, Android Compose, MapLibre Android SDK, Robolectric/JUnit4, TypeScript shared package-store catalog.

---

## Current Dirty-Tree Status

- the current worktree already includes the planned basemap-hardening code changes in `OfflineMapPackInspector`, `MapsRegionalCatalogRepository`, `MapRuntimeModels`, `MapsScreen`, `MapRenderCoordinator`, and the matching test files
- the live continuation slice also adds saved-location integrity fixes, stale GPS fix cleanup, Home quick-action labeling, and explicit map-to-Chat handoff wiring
- this audit pass added PMTiles archive coverage, saved-location integrity coverage, and aligned the stale internal `MapsScreenContent` snapshot handoff with the active navigation content path
- review follow-up fixes prevent hidden corrupted saved-location rows from reserving visible titles, invalid `.geojson` sidecars from being exposed as overlays, and stale follow-mode context in the map coordinator
- fresh verification now passes for `:core:data:testDebugUnitTest`, `:feature:maps:testDebugUnitTest`, and `:app:assembleDebug`
- commit steps are intentionally recorded as deferred because no commit was requested in this pass

## File Structure

- Modify `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt` for stricter style-bundle and archive validation.
- Modify `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt` for inspector regression tests.
- Modify `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/MapPackLifecycleManagerTest.kt` for primary-vs-overlay activation coverage.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt` so direct-download map basemaps appear as installable downloader options.
- Modify `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsRegionalDownloaderLogicTest.kt` for direct basemap option behavior.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt` for overlay reload fingerprints and attribution UI.
- Modify `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsOverlayLogicTest.kt` for overlay key generation.
- Modify `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt` for late location activation.
- Modify `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/LocationComponentEnablementPolicyTest.kt` for activation decision coverage.

### Task 1: Inspector Basemap Validation

**Files:**
- Modify: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspectorTest.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt`

- [x] **Step 1: Add failing tests for valid style bundles and unsupported archives**

Add tests shaped like:

```kotlin
@Test
fun `inspect accepts local style bundle as primary renderable basemap`() {
    val bundle = tempStyleBundle("style-primary")

    val descriptor = inspectOfflineMapTarget(bundle)

    assertTrue(descriptor.isRenderable)
    assertTrue(descriptor.isPrimaryMapRenderable)
    assertEquals(MapTileSourceType.STYLE_BUNDLE, descriptor.tileSourceType)
    assertTrue(descriptor.resolvedStyleJson?.contains("file:") == true)
    bundle.deleteRecursively()
}

@Test
fun `inspect rejects mbtiles archive directory until renderer support exists`() {
    val bundle = tempStyleBundle("archive-primary")
    File(bundle, "offline.mbtiles").writeText("not-a-renderable-maplibre-source")

    val descriptor = inspectOfflineMapTarget(bundle)

    assertFalse(descriptor.isRenderable)
    assertTrue(descriptor.validationErrors.first().contains("MBTiles"))
    bundle.deleteRecursively()
}
```

Include `tempStyleBundle()` in this test file using the existing helper shape from `MapPackLifecycleManagerTest`.

- [x] **Step 2: Run tests and verify failure**

Run: `./gradlew :core:data:testDebugUnitTest --tests com.vasyl.survivalai.core.data.repository.OfflineMapPackInspectorTest`

Expected: the new MBTiles rejection test fails because the current inspector can still classify an otherwise valid style directory with `.mbtiles` as renderable.

- [x] **Step 3: Implement strict archive rejection**

In `inspectStyleFile`, before returning a renderable descriptor, reject unsupported archive-backed source types:

```kotlin
if (tileSourceType == MapTileSourceType.MBTILES || tileSourceType == MapTileSourceType.PMTILES) {
    return invalidDescriptor(
        error = "${tileSourceType.name} archives are not renderable until a MapLibre archive resource pipeline is available.",
        warnings = warnings + styleWarnings,
    )
}
```

- [x] **Step 4: Run tests and verify pass**

Run: `./gradlew :core:data:testDebugUnitTest --tests com.vasyl.survivalai.core.data.repository.OfflineMapPackInspectorTest`

Expected: PASS.

- [x] **Step 5: Commit deferred until explicitly requested**

No commit was created in this pass because the user did not request one.

### Task 2: Direct Basemap Options In Maps Downloader

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsRegionalDownloaderLogicTest.kt`

- [x] **Step 1: Add failing tests for direct-download map packs**

Add pure tests for helpers in `MapsRegionalDownloaderLogicTest.kt`:

```kotlin
@Test
fun `direct style bundle map pack is exposed as a basemap option`() {
    val pack = PackStoreSummary(
        id = "maps-style-bundle-ontario",
        title = "Ontario Offline Basemap",
        fileName = "ontario-style-bundle.zip",
        category = PackCategory.Maps,
        sizeBytes = 42L,
        description = "Local MapLibre style bundle.",
        formatSpec = "MapLibre style bundle",
        hardwareFit = "Storage bound",
        tags = listOf("Maps", "Basemap", "Style Bundle"),
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Insight Terra",
        sourceUrl = "https://example.test/ontario-style-bundle.zip",
    )

    val option = pack.toDirectBasemapOption()

    assertEquals(pack.id, option.id)
    assertEquals(pack.id, option.generatedPackId)
    assertEquals("Offline Basemaps", option.groupLabel)
    assertTrue(option.tags.contains("Basemap"))
}
```

- [x] **Step 2: Run tests and verify failure**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsRegionalDownloaderLogicTest`

Expected: FAIL because `toDirectBasemapOption()` does not exist.

- [x] **Step 3: Add helper functions and repository branching**

Add internal helpers:

```kotlin
internal fun PackStoreSummary.isDirectOfflineBasemapPack(): Boolean =
    category == PackCategory.Maps &&
        deliveryMode == PackStoreDeliveryMode.DirectDownload &&
        formatSpec.contains("style", ignoreCase = true) &&
        tags.any { it.equals("Basemap", ignoreCase = true) || it.equals("Style Bundle", ignoreCase = true) }

internal fun PackStoreSummary.toDirectBasemapOption(): MapSourceOptionSummary = MapSourceOptionSummary(
    id = id,
    generatedPackId = id,
    sourcePackId = id,
    title = title,
    regionLabel = "Basemap",
    groupLabel = "Offline Basemaps",
    fileName = fileName,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    providerLabel = providerLabel,
    downloadUrl = downloadUrl,
    sourceUrl = sourceUrl,
    tags = tags.distinct(),
    warning = "Full offline basemap style bundle. Installs as an active MapLibre basemap when validation passes.",
    sha256 = sha256,
)
```

Update `fetchCatalog()` to include external catalogs and direct basemap packs. Update `fetchOptions(sourcePackId)` to return `listOf(pack.toDirectBasemapOption())` when `sourcePackId` is a direct basemap pack; otherwise call `packageStoreRepository.fetchMapSourceOptions(sourcePackId)`.

- [x] **Step 4: Run tests and verify pass**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsRegionalDownloaderLogicTest`

Expected: PASS.

- [x] **Step 5: Commit deferred until explicitly requested**

No commit was created in this pass because the user did not request one.

### Task 3: Overlay Reload Fingerprints

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsOverlayLogicTest.kt`

- [x] **Step 1: Add failing pure test for overlay key changes**

Add a pure helper test:

```kotlin
@Test
fun `supporting overlay key changes when geometry changes with same feature count`() {
    val first = MapPackRuntime(packId = "overlay", displayName = "Overlay", storagePath = "/tmp/overlay.geojson", overlayPath = "/tmp/overlay.geojson", overlayFeatures = featureCollectionWithPoint(-79.0, 43.0), isRenderable = true)
    val second = first.copy(overlayFeatures = featureCollectionWithPoint(-80.0, 44.0))

    assertNotEquals(listOf(first).supportingOverlayReloadKey(), listOf(second).supportingOverlayReloadKey())
}
```

Use an existing `MapPackRuntime` constructor shape from maps tests and create `featureCollectionWithPoint()` locally.

- [x] **Step 2: Run test and verify failure**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsOverlayLogicTest`

Expected: FAIL because no fingerprint helper exists.

- [x] **Step 3: Implement fingerprint helper**

Move the inline `supportingOverlayKey` construction to a pure helper:

```kotlin
internal fun List<MapPackRuntime>.supportingOverlayReloadKey(): String = joinToString(separator = "|") { overlayPack ->
    listOf(
        overlayPack.packId,
        overlayPack.storagePath,
        overlayPack.overlayPath.orEmpty(),
        overlayPack.overlayFeatures?.toJson().orEmpty().hashCode().toString(),
    ).joinToString(":")
}
```

Use `remember(supportingOverlayPacks) { supportingOverlayPacks.supportingOverlayReloadKey() }` in `OfflineMapPanel`.

- [x] **Step 4: Run test and verify pass**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsOverlayLogicTest`

Expected: PASS.

- [x] **Step 5: Commit deferred until explicitly requested**

No commit was created in this pass because the user did not request one.

### Task 4: Late Location Permission Activation

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`
- Modify: `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/LocationComponentEnablementPolicyTest.kt`

- [x] **Step 1: Add failing test for activation action**

Add a policy enum and test target:

```kotlin
@Test
fun `permission granted after style load requests activation before enabling`() {
    val action = resolveLocationComponentAction(
        hasLocationPermission = true,
        isLocationComponentActivated = false,
    )

    assertEquals(LocationComponentAction.ActivateAndEnable, action)
}
```

- [x] **Step 2: Run test and verify failure**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.LocationComponentEnablementPolicyTest`

Expected: FAIL because `resolveLocationComponentAction` does not exist.

- [x] **Step 3: Implement action and reuse from coordinator**

Add:

```kotlin
internal enum class LocationComponentAction { Noop, Disable, ActivateAndEnable, Enable }

internal fun resolveLocationComponentAction(
    hasLocationPermission: Boolean,
    isLocationComponentActivated: Boolean,
): LocationComponentAction = when {
    !hasLocationPermission && !isLocationComponentActivated -> LocationComponentAction.Noop
    !hasLocationPermission -> LocationComponentAction.Disable
    !isLocationComponentActivated -> LocationComponentAction.ActivateAndEnable
    else -> LocationComponentAction.Enable
}
```

Keep `resolveLocationComponentEnabledState()` as a compatibility wrapper for existing tests. In `updateLocationComponent`, if action is `ActivateAndEnable`, call `activateLocationComponent(map.style ?: return)` before forcing the location update.

- [x] **Step 4: Run test and verify pass**

Run: `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.LocationComponentEnablementPolicyTest`

Expected: PASS.

- [x] **Step 5: Commit deferred until explicitly requested**

No commit was created in this pass because the user did not request one.

### Task 5: Attribution Visibility

**Files:**
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`

- [x] **Step 1: Implement minimal attribution-safe UI setting**

In MapLibre UI setup, stop disabling attribution. Keep logo compact if needed, but leave attribution enabled:

```kotlin
uiSettings.isAttributionEnabled = true
uiSettings.setAttributionMargins(16, 16, 16, 96)
```

- [x] **Step 2: Run maps unit tests**

Run: `./gradlew :feature:maps:testDebugUnitTest`

Expected: PASS.

- [x] **Step 3: Commit deferred until explicitly requested**

No commit was created in this pass because the user did not request one.

### Task 6: Final Verification

**Files:**
- No expected source edits unless verification exposes a bug.

- [x] **Step 1: Run targeted suites**

Run: `./gradlew :core:data:testDebugUnitTest :feature:maps:testDebugUnitTest`

Expected: PASS.

- [x] **Step 2: Run app assembly**

Run: `./gradlew :app:assembleDebug`

Expected: PASS.

- [x] **Step 3: Record final status**

Summarize commits, tests, and any remaining limitation. If a full production road/topographic dataset URL is not present in the package-store catalog, state that the implementation supports installable style-bundle basemaps and the bundled Toronto style bundle, while actual region-scale basemap payload publication remains a catalog/data-publishing task.

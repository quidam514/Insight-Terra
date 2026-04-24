# Maps Donor Integration Report

Last updated: 2026-04-18

## Scope

This pass audited the current Insight Terra maps stack against the Organic Maps donor implementation, integrated the strongest host-side patterns, and added a donor-backed native runtime bridge so the maps module can mount the Organic Maps engine behind the existing renderer seam.

Primary donor references reviewed:

- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/location/LocationHelper.java`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/routing/RoutingController.java`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/search/SearchEngine.java`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/bookmarks/data/BookmarkManager.java`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/downloader/MapManager.java`
- `Temp/organicmaps-master/android/app/src/main/java/app/organicmaps/widget/placepage/PlacePageController.java`

## Host Audit Summary

Before this change, Insight Terra maps already had:

- offline MapLibre rendering
- local pack validation and active-pack lifecycle selection
- GNSS tracking
- saved waypoints
- viewport persistence
- straight-line target overlay
- backtrack recording

Key gaps before this change:

- no donor-style place selection state
- no place-card action flow
- no integrated search-select-preview workflow
- no dropped-pin workflow from the map itself
- no route-mode preview layer in presentation state
- no generic navigation target for non-saved places
- no saved-place delete lifecycle

## Feature Matrix

| Capability | Insight Terra Before | Organic Maps Donor | Status After This Pass |
| --- | --- | --- | --- |
| Offline renderer mount and restore | Present but basic | Strong native controller flow | Improved with donor-backed native runtime bridge |
| Pack validation and activation | Present | Stronger regional downloader lifecycle | Kept host model, strengthened UX around active pack state |
| GNSS tracking | Present but simpler | Dynamic mode-aware refresh policy | Improved with host-side mode-aware sampling |
| Follow / recenter behavior | Present but weaker | Strong controller-based behavior | Improved |
| Place page / bottom sheet | Missing | Strong | Added host-native place card flow |
| Dropped pin from long press | Missing | Strong | Added |
| Search over map entities | Weak coordinate-only flow | Strong offline search engine | Improved within host scope for saved places and coordinates |
| Search recents | Missing | Present | Added host-side recent place history |
| Navigation target from arbitrary selected place | Missing | Present | Added |
| Navigation target restore after recreation | Missing | Present | Added for host-side arbitrary targets |
| Route preview states and route modes | Missing | Strong | Added host-native preview state |
| Turn-by-turn routed path | Missing | Strong native engine | Native route-building bridge added with lane/current-road/progress/speed-limit/elevation guidance |
| ETA metadata | Missing | Present | Added preview ETA |
| Bookmark save flow from selected place | Weak | Strong | Added |
| Bookmark edit flow | Missing | Strong | Added host-side form prefill and update path |
| Bookmark delete flow | Missing | Strong | Added |
| Track archive, rename, restore, and export | Missing | Strong | Added host-side saved track library for local trails |
| Track import/export | Missing | Strong | Partially added for backtrack GPX/GeoJSON import and GPX export |
| GPX/KML/KMZ/GeoJSON import | Missing | Strong | Partially added for GeoJSON, GPX, KML, and KMZ interchange |
| Bookmark categories / collections | Missing | Strong | Added host-side collections |
| Place actions to chat/share | Partial | N/A donor-specific | Improved with current location, place, navigation, trail, and snapshot attachments |
| Map-first floating controls | Present but basic | Strong | Improved |
| Selected-place rendering | Missing | Strong | Added |
| Navigation target rendering | Present but weak | Strong | Improved |
| Regional downloader workflow | Missing | Strong | Improved with host selector backed by donor-native region install, progress, cancellation, and refresh |

## Integrated In Code

- Added a host-side place selection model that supports:
  - saved places
  - current fix
  - dropped pins
  - search results
- Extracted the maps renderer behind a runtime engine contract so the current MapLibre path is no longer the only hardcoded runtime shape.
- Added a `:core:organicmaps` donor wrapper module that packages the Organic Maps Android SDK sources, resources, and native CMake target into the app build.
- Added app startup initialization for the donor runtime and runtime selection so the maps feature prefers the Organic Maps-backed engine when the native core initializes successfully.
- Added an Organic Maps runtime adapter that mounts donor `MapView` and `MapController` behind the existing `MapsRuntimeEngine` interface, including lifecycle forwarding, renderer readiness state, native recenter/zoom calls, viewport persistence, donor place-page selection bridging, manual-camera gesture detection for follow-mode handoff, donor long-press coordinate extraction for dropped-pin selection, donor offline search result bridging into the existing host search UI, native snapshot capture through the donor `SurfaceView`, and donor route construction plus active guidance for the current road, next road, lanes, completion percent, speed-limit/camera alerts, elevation profile facts, next-turn summary, and upcoming maneuver list for the active navigation target.
- Added a route preview model with drive, cycle, hike, and walk modes.
- Added a search workflow for saved places plus coordinate entry.
- Added persistent recent-place history for search selections.
- Added dropped-pin selection through map long press.
- Added a place card with actions for:
  - navigate
  - attach to chat
  - save
  - clear
- Added a host-side regional map selector that can load published source groups, show in-progress download state, and directly install a selected regional download.
- Added a donor-native regional downloader source backed by Organic Maps `MapManager`, including native region listing, status-aware install/update, progress callbacks, cancellation, and post-install refresh through the existing regional selector UI.
- Added selected-place rendering separate from the active navigation target.
- Added generic navigation target support for non-saved places.
- Added persisted restore for non-saved navigation targets across viewmodel recreation.
- Added saved-place deletion through repository and DAO support.
- Added mode-aware GNSS tracking policies so passive, follow, and navigation states request different update cadences.
- Added bookmark collections with local persistence, saved-place filtering, and interchange support for category metadata.
- Added bookmark edit/update flow by prefilling the existing form from a saved place and writing updates back through the repository.
- Added a local saved-track library so the active trail can be archived, listed, restored, and deleted without leaving the maps module.
- Added inline saved-track rename workflow so local tracks are editable after archive/import.
- Added track-focus viewport behavior so importing or loading a trail recenters the map and disables GPS follow for manual review.
- Added workflow glue so imported trails auto-archive, saved tracks can export directly, and location context includes saved-track inventory.
- Added navigation, trail, and tactical-sector brief attachment actions so the active target, active backtrack path, archived saved tracks, and current map sector can be sent into Chat through the shared attachment workflow.
- Added location-context support for arbitrary navigation targets so dropped-pin navigation state is visible outside the maps screen.
- Added backtrack trail import/export with GPX and GeoJSON parsing plus GPX export.
- Added saved-place import/export flow with parser coverage for:
  - GeoJSON
  - GPX
  - KML
  - KMZ
  - GeoJSON export

## Architecture Decisions

- Insight Terra remains the host product and state owner.
- Organic Maps controller patterns were adapted into host-side Kotlin state instead of embedding the donor app surface.
- A runtime-engine boundary now separates the screen from the concrete renderer, which is the prerequisite for a future Organic Maps bridge.
- The Organic Maps bridge now exists at the renderer/runtime layer, but host state still owns map workflow, selected place state, pack activation, and chat attachment flows.
- The existing pack lifecycle manager remains the source of truth for offline pack activation.
- GPS tracking now follows explicit passive, follow, and navigation policies, which keeps the host tracker aligned with donor-style location behavior without pulling in the donor engine yet.
- Bookmark collections are modeled as host-owned saved-place metadata rather than donor bookmark files, which preserves compatibility with the current Room-backed maps store.
- Regional map downloads can now bridge either Package Store catalogs or the donor `MapManager` path, which lets the existing selector drive native Organic Maps region downloads without replacing the host UI shell.
- Navigation now uses donor route construction for the active navigation target, and the host UI plus navigation-brief attachments both surface donor guidance facts inside the existing maps workflow instead of adopting the donor navigation shell.
- Emulator builds now short-circuit donor native startup inside `OrganicMapsRuntimeHost` because `liborganicmaps.so` aborts during app initialization on the Android emulator used for validation; the host falls back to the existing MapLibre runtime there instead of crashing at process start.

## Files Changed

- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapExperienceModels.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRuntimeEngine.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsScreen.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OrganicMapsRuntimeEngine.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineGpsTracker.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsInterchangeRepository.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt`
- `feature/maps/build.gradle.kts`
- `core/organicmaps/build.gradle.kts`
- `core/organicmaps/src/main/java/com/vasyl/survivalai/core/organicmaps/OrganicMapsRuntimeHost.kt`
- `core/organicmaps/src/test/java/com/vasyl/survivalai/core/organicmaps/OrganicMapsRuntimeHostTest.kt`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/Framework.java`
- `Temp/organicmaps-master/android/sdk/src/main/java/app/organicmaps/sdk/routing/RouteManeuver.java`
- `Temp/organicmaps-master/android/sdk/src/main/cpp/app/organicmaps/sdk/Framework.cpp`
- `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/LocationModels.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabase.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabaseMigrations.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MapsDao.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/MapsRepository.kt`
- `core/data/schemas/com.vasyl.survivalai.core.data.db.SurvivalDatabase/9.json`
- `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/MapsRepositoryRecentSearchesTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapExperienceModelsTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsBookmarkCategoriesTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsRegionalDownloaderLogicTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsTrackingModeTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsAttachmentSummaryTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OrganicMapsRouteGuidanceFormattingTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsInterchangeParsingTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/OfflineGpsTrackerLogicTest.kt`
- `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsViewModelLifecycleIntegrationTest.kt`
- `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt`
- `app/build.gradle.kts`
- `gradle/libs.versions.toml`
- `settings.gradle.kts`

## Validation

Executed:

- `./gradlew :core:organicmaps:buildCMakeDebug[arm64-v8a]`
- `./gradlew :core:organicmaps:testDebugUnitTest :feature:maps:testDebugUnitTest :app:assembleDebug`
- `adb -H 127.0.0.1 -P 5037 -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`
- `adb -H 127.0.0.1 -P 5037 -s emulator-5554 shell am start -W -n com.vasyl.survivalai/.app.MainActivity`
- `adb -H 127.0.0.1 -P 5037 -s emulator-5554 shell dumpsys activity activities`

Result:

- passed; the app now remains foreground on the emulator and logs an expected fallback warning instead of aborting in `liborganicmaps.so`

## Remaining Gaps

The following donor capabilities still require a deeper engine and workflow bridge above the now-mounted native runtime:

- route alternatives and deeper donor maneuver detail beyond the current upcoming-turn list, lane guidance, and live route facts
- bookmark-file and track-file parity with donor categories, styles, and richer track metadata
- pack/data-model reconciliation so host pack activation and donor world-region state do not remain parallel concepts
- physical-device validation of the donor native runtime path, since the emulator-safe fallback intentionally disables Organic Maps native initialization under emulator fingerprints

These items should be handled as dedicated engine/workflow bridge tranches on top of the native runtime layer that is now in place.

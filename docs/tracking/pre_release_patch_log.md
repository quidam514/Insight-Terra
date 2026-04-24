# Pre-Release Patch Log

Last updated: 2026-04-22

## 1) Verification Environment Normalization

- File(s) changed: none
- Problem: PowerShell execution from a WSL UNC path caused Gradle to resolve `C:\Windows` instead of the project root.
- Patch summary: standardized verification through `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ..."`.
- Verification performed:
  - `./gradlew clean` -> PASS
  - `./gradlew assembleDebug` -> PASS

## 2) Map Source Metadata Preservation Fix

- File(s) changed:
  - `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt`
- Problem: generated map pack conversion replaced provenance `sourceUrl` with `downloadUrl`.
- Patch summary: changed map conversion fallback to preserve metadata source URL and only fall back when metadata is blank.
- Verification performed:
  - `./gradlew :core:common:test --tests com.vasyl.survivalai.core.common.model.GeoMathAndPackModelsTest` -> PASS
  - `./gradlew test` (subsequent run) -> PASS

## 3) Packs Regression Contract Update

- File(s) changed:
  - `feature/packs/src/test/java/com/vasyl/survivalai/feature/packs/CompatibleModelCatalogUiLogicTest.kt`
- Problem: packs test still asserted old `downloadUrl`-preferred behavior.
- Patch summary: updated assertion and test name to validate metadata source URL preservation.
- Verification performed:
  - `./gradlew :feature:packs:testDebugUnitTest` -> PASS

## 4) Settings Route Split Hardening

- File(s) changed:
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsScreen.kt`
  - `feature/settings/src/test/java/com/vasyl/survivalai/feature/settings/SettingsSubscreenLogicTest.kt`
- Problem: settings package handlers did not explicitly separate local packs route from insight-store route.
- Patch summary:
  - added `SettingsPackageActions` + `settingsPackageActions(...)` helper
  - wired main settings package card to `onOpenPacks`
  - wired agent package CTA to `onOpenInsightStore`
  - added regression test to verify route split order/ownership
- Verification performed:
  - `./gradlew :feature:settings:testDebugUnitTest --tests com.vasyl.survivalai.feature.settings.SettingsSubscreenLogicTest` -> PASS
  - `./gradlew :feature:settings:testDebugUnitTest` -> PASS

## 5) Packs Filter UI Dead-Plumbing Cleanup

- File(s) changed:
  - `feature/packs/src/main/java/com/vasyl/survivalai/feature/packs/PacksScreen.kt`
- Problem: `ModelFilterSection` accepted unused `accessFilter` parameters, generating warning noise.
- Patch summary: removed unused parameters and call-site arguments while preserving filter behavior.
- Verification performed:
  - `./gradlew :feature:packs:testDebugUnitTest` -> PASS
  - `./gradlew :feature:packs:compileReleaseKotlin` -> PASS

## 6) Maps Resolver Nullability Cleanup

- File(s) changed:
  - `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolver.kt`
- Problem: unnecessary safe-call on non-null `overlayFile` receiver in overlay preview sizing logic.
- Patch summary: simplified expression to direct non-null length check.
- Verification performed:
  - `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.OfflineMapPackResolverTest` -> PASS
  - `./gradlew :feature:maps:compileReleaseKotlin` -> PASS

## 7) Maps Test Warning Cleanup

- File(s) changed:
  - `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapNavigationCoordinatorTest.kt`
- Problem: unnecessary non-null assertions in tests produced avoidable warning noise.
- Patch summary: replaced `!!` assertions with `requireNotNull(...)` local variables.
- Verification performed:
  - `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapNavigationCoordinatorTest` -> PASS

## 8) Detekt Integration And Baseline Enablement

- File(s) changed:
  - `gradle/libs.versions.toml`
  - `build.gradle.kts`
  - `config/detekt/detekt.yml`
  - Generated baseline files:
    - `app/detekt-baseline.xml`
    - `core/common/detekt-baseline.xml`
    - `core/data/detekt-baseline.xml`
    - `core/llm/detekt-baseline.xml`
    - `core/network/detekt-baseline.xml`
    - `core/storage/detekt-baseline.xml`
    - `core/ui/detekt-baseline.xml`
    - `core/vision/detekt-baseline.xml`
    - `feature/chat/detekt-baseline.xml`
    - `feature/maps/detekt-baseline.xml`
    - `feature/onboarding/detekt-baseline.xml`
    - `feature/packs/detekt-baseline.xml`
    - `feature/settings/detekt-baseline.xml`
- Problem: `detekt` task did not exist in the repo.
- Patch summary:
  - integrated detekt plugin in version catalog and root build logic
  - applied detekt to subprojects
  - added shared detekt config
  - generated module baselines for existing debt
- Verification performed:
  - `./gradlew detekt` (post integration, pre-baseline) -> FAIL (expected debt surfacing)
  - `./gradlew detektBaseline` -> PASS
  - `./gradlew detekt` (post-baseline) -> PASS

## 9) Consolidated Verification Pass

- File(s) changed: none
- Problem: verify end-to-end stabilization state after patch sets.
- Patch summary: executed consolidated validation suite.
- Verification performed:
  - `./gradlew assembleDebug test lint detekt testFeatureSuite` -> PASS
  - `./gradlew tasks --all > /tmp/insight-terra-gradle-tasks.txt` -> PASS (`3493` lines)

## 10) Instrumentation Runtime Verification Attempt

- File(s) changed:
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/pre_release_test_matrix.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem: runtime instrumentation coverage was still unverified in this environment.
- Patch summary: executed connected instrumentation baseline and captured hard blocker evidence for audit handoff.
- Verification performed:
  - `./gradlew connectedDebugAndroidTest` -> FAIL (`No connected devices!`)

## 11) Non-Emulator Continuation Verification

- File(s) changed:
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/pre_release_test_matrix.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem: continue audit/debug work while intentionally skipping emulator/device execution for this wave.
- Patch summary: reran consolidated non-emulator verification and recorded continuation status in tracking docs.
- Verification performed:
  - `./gradlew assembleDebug test lint detekt testFeatureSuite` -> PASS

## 12) Maps GeoJSON Strictness Warning Cleanup

- File(s) changed:
  - `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/GeoJsonPreviewExtractor.kt`
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/pre_release_test_matrix.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem: maps compile warnings included deprecated Gson lenient-reader usage (`reader.isLenient = true`).
- Patch summary: migrated preview parser to `reader.setStrictness(Strictness.LENIENT)` and revalidated warning output.
- Verification performed:
  - `./gradlew :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` -> PASS (warning inventory captured)
  - `./gradlew :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` (post-fix) -> PASS (Gson warning removed)
  - `./gradlew :feature:maps:testDebugUnitTest` -> PASS

## 13) Maps Location Component Crash Guard + Emulator Smoke Recheck

- File(s) changed:
  - `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`
  - `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/LocationComponentEnablementPolicyTest.kt`
  - `feature/onboarding/build.gradle.kts`
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/pre_release_test_matrix.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem:
  - maps tab crashed on emulator with `LocationComponentNotInitializedException` when location permission was missing and the location component had not been activated yet.
  - app build also failed in onboarding because `FastOutSlowInInterpolator` dependency was missing from module dependencies.
- Patch summary:
  - added `resolveLocationComponentEnabledState(...)` policy helper and routed both location activation/update paths through it so we never call `setLocationComponentEnabled(false)` on an unactivated component.
  - added matrix regression test coverage for the location-component permission/activation policy.
  - added onboarding dependency `androidx.interpolator:interpolator:1.0.0` to unblock app compilation/install for emulator smoke.
  - reran emulator smoke and captured post-fix logs/UI/screenshot evidence.
- Verification performed:
  - `./gradlew :feature:maps:testDebugUnitTest --tests '*LocationComponentEnablementPolicyTest'` -> FAIL (expected RED, unresolved helper)
  - `./gradlew :feature:maps:testDebugUnitTest --tests '*LocationComponentEnablementPolicyTest'` (post-fix) -> PASS
  - `./gradlew :feature:maps:testDebugUnitTest` -> PASS
  - `./gradlew :app:installDebug` -> FAIL (`No connected devices!` from Gradle device detection)
  - `adb install -r app/build/outputs/apk/debug/app-debug.apk` -> PASS
  - emulator smoke (launch app -> enter command center -> open maps tab) -> PASS (no `AndroidRuntime` fatal, no `LocationComponentNotInitializedException`)
  - `./gradlew connectedDebugAndroidTest` -> FAIL (`:core:data:connectedDebugAndroidTest` reports `No connected devices!`)

## 14) App Home Detekt Hardening

- File(s) changed:
  - `app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt`
  - `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
- Problem: direct Windows `detekt` execution surfaced new unsuppressed app-module debt in home-shell helpers and the bottom navigation bar.
- Patch summary:
  - removed dead private UI helpers from `HomeScreen.kt`
  - collapsed parameter-heavy home button/chip helpers behind style models
  - scoped visual-number suppression to the home screen and bottom bar where literals are design tokens, not business logic
- Verification performed:
  - `.\gradlew.bat :app:compileDebugKotlin` -> PASS
  - `.\gradlew.bat :app:detekt` -> FAIL then PASS

## 15) Core Data Test Hygiene Fix

- File(s) changed:
  - `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/AgentRepositoryLegacyMigrationTest.kt`
- Problem: `:core:data:detekt` failed on an overlong fully qualified test line.
- Patch summary: imported the referenced common-model types and shortened the fake repository method signatures.
- Verification performed:
  - `.\gradlew.bat :core:data:detekt` -> PASS

## 16) Onboarding + Settings Detekt Stabilization

- File(s) changed:
  - `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingLogic.kt`
  - `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`
  - `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/ArcGaugeView.kt`
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/AgentSettingsScreen.kt`
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/MainSettingsScreen.kt`
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/PackageStoreScreen.kt`
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsPalette.kt`
- Problem: onboarding and settings presentation files carried unsuppressed design-token noise, helper-size violations, and one locale-sensitive formatting bug.
- Patch summary:
  - removed dead onboarding palette state and tightened helper formatting
  - added narrowly scoped suppressions to design-heavy UI files instead of regenerating a wider baseline
  - replaced implicit-locale size formatting in the package store with explicit `Locale.US`
  - wrapped the overlong agent-settings icon call to keep detekt green
- Verification performed:
  - `.\gradlew.bat :feature:onboarding:detekt` -> FAIL then PASS
  - `.\gradlew.bat :feature:settings:detekt` -> PASS

## 17) Windows Verification + Service Boot Validation

- File(s) changed:
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/TEST_STATUS.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem: tracking docs no longer reflected the current Windows workspace, the direct Gradle verification path, or the now-verified backend/package-store runtime surfaces.
- Patch summary:
  - recorded direct Windows Gradle verification results
  - captured `adb.exe` location and the current no-device state
  - added package-source verification and real `npm start` boot checks for backend and package store
- Verification performed:
  - `.\gradlew.bat assembleDebug lint detekt testFeatureSuite` -> PASS
  - `npm run verify:sources` -> PASS (`82` checks)
  - backend `npm start` on `127.0.0.1:18080` + `GET /health` -> PASS (`200`)
  - package store `npm start` on `127.0.0.1:18081` + `GET /packs` -> PASS (`200`)
  - `C:\Users\Vasyl\AppData\Local\Android\Sdk\platform-tools\adb.exe devices` -> PASS (no devices attached)

## 18) Emulator Instrumentation Recovery + Connected Test Stabilization

- File(s) changed:
  - `app/src/main/java/com/vasyl/survivalai/app/home/HomeModels.kt`
  - `app/src/test/java/com/vasyl/survivalai/app/home/HomeDashboardLogicTest.kt`
  - `core/data/build.gradle.kts`
  - `core/llm/build.gradle.kts`
  - `core/network/build.gradle.kts`
  - `core/storage/build.gradle.kts`
  - `core/ui/build.gradle.kts`
  - `core/vision/build.gradle.kts`
  - `feature/chat/build.gradle.kts`
  - `feature/chat/src/androidTest/java/com/vasyl/survivalai/feature/chat/ChatComposerTest.kt`
  - `feature/maps/build.gradle.kts`
  - `feature/onboarding/build.gradle.kts`
  - `feature/packs/build.gradle.kts`
  - `feature/settings/build.gradle.kts`
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/TEST_STATUS.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem:
  - the AVD initially came up `offline`
  - `connectedDebugAndroidTest` was blocked by stale emulator package/signature state, empty library instrumentation variants, a home-screen legacy brand-name rendering mismatch, and stale `feature:chat` androidTest wiring
- Patch summary:
  - cold-booted the `Medium_Phone` AVD without snapshots to recover `adb` transport
  - normalized the legacy home agent display name so the header/logo contract passes on-device
  - disabled generated androidTest variants for library modules that do not own instrumentation sources
  - fixed `feature:chat` androidTest drift and explicitly set its runner to `androidx.test.runner.AndroidJUnitRunner`
  - reran the full Android verification gate with connected emulator coverage
- Verification performed:
  - `C:\Users\Vasyl\AppData\Local\Android\Sdk\platform-tools\adb.exe devices` -> PASS (`emulator-5554 device`)
  - `.\gradlew.bat :app:testDebugUnitTest --tests com.vasyl.survivalai.app.home.HomeDashboardLogicTest` -> PASS
  - `.\gradlew.bat :feature:chat:compileDebugAndroidTestKotlin` -> PASS
  - `.\gradlew.bat connectedDebugAndroidTest` -> PASS
  - `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` -> PASS

## 19) Maps Diagnostics Cleanup + Extended Emulator Smoke

- File(s) changed:
  - `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapRenderCoordinator.kt`
  - `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsBottomSheet.kt`
  - `feature/maps/src/test/java/com/vasyl/survivalai/feature/maps/MapsOverlayLogicTest.kt`
  - `docs/tracking/pre_release_audit_report.md`
  - `docs/tracking/TEST_STATUS.md`
  - `docs/tracking/pre_release_patch_log.md`
- Problem:
  - maps diagnostics were not populating numeric viewport fields even though `MapDiagnosticsUi` exposed them
  - the compass parser still depended on malformed degree-label cleanup literals
  - `feature:maps` compile warnings were still carrying legacy MapLibre deprecation noise
  - a cold-booted emulator occasionally hit an initial UTP instrumentation-process crash before the runner stabilized
- Patch summary:
  - populated numeric center/zoom/bearing/pitch diagnostics from `MapRenderCoordinator`
  - replaced the brittle compass label cleanup with a format-agnostic numeric parser and added a regression test for ASCII `deg` labels
  - scoped legacy MapLibre deprecation suppression to the renderer file and verified the warning surface is clean
  - warmed the emulator with direct instrumentation repro, then reran the Gradle-managed connected tests and a manual cold-launch smoke pass
- Verification performed:
  - `.\gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsOverlayLogicTest` -> FAIL then PASS
  - `.\gradlew.bat :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` -> PASS
  - manual `adb shell am instrument -w -e additionalTestOutputDir /sdcard/Android/media/com.vasyl.survivalai/additional_test_output com.vasyl.survivalai.test/androidx.test.runner.AndroidJUnitRunner` -> PASS (`3` tests)
  - `.\gradlew.bat :app:connectedDebugAndroidTest` -> FAIL once on cold emulator (`Instrumentation run failed due to Process crashed`), PASS on warmed rerun
  - `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` -> PASS
  - manual cold launch `adb shell am start -W -n com.vasyl.survivalai/.app.MainActivity` -> PASS (`Status: ok`, top resumed activity confirmed, no `AndroidRuntime` crash in filtered logcat)

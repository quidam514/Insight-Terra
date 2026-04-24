# Pre-Release Audit Report

Last updated: 2026-04-22

## Audit Scope

- Android critical path modules audited in this wave:
  - `app`
  - `core:common`
  - `core:data`
  - `core:llm`
  - `core:network`
  - `core:storage`
  - `core:ui`
  - `core:vision`
  - `feature:chat`
  - `feature:maps`
  - `feature:onboarding`
  - `feature:packs`
  - `feature:settings`
- Supporting systems audited where Android flows depended on them:
  - Gradle/tooling (`detekt` integration)
  - package/store routing surfaces

## Module Inventory

- Active app shell and route host: `app`
- Shared contracts/data/runtime modules: `core:*`
- Active user-facing modules: `feature:{chat,maps,onboarding,packs,settings}`
- Package-store and installed-content wiring validated through feature modules and `core:data` model mappings.

## Environment Notes

- Workspace path is WSL-hosted (`\\wsl.localhost\Ubuntu\home\vasyl\projects\insight-terra`).
- Direct PowerShell Gradle execution from the UNC workspace falls back to `C:\Windows`; all verification commands were run through:
  - `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ..."`
- `.git` metadata was not available from this session, so no commit checkpoints were created.
- Current follow-up verification also succeeded directly from the Windows workspace root:
  - `E:\CODEX\insight-terra`
  - `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest`
- `adb.exe` is available at `C:\Users\Vasyl\AppData\Local\Android\Sdk\platform-tools\adb.exe`; it is still not on `PATH` in this shell, but direct invocation now reaches the `Medium_Phone` emulator as `emulator-5554`.

## Workflows Checked

- build baseline and packaging (`clean`, `assembleDebug`)
- JVM baseline (`test`) and feature aggregate (`testFeatureSuite`)
- static analysis (`lint`) and newly integrated static analysis (`detekt`)
- instrumentation runtime smoke (`connectedDebugAndroidTest`)
- emulator/manual runtime smoke (app launch, onboarding exit, maps open, crash/log capture)
- generated map-pack metadata conversion flow
- settings package routing split (packs vs insight store)
- packs filter-section UI-state contract cleanup
- maps runtime overlay preview glue cleanup
- package-source reachability verification (`npm run verify:sources`)
- backend runtime boot verification (`npm start` + `GET /health`)
- package-store runtime boot verification (`npm start` + `GET /packs`)

## Routing Matrix

| From | To | Route / Handler | Status | Evidence |
| --- | --- | --- | --- | --- |
| App launch | Onboarding | `OnboardingScreen` gate via `MainViewModel` | verified | `ROUTING_MAP.md`, `MainActivity.kt` |
| App launch | Home | `homeRoute` after onboarding completion | verified | `ROUTING_MAP.md`, `MainActivity.kt` |
| Home | Settings | `settingsRoute` | verified | `MainActivity.kt` |
| Home | Packs | `packsRoute` | verified | `MainActivity.kt` (`onOpenLibrary`) |
| Home | Insight Store | `insightStoreRoute` | verified | `MainActivity.kt` (`onOpenCatalog`) |
| Settings main packages card | Packs | `onOpenPacks -> packsRoute` | fixed / verified | `SettingsScreen.kt`, `SettingsSubscreenLogicTest` |
| Settings agent package CTA | Insight Store | `onOpenInsightStore -> insightStoreRoute` | fixed / verified | `SettingsScreen.kt`, `SettingsSubscreenLogicTest` |
| Maps | Packs | `onOpenPacks -> packsRoute` | verified | `MainActivity.kt`, `MapsScreen` wiring |
| Maps | Insight Store | `onOpenInsightStore -> insightStoreRoute` | verified | `MainActivity.kt`, `MapsScreen` wiring |

## Settings Propagation Matrix

| Setting / Control | Persistence Owner | Runtime Consumer | Status | Evidence |
| --- | --- | --- | --- | --- |
| Location context toggle | `AppPreferencesRepository` | chat/maps context assembly | structurally verified | `MainSettingsScreen.kt`, `SettingsViewModel`, settings unit suite pass |
| Return-path backtracking toggle | `AppPreferencesRepository` | maps route-return behavior | structurally verified | `MainSettingsScreen.kt`, `SettingsViewModel`, settings unit suite pass |
| Default chat mode selector | `AppPreferencesRepository` | chat entry mode | structurally verified | `MainSettingsScreen.kt`, `SettingsViewModel`, settings unit suite pass |
| Plant ID auto-route toggle | `AppPreferencesRepository` | chat attachment routing | structurally verified | `MainSettingsScreen.kt`, `SettingsViewModel`, settings unit suite pass |
| Settings package route split | route handlers in `SettingsScreen` | packs/store module navigation | fixed and verified | `SettingsScreen.kt`, `SettingsSubscreenLogicTest` |

## Installed-Content Ownership Matrix

| Content Type | Catalog / Source | Registration Owner | Consumer | Status |
| --- | --- | --- | --- | --- |
| LLM packs (GGUF) | Package catalog / imported files | `core:data` pack repository flows | chat/settings/onboarding | verified by build + test baseline |
| Generated map overlay packs | map source options -> generated jobs | `GeneratedMapDownloadJob` -> `PackStoreSummary` conversion | packs/maps | fixed metadata-source ownership regression |
| Knowledge packs (ZIM/docs) | package catalog / imports | pack + vault/retrieval repositories | settings/chat grounding | structurally verified, runtime pass pending |
| Plant assets | bundled/managed assets | plant asset manager + preferences | chat plant/vision orchestration | structurally verified, runtime pass pending |

## Issues Found

| Severity | Area | Issue | Resolution |
| --- | --- | --- | --- |
| High | `core:common` | generated map-pack conversion overwrote metadata `sourceUrl` with `downloadUrl` | fixed in `PackModels.kt`; regression tests green |
| Medium | `feature:packs` tests | stale expectation asserted old map conversion behavior | fixed test contract to preserve metadata source URL |
| High | `feature:settings` routing | settings package routes did not separate packs vs insight store handlers | fixed via explicit `SettingsPackageActions` split + regression test |
| Medium | `feature:packs` UI glue | unused access-filter parameters in filter section | cleaned dead UI plumbing to match current single-access mode |
| Low | `feature:maps` runtime glue | unnecessary safe-call on non-null overlay file | simplified logic; maps resolver tests green |
| Medium | repo tooling | `detekt` task missing from repository | integrated detekt plugin + config and generated per-module baselines |
| Low | `feature:maps` tests | unnecessary non-null assertions in navigation coordinator test | cleaned test assertions; targeted test pass |
| High | `feature:maps` runtime | maps screen crash (`LocationComponentNotInitializedException`) when permission denied before activation | fixed with location-component enablement policy guard + regression test |
| High | Android runtime verification | Connected Android coverage was blocked by offline AVD state, empty library instrumentation variants, and stale library-test runner wiring | fixed; `.\gradlew.bat connectedDebugAndroidTest` now passes on `Medium_Phone` |
| Low | `feature:maps` parser warnings | Gson lenient-reader API warning in GeoJSON preview extractor | switched to `Strictness.LENIENT`; warning removed in rerun |
| Medium | `app` / `feature:onboarding` / `feature:settings` detekt | direct Windows detekt surfaced unsuppressed presentation-layer drift that was not captured in the original Android-first pass | cleaned dead helpers, tightened helper signatures, fixed locale formatting, and added scoped suppressions for design-token-heavy files |
| Low | developer environment | `adb.exe` exists locally but is not on shell `PATH` | verified direct executable path and completed emulator-backed verification through the explicit SDK path |
| Low | `feature:maps` diagnostics | compass parsing still depended on malformed degree-label cleanup strings and numeric diagnostics fields were not being populated | populated numeric diagnostics, replaced the brittle parser with label-format normalization, and added a regression test |
| Low | emulator / UTP | a cold-booted `Medium_Phone` session hit one transient `Instrumentation run failed due to Process crashed` before tests were discovered | reproduced the runner directly with `adb shell am instrument`, confirmed app tests were healthy, then reran the warmed Gradle task to green |

## Commands Run

1. `./gradlew clean` -> PASS
2. `./gradlew assembleDebug` -> PASS
3. `./gradlew test` -> FAIL initially (`:core:common` metadata regression), PASS after fixes
4. `./gradlew :core:common:test --tests com.vasyl.survivalai.core.common.model.GeoMathAndPackModelsTest` -> FAIL then PASS
5. `./gradlew :feature:packs:testDebugUnitTest` -> FAIL once on stale expectation, PASS after test update
6. `./gradlew :feature:settings:testDebugUnitTest --tests com.vasyl.survivalai.feature.settings.SettingsSubscreenLogicTest` -> FAIL on missing helper, PASS after route-wiring implementation
7. `./gradlew lint` -> PASS
8. `./gradlew detekt` -> initially missing task, then failing after enablement, then PASS after baseline generation
9. `./gradlew detektBaseline` -> PASS (generated per-module baselines)
10. `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.OfflineMapPackResolverTest` -> PASS
11. `./gradlew :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapNavigationCoordinatorTest` -> PASS
12. `./gradlew assembleDebug test lint detekt testFeatureSuite` -> PASS
13. `./gradlew tasks --all > /tmp/insight-terra-gradle-tasks.txt && wc -l ...` -> PASS (`3493` lines)
14. `./gradlew assembleDebug test lint detekt testFeatureSuite` (post-final test cleanup rerun) -> PASS
15. `./gradlew connectedDebugAndroidTest` -> FAIL (`No connected devices!`)
16. `./gradlew assembleDebug test lint detekt testFeatureSuite` (non-emulator continuation rerun) -> PASS
17. `./gradlew :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` -> PASS (captured warning inventory)
18. `./gradlew :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` (post `Strictness.LENIENT` update) -> PASS (Gson lenient warning removed)
19. `./gradlew :feature:maps:testDebugUnitTest` -> PASS
20. `./gradlew :feature:maps:testDebugUnitTest --tests '*LocationComponentEnablementPolicyTest'` -> FAIL initially (expected RED), PASS post-fix
21. `./gradlew :feature:onboarding:compileDebugKotlin --rerun-tasks` -> PASS (dependency unblock check)
22. `./gradlew :app:installDebug` -> FAIL (`No connected devices!`)
23. `adb install -r app/build/outputs/apk/debug/app-debug.apk` -> PASS
24. Emulator smoke (launch app -> enter command center -> open maps) + filtered logcat (`MapRenderCoordinator`, `AndroidRuntime`) -> PASS (no fatal crash)
25. `./gradlew connectedDebugAndroidTest` (post-fix rerun) -> FAIL (`:core:data:connectedDebugAndroidTest`, `No connected devices!`)
26. `.\gradlew.bat assembleDebug lint detekt testFeatureSuite` -> FAIL initially (`:app:detekt`, then `:core:data:detekt`, then `:feature:onboarding:detekt`, then `:feature:settings:detekt`), PASS after targeted cleanup
27. `.\gradlew.bat :app:compileDebugKotlin` -> PASS
28. `.\gradlew.bat :app:detekt` -> FAIL then PASS
29. `.\gradlew.bat :core:data:detekt` -> FAIL then PASS
30. `.\gradlew.bat :feature:onboarding:detekt` -> FAIL then PASS
31. `.\gradlew.bat :feature:settings:detekt` -> PASS
32. `npm run verify:sources` -> PASS (`82` package-source checks)
33. backend `npm start` with `HOST=127.0.0.1 PORT=18080` + `GET /health` -> PASS (`200`, `{"status":"ok","service":"insight-terra-backend","apiVersion":"v1"}`)
34. package store `npm start` with `HOST=127.0.0.1 PORT=18081` + `GET /packs` -> PASS (`200`, catalog payload returned)
35. `C:\Users\Vasyl\AppData\Local\Android\Sdk\platform-tools\adb.exe devices` -> PASS (`emulator-5554 device`)
36. `.\gradlew.bat :app:testDebugUnitTest --tests com.vasyl.survivalai.app.home.HomeDashboardLogicTest` -> PASS
37. `.\gradlew.bat :feature:chat:compileDebugAndroidTestKotlin` -> PASS
38. `.\gradlew.bat connectedDebugAndroidTest` -> PASS
39. `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` -> PASS
40. `.\gradlew.bat :feature:maps:testDebugUnitTest --tests com.vasyl.survivalai.feature.maps.MapsOverlayLogicTest` -> FAIL then PASS
41. `.\gradlew.bat :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` -> PASS
42. `adb shell am instrument -w com.vasyl.survivalai.test/androidx.test.runner.AndroidJUnitRunner` -> PASS (`3` tests)
43. `adb shell am instrument -w -e additionalTestOutputDir /sdcard/Android/media/com.vasyl.survivalai/additional_test_output com.vasyl.survivalai.test/androidx.test.runner.AndroidJUnitRunner` -> PASS (`3` tests)
44. `.\gradlew.bat :app:connectedDebugAndroidTest` -> FAIL once (`Instrumentation run failed due to Process crashed`), PASS on rerun
45. `adb install -r app/build/outputs/apk/debug/app-debug.apk` -> PASS
46. `adb shell am start -W -n com.vasyl.survivalai/.app.MainActivity` -> PASS (`Status: ok`, `TotalTime: 12554`, top resumed activity confirmed)
47. `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` -> PASS

## Remaining Known Gaps

- Manual emulator smoke is now passing for maps runtime after the location-component fix.
- Gradle-managed connected instrumentation now passes on the `Medium_Phone` emulator.
- The first cold-boot UTP attempt on the emulator can still require a warm runner pass before Gradle rediscovers instrumentation cleanly, but the current warmed session is green and direct `adb` instrumentation is stable.
- Detekt now runs, but current debt is tracked in module baselines and should be burned down incrementally before release freeze.
- Real-device GGUF generation, knowledge-vault ingestion, and end-to-end package installation still need executed runtime coverage.

## Final Release Confidence Assessment

- Build: **PASS** (`assembleDebug` green)
- Tests: **PASS** (`test`, `testFeatureSuite`, targeted regressions green)
- Lint: **PASS**
- Detekt: **PASS** (integrated and baseline-backed)
- Instrumentation runtime: **PASS** (`.\gradlew.bat connectedDebugAndroidTest` on `Medium_Phone`)
- Backend runtime: **PASS** (`npm start` + `GET /health`)
- Package Store runtime: **PASS** (`npm start` + `GET /packs`)
- Source verification: **PASS** (`npm run verify:sources`, `82` checks)
- Critical routing fixes: settings packs/store route split is now explicit and covered by test
- Settings propagation fixes: structural owner/consumer paths reviewed; route propagation fixed
- Installed-content routing/processing fixes: generated map-pack source ownership now preserved through conversion
- Debug cleanup fixes: GeoJSON preview parsing now uses non-deprecated Gson strictness API; maps location-component crash path is guarded and regression-tested; maps diagnostics now publish numeric viewport data and a format-agnostic compass parser; direct Windows detekt drift in app/onboarding/settings is closed; manual emulator cold-launch smoke is green
- Overall confidence: repository is materially ready for continued pre-release validation, with build/lint/detekt/JVM/instrumentation gates all green in the current Windows + emulator environment

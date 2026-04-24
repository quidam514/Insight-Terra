# Pre-Release Test Matrix

Last updated: 2026-04-22

| Feature / Module | What Was Tested | Test Type | Result | Notes |
| --- | --- | --- | --- | --- |
| Whole Android build graph | `./gradlew clean` | Build hygiene | PASS | Executed through WSL wrapper |
| Whole Android build graph | `./gradlew assembleDebug` | Build / packaging | PASS | Compiles successfully; warnings only |
| Whole Android build graph | `./gradlew test` (initial) | JVM unit tests | FAIL | Initial failure isolated to `:core:common` metadata regression |
| `core:common` | `:core:common:test --tests GeoMathAndPackModelsTest` (pre-fix) | Focused regression test | FAIL | Confirmed source-url regression |
| `core:common` | `:core:common:test --tests GeoMathAndPackModelsTest` (post-fix) | Focused regression test | PASS | Source metadata conversion fixed |
| `feature:packs` | `:feature:packs:testDebugUnitTest` (pre-test update) | Feature JVM tests | FAIL | Stale expectation after shared model fix |
| `feature:packs` | `:feature:packs:testDebugUnitTest` (post-test update) | Feature JVM tests | PASS | Test contract aligned with metadata-preserving behavior |
| `feature:settings` | `:feature:settings:testDebugUnitTest --tests SettingsSubscreenLogicTest` (pre-fix) | Focused route test | FAIL | New regression test failed until route helper implemented |
| `feature:settings` | `:feature:settings:testDebugUnitTest --tests SettingsSubscreenLogicTest` (post-fix) | Focused route test | PASS | Route split helper implemented and validated |
| `feature:settings` + `feature:packs` | `:feature:packs:testDebugUnitTest :feature:settings:testDebugUnitTest` | Feature JVM tests | PASS | Post-fix pair verification |
| `feature:maps` | `:feature:maps:testDebugUnitTest --tests OfflineMapPackResolverTest` | Focused runtime glue tests | PASS | Overlay resolver cleanup verified |
| `feature:maps` | `:feature:maps:testDebugUnitTest --tests MapNavigationCoordinatorTest` | Focused test cleanup verification | PASS | Non-null assertion warning cleanup verified |
| Whole Android build graph | `./gradlew lint` | Static analysis | PASS | Lint reports generated per module |
| Whole Android build graph | `./gradlew detekt` (before integration) | Static analysis | FAIL | Task missing in repo configuration |
| Whole Android build graph | `./gradlew detekt` (after integration, pre-baseline) | Static analysis | FAIL | Existing debt surfaced (114 weighted in app module) |
| Whole Android build graph | `./gradlew detektBaseline` | Static analysis setup | PASS | Per-module baselines generated |
| Whole Android build graph | `./gradlew detekt` (post-baseline) | Static analysis | PASS | Detekt now integrated and executable |
| Feature modules | `./gradlew testFeatureSuite` | Aggregated feature JVM tests | PASS | Included in final consolidated run |
| Whole Android build graph | `./gradlew assembleDebug test lint detekt testFeatureSuite` | Consolidated verification | PASS | Pre-release baseline suite green |
| App runtime instrumentation | `.\gradlew.bat connectedDebugAndroidTest` | Device/emulator smoke test | PASS | `app` connected suite passes on `Medium_Phone` (`3` tests) |
| Whole Android build graph | `./gradlew assembleDebug test lint detekt testFeatureSuite` (continuation rerun) | Consolidated verification | PASS | Non-emulator continuation baseline remained green |
| `feature:maps` | `:feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` (pre-fix) | Warning inventory probe | PASS | Surfaced MapLibre deprecations and one Gson lenient API warning |
| `feature:maps` | `GeoJsonPreviewExtractor` strictness update + `:feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks` | Warning-focused debug verification | PASS | Gson lenient warning removed; MapLibre deprecations remain |
| `feature:maps` | `:feature:maps:testDebugUnitTest` | Feature JVM tests | PASS | Post-warning-fix regression guard |
| `feature:maps` | `:feature:maps:testDebugUnitTest --tests '*LocationComponentEnablementPolicyTest'` (pre-fix) | Regression test-first probe | FAIL | Expected RED phase (`resolveLocationComponentEnabledState` missing) |
| `feature:maps` | `:feature:maps:testDebugUnitTest --tests '*LocationComponentEnablementPolicyTest'` (post-fix) | Focused regression test | PASS | Location-component enablement guard verified |
| `feature:onboarding` | `:feature:onboarding:compileDebugKotlin --rerun-tasks` | Build unblock verification | PASS | Interpolator dependency addition resolved compile/import failure |
| `app` | `:app:installDebug` | Device deploy via Gradle | FAIL | Gradle still reports `No connected devices!` despite `adb devices` listing emulator |
| `app` | `adb install -r app/build/outputs/apk/debug/app-debug.apk` | Device deploy fallback | PASS | APK installed successfully on `emulator-5554` |
| Maps runtime (emulator) | Manual smoke (`MainActivity` launch -> Enter Command Center -> Maps tab) + filtered logcat | Runtime smoke | PASS | `MapRenderCoordinator` attaches/loads; no `AndroidRuntime` fatal or location-component crash |
| `feature:chat` androidTest | `.\gradlew.bat :feature:chat:compileDebugAndroidTestKotlin` | Instrumentation compile verification | PASS | Stale composer test updated to current API |
| Whole Android build graph | `.\gradlew.bat connectedDebugAndroidTest` | Instrumentation suite | PASS | `app` and `feature:chat` connected tests pass on `Medium_Phone` |
| Whole Android build graph | `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` | Consolidated Windows + emulator verification | PASS | Full Android gate green |

## Notes

- Gradle task inventory snapshot captured at `/tmp/insight-terra-gradle-tasks.txt` (`3493` lines).
- Remaining non-failing warning noise is tracked in `pre_release_audit_report.md` (MapLibre annotation/padding deprecations in `MapRenderCoordinator`).
- Emulator runtime smoke is revalidated for maps stability, and Gradle-connected instrumentation now passes through the Windows workspace against `Medium_Phone`.

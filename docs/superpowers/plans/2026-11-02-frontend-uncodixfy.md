# Frontend Uncodixfy Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Bring every existing Android screen onto one calm design system, with complete states and tablet and landscape support.

**Architecture:** New tokens and shared components land in `core/ui`, with old token names kept as temporary aliases so the app builds throughout. Screens migrate one at a time, each shrinking the allowlist of a source-scanning guard test. The last task deletes the aliases and empties the allowlist.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Navigation Compose 2.7.7, Hilt, JUnit4, `androidx.core:core-splashscreen`.

**Spec:** `docs/superpowers/specs/2026-11-02-frontend-uncodixfy-design.md`

## Global Constraints

- Colours: Background `#121315`, Surface `#18191C`, Raised `#1F2023`, Border `#2A2C30`, Text `#E8E9EB`, Text secondary `#A3A6AD`, Accent `#5DBB9A`, On accent `#0B1410`, Warning `#D9A441`, Danger `#E0605F`.
- Radius: 6dp badges, 8dp buttons and inputs, 12dp sections. Circles only for avatars and switch thumbs.
- Borders: 1dp solid in the Border colour, one per surface. Warning or Danger only on an input or banner in that state.
- Spacing: 4, 8, 12, 16, 24, 32dp. Type: Inter at 20, 16, 14-16 and 12sp. Monospace only for coordinates, IDs and file sizes.
- Motion: fades of 100-200ms only. No gradients, glass, noise, glows, uppercase tracked labels or shadows on in-flow content.
- Touch targets at least 48dp. Icon-only controls have accessibility labels.
- Copy follows the glossary in `FRONTEND.md`. Keep existing test tags.
- Never run `connectedAndroidTest` on `Medium_Phone`: it can wipe downloaded packages. Use the `InsightTerraAudit` AVD.
- Install on `Medium_Phone` only with `adb -s emulator-5554 install -r`.

## Review Focus

- A Home data source that never emits or fails: Home must not sit on loading forever. Pinned in Task 4.
- Preferences that load after 700ms: the splash waits without restarting, then opens onboarding or the shell correctly. Pinned in Task 3.
- System animations off: the splash exits as soon as preferences are ready. Pinned in Task 3.
- 200% font size: rows and the top bar grow instead of clipping. Pinned in Task 2.
- Very long map, model or channel names: they ellipsize without pushing actions off screen. Pinned in Task 2.

---

### Task 1: Tokens, type and guard test

**Files:**
- Modify: `core/ui/.../theme/Color.kt`, `Type.kt`, `Shape.kt`, `core/ui/build.gradle.kts` (add `testImplementation(libs.junit4)`), `app/src/main/res/values/colors.xml`, `themes.xml`
- Create: `core/ui/src/test/java/com/vasyl/survivalai/core/ui/theme/ThemeTokensTest.kt`, `app/src/test/java/com/vasyl/survivalai/app/UiConsistencyTest.kt`

**Interfaces:**
- Produces: `AppBackground`, `AppSurface`, `AppRaised`, `AppBorder`, `AppText`, `AppTextSecondary`, `AppAccent`, `AppOnAccent`, `AppWarning`, `AppDanger`; `internal fun contrastRatio(foreground: Color, background: Color): Double`; `UiConsistencyTest.allowedFiles: Set<String>`.

- [ ] **Step 1:** Write `ThemeTokensTest`: each token equals its spec hex; `contrastRatio` is at least 4.5 for Text and Text secondary on Background, Surface and Raised, and On accent on Accent.
- [ ] **Step 2:** Write `UiConsistencyTest`, following the file-walking pattern in `UserFacingVocabularyTest`. For `.kt` files in `src/main` of `app`, `core`, `feature`, fail on `Brush.`, `RoundedCornerShape(N.dp)` with N above 12, `.uppercase()`, `letterSpacing`, `Color(0x` outside `theme/`, and files not in `allowedFiles`. Seed `allowedFiles` with every file currently failing.
- [ ] **Step 3:** Run `.\gradlew.bat :core:ui:testDebugUnitTest --tests "*ThemeTokensTest"`. Expected: FAIL, tokens undefined.
- [ ] **Step 4:** Add the tokens. Repoint old names as aliases: backgrounds and surfaces to the new surfaces; all `*Dim` to Raised; all `*Ring`, `TerraBorder`, `BorderSubtle` to Border; `TerraInfo`, `TerraPurple`, `TerraGold` and their `Accent*` names to Text secondary; `AccentTeal`, `TerraAccent`, `ConsolePrimary` to Accent. Set `SpaceGroteskFamily` usages to Inter and apply the type sizes. Set shapes to 6, 8, 12dp. Set `bg_deep` to `#121315` and the theme parent to `Theme.Material3.Dark.NoActionBar`.
- [ ] **Step 5:** Run `.\gradlew.bat :core:ui:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL. Commit.

### Task 2: Shared components

**Files:**
- Create in `core/ui/.../components/`: `AppButton.kt`, `AppBadge.kt`, `AppSection.kt` (`AppSection`, `AppRow`, `AppSwitchRow`), `AppStates.kt` (`AppLoadingState`, `AppEmptyState`, `AppErrorState`), `AppBanner.kt`, `AppContentColumn.kt`, `AppTopBar.kt`
- Modify: `components/inputs/AppTextField.kt`, `buttons/PrimaryButton.kt`, `buttons/GhostButton.kt`
- Delete: `layout/ConsolePageHeader.kt`, `cards/ConsoleToolTile.kt`, `chips/ConsoleChip.kt`
- Test: `app/src/androidTest/java/com/vasyl/survivalai/app/ui/SharedComponentsTest.kt`

**Interfaces:**
- Produces, all with `modifier: Modifier = Modifier`:
  - `enum class AppButtonStyle { Primary, Secondary, Text, Destructive }`; `AppButton(text: String, onClick: () -> Unit, style: AppButtonStyle = Primary, enabled: Boolean = true)`
  - `enum class AppBadgeTone { Neutral, Warning, Danger }`; `AppBadge(text: String, tone: AppBadgeTone = Neutral)`
  - `AppSection(title: String? = null, content: @Composable ColumnScope.() -> Unit)`
  - `AppRow(title: String, summary: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null)`
  - `AppSwitchRow(title: String, summary: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit)`
  - `AppBanner(text: String, tone: AppBadgeTone, actionLabel: String? = null, onAction: (() -> Unit)? = null)`
  - `AppLoadingState()`, `AppEmptyState(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null)`, `AppErrorState(message: String, onRetry: () -> Unit)`
  - `AppContentColumn(content: LazyListScope.() -> Unit)`, centred at max width 720dp
  - `AppTopBar(title: String, onBack: (() -> Unit)? = null, trailing: @Composable (RowScope.() -> Unit)? = null)`

- [ ] **Step 1:** Write `SharedComponentsTest` on `InsightTerraAudit`: `longTitleKeepsTrailingActionVisible` (500-character title, trailing node displayed); `rowGrowsAtDoubleFontSize` (via `LocalDensity` with `fontScale = 2f`, row height exceeds its height at scale 1, summary displayed); `iconOnlyBackHasLabel` ("Back" description exists); `rowTouchTargetIsAtLeast48dp`.
- [ ] **Step 2:** Run `.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.vasyl.survivalai.app.ui.SharedComponentsTest` with only `InsightTerraAudit` connected. Expected: FAIL, unresolved references.
- [ ] **Step 3:** Implement to the Global Constraints. Rows use `heightIn(min = 48.dp)`, never fixed height. `PrimaryButton` and `GhostButton` delegate to `AppButton`. `AppTextField` shows its label above the field. Make `TerraScreenBackground` a flat Background box without noise.
- [ ] **Step 4:** Run the same test. Expected: PASS. Commit.

### Task 3: Splash, launcher and shell

**Files:**
- Create: `app/src/main/java/com/vasyl/survivalai/app/StartupSplash.kt`, `app/src/test/java/com/vasyl/survivalai/app/StartupSplashLogicTest.kt`
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `themes.xml`, `AndroidManifest.xml`, `MainActivity.kt`, `colors.xml`

**Interfaces:**
- Produces: `internal fun splashCanExit(elapsedMillis: Long, preferencesLoaded: Boolean, animationsEnabled: Boolean): Boolean`; `@Composable fun StartupSplash(preferencesLoaded: Boolean, onFinished: () -> Unit)`.

- [ ] **Step 1:** Write tests: false when preferences are not loaded at 5000ms; false when loaded at 300ms with animations on; true when loaded at 700ms; true when loaded at 0ms with animations off.
- [ ] **Step 2:** Run `.\gradlew.bat :app:testDebugUnitTest --tests "*StartupSplashLogicTest"`. Expected: FAIL.
- [ ] **Step 3:** Add `core-splashscreen`, with a `Theme.InsightTerra.Starting` style using the Background colour and a transparent icon. Call `installSplashScreen()` before `super.onCreate`.
- [ ] **Step 4:** Implement `StartupSplash`: `insight_terra_mark` at 96dp fades in over 200ms while a 1dp Accent line draws beneath it, then fades into content. Read `Settings.Global.ANIMATOR_DURATION_SCALE` for `animationsEnabled`. Replace `StartupLoadingSurface`, using a saved flag so it does not replay after rotation. Fade between splash, onboarding and shell with `Crossfade(tween(150))`.
- [ ] **Step 5:** Replace `InsightTerraTopBar` with `AppTopBar`, the status pill with `AppBadge`, and remove the bottom bar's tinted indicator in favour of Accent icon and label. Confirm the launcher ring on a launcher; if present, set `ic_launcher_background` to `#050E2A`.
- [ ] **Step 6:** Run `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`, install with `adb install -r`, and force-stop and relaunch to confirm no colour jump. Commit.

### Task 4: Home

**Files:**
- Modify: `app/.../home/HomeScreen.kt`, `HomeModels.kt`, `UiConsistencyTest.kt`
- Test: `app/src/test/.../home/HomeDashboardLogicTest.kt`, `app/src/androidTest/.../home/HomeScreenTest.kt`

**Interfaces:**
- Produces: `HomeUiState.contentState: HomeContentState`; `enum class HomeContentState { Loading, Ready, Failed }`; `internal fun homeContentStateFor(hasEmitted: Boolean, failed: Boolean, elapsedMillis: Long): HomeContentState`, with `HomeLoadTimeoutMillis = 10_000L`.

- [ ] **Step 1:** Write tests: not emitted at 0ms is Loading; emitted is Ready; `failed` is Failed; not emitted at 10000ms is Failed.
- [ ] **Step 2:** Run `.\gradlew.bat :app:testDebugUnitTest --tests "*HomeDashboardLogicTest"`. Expected: FAIL.
- [ ] **Step 3:** The false "17%" comes from `dashboardContentState` initial values reaching `buildHomeUiState`. Have `dashboardContentState` carry a loaded marker that is only set by real upstream emissions, and `.catch` upstream failures into Failed. Render `AppLoadingState` until Ready, and `AppErrorState` with retry on Failed.
- [ ] **Step 4:** Rebuild `HomeScreenContent` with `AppContentColumn` in this order: `AppBanner` (only when `readinessSummary` needs attention, naming the item and linking to it), continue row, Library row tagged `home_chip_OpenLibrary`, Store row tagged `home_chip_OpenCatalog`, readiness list, recent chat. Delete the status card, uptime, `--` placeholders, monospace clock, `CircularReadinessView`, `AnimatedSection` and the private button and chip variants. Keep `fieldReadinessPct` in the model only if tests need it, otherwise delete it.
- [ ] **Step 5:** Update `HomeScreenTest` to the new copy and remove its stale assertions. Remove `HomeScreen.kt` from `allowedFiles`.
- [ ] **Step 6:** Run `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`, install, and confirm a cold start shows no numbers until real values arrive. Commit.

### Task 5: Settings

**Files:**
- Modify: `feature/settings/.../SettingsScreen.kt`, `MainSettingsScreen.kt`, `AgentSettingsScreen.kt`, `MapsSettingsScreen.kt`, `MainActivity.kt`, `UiConsistencyTest.kt`, `MainActivityChromeStateTest.kt`
- Delete: `SettingsPalette.kt`

**Interfaces:**
- Produces: routes `SETTINGS_AGENT_ROUTE = "settings/agent"`, `SETTINGS_MAPS_ROUTE = "settings/maps"`. Screens take callbacks `onOpenAgent`, `onOpenMaps`, `onOpenPackageStore`, `onOpenLibrary`, `onOpenStore`. Removes `reselectCount`, since these subpages become real routes and tab re-tap already pops to root.

- [ ] **Step 1:** Add tests: both routes select the Settings tab and show the back arrow; `routeLabel` returns "My Agent" and "Map settings".
- [ ] **Step 2:** Run `.\gradlew.bat :app:testDebugUnitTest --tests "*MainActivityChromeStateTest"`. Expected: FAIL.
- [ ] **Step 3:** Add the routes. Share the view model with `hiltViewModel(navController.getBackStackEntry(settingsRoute))`, so edits are kept across subpages.
- [ ] **Step 4:** Rebuild screens with `AppSection`, `AppRow`, `AppSwitchRow`. Remove the inner header and `SYS.READY`. Configure cards become rows, keeping tag `settings_configure_Downloads`. Add Library and Store rows. Add an expandable Details row holding the developer detail moved from Task 6. Delete `SettingsPalette.kt`.
- [ ] **Step 5:** Run `.\gradlew.bat :feature:settings:testDebugUnitTest :app:testDebugUnitTest`. Expected: PASS. Commit.

### Task 6: Library, Store and Downloads

**Files:** Modify `feature/packs/.../PacksScreen.kt`, `feature/settings/.../PackageStoreScreen.kt`, `UiConsistencyTest.kt`

- [ ] **Step 1:** Add to `CompatibleModelCatalogUiLogicTest` a pure `internal fun catalogContentState(loading: Boolean, error: String?, itemCount: Int): CatalogContentState` (`Loading`, `Empty`, `Error`, `Ready`), where loading with zero items is Loading, and loading with items is Ready. Run `:feature:packs:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 2:** Implement it and render the shared states from it in Library and Store. Check whether Downloads counts are a loading artefact (seen as 6, then 2 models) and apply the same state if so.
- [ ] **Step 3:** Remove the inner `Library`, `Store`, `Downloads` headers and back arrow, `PACKAGE MANAGER`, and `HardwareTelemetry`. Refresh Capability Check and Refresh Catalog become `AppButtonStyle.Text`. `Catalog Source Link`, ABI and core count move to Settings Details. Download buttons become Secondary. Filter pills become `AppBadge` or text tabs. Fix the clipped search field.
- [ ] **Step 4:** Move the floating folder button to the end of the search row. The spec says top bar action, but the shell owns the top bar, and a per-screen action slot is not worth adding for one button.
- [ ] **Step 5:** Remove the files from `allowedFiles`. Run `.\gradlew.bat :feature:packs:testDebugUnitTest :feature:settings:testDebugUnitTest :app:testDebugUnitTest`. Expected: PASS. Commit.

### Task 7: Assistant

**Files:** Modify `feature/chat/.../ChatScreen.kt`, `ChatSessionComponents.kt`, `UiConsistencyTest.kt`

- [ ] **Step 1:** Replace the `CURRENT CHAT` block with a plain row: session name, New, and an overflow menu with History, Export, Clear. Replace the model-missing block with `AppEmptyState`.
- [ ] **Step 2:** Remove the composer's outline and the "Line 1 Line 2 Line 3" hint, using the placeholder "Message". Send uses `AppAccent` without a gradient. Keep all `chat_composer*` tags. Remove the "Max output" and "Template source" lines around `ChatScreen.kt:2058`; they already appear in Settings diagnostics.
- [ ] **Step 3:** Remove files from `allowedFiles`. Run `.\gradlew.bat :feature:chat:testDebugUnitTest :app:testDebugUnitTest`. Expected: PASS. Check landscape with the keyboard open on the emulator. Commit.

### Task 8: Mesh

**Files:** Modify `feature/meshchat/.../ui/MeshScreens.kt`, `UiConsistencyTest.kt`

- [ ] **Step 1:** Label the channel and thread fields with `AppTextField`. Replace `MeshSectionChip` with underlined text tabs, `MeshAccentButton` with `AppButton`, and `MeshProtocolPill` with `AppBadge`. Limit monospace to IDs. Status line is plain text. Keep descriptions "Nearby peers" and "Mesh settings", and the text "Join a channel".
- [ ] **Step 2:** Remove the file from `allowedFiles`. Run `.\gradlew.bat :feature:meshchat:testDebugUnitTest :app:testDebugUnitTest`. Expected: PASS. Commit.

### Task 9: Onboarding

**Files:** Modify `feature/onboarding/.../OnboardingScreen.kt`, `ArcGaugeView.kt`, `OnboardingVisualRulesTest.kt`, `UiConsistencyTest.kt`

- [ ] **Step 1:** Update `OnboardingVisualRulesTest`: `ReadableTextColor` becomes `Color(0xFFE8E9EB)`. Run `:feature:onboarding:testDebugUnitTest`. Expected: FAIL.
- [ ] **Step 2:** Remove the gradient, noise, slide reveals and local palette. Use `AppSection`, `AppRow`, `AppButton`, `AppBadge`. Replace the arc gauge with plain text and a 1dp-track linear progress indicator. Keep the "Continue" text.
- [ ] **Step 3:** Remove files from `allowedFiles`. Run the same tests. Expected: PASS. Commit.

### Task 10: Maps chrome

**Files:** Modify `feature/maps/.../MapsScreen.kt`, `MapsBottomSheet.kt`, `MapsNavigationScreenContent.kt`, `StatusPillRow.kt`, `CompassWidget.kt`, `UiConsistencyTest.kt`

- [ ] **Step 1:** Group map controls as 8dp square buttons in one Surface column. `StatusPillRow` becomes one line of text on a solid Surface, so it stays readable on a light map. The sheet uses shared rows. Replace `SheetChoiceChip`, `SheetSecondaryButton` and `FloatingIconButton`. Do not touch map rendering, navigation or data. Keep descriptions "Open fullscreen" and "Exit fullscreen".
- [ ] **Step 2:** Remove files from `allowedFiles`. Run `.\gradlew.bat :feature:maps:testDebugUnitTest :app:testDebugUnitTest`. Expected: PASS. Confirm status text is readable on the emulator. Commit.

### Task 11: Adaptive check, cleanup and final verification

**Files:** Modify `core/ui/.../theme/Color.kt`, `components/TerraVisuals.kt`, `FRONTEND.md`, `UiConsistencyTest.kt`, and all remaining importers of old tokens

- [ ] **Step 1:** Extend `UiConsistencyTest` to fail on any old token name, `OutfitFamily`, or `SpaceGroteskFamily`. Run it. Expected: FAIL, listing remaining uses.
- [ ] **Step 2:** Migrate those uses, delete the aliases and dead `TerraVisuals.kt` effects, rename `DmMonoFamily` to `AppMonoFamily`, and empty `allowedFiles`. Delete `ic_launcher_brand` duplicates only if unreferenced.
- [ ] **Step 3:** Add `AppContentColumn` to any scrolling screen still missing it. Screenshot every screen at 360dp phone, phone landscape and 800dp tablet on `InsightTerraAudit`, and at 200% font size. Fix clipping found.
- [ ] **Step 4:** Update `FRONTEND.md` and its UI System section.
- [ ] **Step 5:** Run `.\gradlew.bat testDebugUnitTest detekt :app:assembleDebug`, then `:app:connectedDebugAndroidTest` on `InsightTerraAudit` only. Expected: all pass; report any pre-existing failures with output. Commit.

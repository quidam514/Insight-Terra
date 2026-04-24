# Insight Terra Next Updates

Date: 2026-04-21

## Current Baseline

- Emulator launch is stable.
- `:app:testDebugUnitTest --rerun-tasks` passed.
- `:feature:chat:testDebugUnitTest --rerun-tasks` passed.
- `AgentRepository.seedDefaultAgent()` now consumes any legacy preference-backed agent identity once, seeds the first DB-backed active agent from it, and clears the legacy keys so runtime agent state stays DB-authoritative.
- Home-to-chat location entry routing is fixed.
- Debug package-store configuration now defaults to embedded/offline fallback instead of noisy `10.0.2.2` failures during emulator sessions.

## Immediate Updates

### 1. Consolidate Agent Source of Truth

Priority: High

Status:
- Implemented in code on 2026-04-21 for the runtime authority and first-run migration bridge.

Why:
- Agent identity currently spans DB-backed agent entities and legacy preference fields.
- This is the highest remaining state-integrity risk in chat/model behavior.

Primary files:
- `core/data/src/main/java/com/vasyl/survivalai/core/data/preferences/AppPreferencesRepository.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/preferences/DataStoreAppPreferencesRepository.kt`
- `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/AgentRepository.kt`
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsViewModel.kt`
- `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt`

Expected update:
- Make DB-backed active agent state the only runtime authority for agent name, persona, and custom instructions.
- Keep preferences only for true app-level settings.
- Add migration/bridging only if existing stored preference values must still seed first-run agent state.

Verification:
- `./gradlew :core:data:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:maps:testDebugUnitTest :feature:chat:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`
- Optional follow-up: verify emulator shows the same active agent summary in Home, Settings, and Chat.

### 2. Reduce ChatScreen Blast Radius

Priority: High

Why:
- `ChatScreen.kt` still carries too much state orchestration and side-effect handling in one file.
- This increases regression risk for chat session lifecycle, streaming, attachments, and plant workflows.

Primary files:
- `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt`
- `feature/chat/src/test/java/com/vasyl/survivalai/feature/chat/ChatScreenLogicTest.kt`
- `feature/chat/src/test/java/com/vasyl/survivalai/feature/chat/ChatViewModelSendIntegrationTest.kt`

Expected update:
- Extract entry-action routing, send preflight gating, and attachment-intent handling into focused internal helpers.
- Keep behavior unchanged while shrinking the surface area of the main screen file.

Verification:
- Run `:feature:chat:testDebugUnitTest --rerun-tasks`.
- Re-check chat launch, attach image/file/location, and send-blocked UI on emulator.

### 3. Add Emulator-Focused Runtime Smoke Coverage

Priority: High

Why:
- Unit coverage is good, but recent debugging showed emulator-only runtime signals are still valuable.
- High-risk areas are onboarding, chat empty-state routing, package store navigation, and maps render startup.

Primary files:
- `app/src/androidTest/java/com/vasyl/survivalai/app/home/HomeScreenTest.kt`
- `feature/chat/src/androidTest/java/com/vasyl/survivalai/feature/chat/ChatComposerTest.kt`
- Add new instrumentation tests only where current coverage is missing.

Expected update:
- Add a small smoke suite that verifies:
  - app launches
  - onboarding / command center completes render
  - settings opens package store
  - chat opens and composer is visible
  - maps screen stays alive long enough to render

Verification:
- Run targeted `connectedDebugAndroidTest` tasks against the emulator.

## Near-Term Updates

### 4. Tighten Offline Package Store Semantics

Priority: Medium

Why:
- The app is offline-first, but some flows still intentionally reach external catalogs or overlays.
- The distinction between embedded fallback, remote package store, and external source catalogs should be clearer in UI and diagnostics.

Primary files:
- `core/network/src/main/java/com/vasyl/survivalai/core/network/repository/PackageStoreRepository.kt`
- `feature/packs/src/main/java/com/vasyl/survivalai/feature/packs/PacksScreen.kt`
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/PackageStoreScreen.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt`

Expected update:
- Surface when data is coming from embedded manifests versus remote package store versus external catalog APIs.
- Avoid user confusion in offline emulator/device sessions.

Verification:
- Emulator logcat should clearly show the chosen source mode.
- Package store and maps downloader UI should accurately describe fallback state.

### 5. Clean Up Settings Navigation Semantics

Priority: Medium

Why:
- Navigation is functioning, but Home/Settings/Package Store/Agent setup still relies on several nested route transitions and card actions.
- A small round of cleanup would reduce mis-tap ambiguity and improve maintainability.

Primary files:
- `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsScreen.kt`
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/MainSettingsScreen.kt`

Expected update:
- Centralize settings destination intent mapping.
- Add direct tests for package store and agent settings navigation intents.

Verification:
- Unit tests for navigation-action wiring.
- Emulator click-through from Settings main cards.

## Strategic Updates

### 6. Separate Remote Optional Services From Core Offline Boot Path

Priority: Medium

Why:
- The emulator session proved stable, but optional remote fetches can still influence startup behavior and logs.
- The boot path should make optional network activity clearly non-blocking and secondary.

Primary files:
- `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingViewModel.kt`
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/MapsRegionalCatalogRepository.kt`
- `app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt`

Expected update:
- Keep startup/UI ready without waiting on optional network-backed catalogs.
- Make all optional remote refreshes background-only and clearly labeled.

Verification:
- Cold emulator launch remains clean with networking disabled.
- No blocking error state for optional remote catalog absence.

### 7. Expand Runtime Diagnostics Export

Priority: Medium

Why:
- Diagnostics export already exists, but recent debugging showed value in capturing runtime source mode, active package-store mode, and emulator-safe launch context.

Primary files:
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsViewModel.kt`

Expected update:
- Include package-store source mode, fallback scopes, active route, and active agent/packs in diagnostics export.

Verification:
- Export a diagnostics file and verify the new fields are present.

## Recommended Execution Order

1. Reduce `ChatScreen.kt` orchestration size.
2. Add emulator-focused runtime smoke coverage.
3. Tighten offline package-store semantics.
4. Clean up settings navigation semantics.
5. Separate optional remote services from offline boot path.
6. Expand diagnostics export.

## Commands To Reuse

Unit verification:

```bash
./gradlew :app:testDebugUnitTest --rerun-tasks
./gradlew :feature:chat:testDebugUnitTest --rerun-tasks
```

Debug build:

```bash
./gradlew :app:assembleDebug
```

Emulator install and launch from Windows host:

```powershell
$sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$adb = Join-Path $sdk "platform-tools\adb.exe"
$apk = "\\wsl.localhost\Ubuntu\home\vasyl\projects\insight-terra\app\build\outputs\apk\debug\app-debug.apk"
& $adb -s emulator-5554 install -r $apk
& $adb -s emulator-5554 shell am start -W -n com.vasyl.survivalai/.app.MainActivity
```

Emulator launch command:

```powershell
powershell.exe -NoProfile -Command '$s="$env:LOCALAPPDATA\Android\Sdk"; & "$s\emulator\emulator.exe" -avd "Medium_Phone" -verbose'
```

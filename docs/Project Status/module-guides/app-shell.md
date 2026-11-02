# Module Guide: App Shell

## Purpose

The app shell starts the Android application, initializes app-level services, gates onboarding, and connects top-level Compose navigation to feature modules.

## Current Status

Partial. The shell is implemented, but the working tree contains uncommitted edits to `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt` and device runtime tests.

## Important Files

| Path | Purpose |
|---|---|
| `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt` | Main Compose entry and top-level app UI |
| `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt` | Application startup, MapLibre initialization, mesh service launch |
| `app/src/main/java/com/vasyl/survivalai/app/MainViewModel.kt` | Readiness aggregation for onboarding and installed packs |
| `app/src/androidTest/java/com/vasyl/survivalai/app/runtime/RealPackageDownloadDeviceTest.kt` | Device smoke coverage for package download |

## Public Interfaces

- Android launcher activity: `MainActivity`.
- App-level Hilt graph through modules under `core/*/di`.
- User-facing onboarding completion gate.

## Internal Flow

1. `SurvivalApp` initializes MapLibre and app startup services.
2. `MainActivity` creates the Compose root.
3. `MainViewModel` observes preferences, active agent state, model pack readiness, and map pack readiness.
4. Navigation exposes onboarding, chat, maps, packs, mesh, and settings.

## Dependencies

### Internal Dependencies

`core:data`, `core:network`, `core:ui`, `feature:onboarding`, `feature:chat`, `feature:maps`, `feature:meshchat`, `feature:packs`, and `feature:settings`.

### External Dependencies

AndroidX Activity/Compose, Hilt, MapLibre startup path, Kotlin coroutines.

## Data and State

The shell does not own persistent domain data. It reads readiness and preference state from repositories in `core:data`.

## Known Failure Modes

- Onboarding may appear complete while model or map readiness is still not usable.
- Startup can trigger mesh service behavior that requires device-level checks.
- Dirty app-shell changes must not be overwritten.

## Safe Change Rules

The weak model MAY safely:

- Update user-facing copy tied to existing state.
- Add narrow tests for existing readiness behavior.
- Adjust Compose layout without changing navigation contracts.

## Forbidden Changes

The weak model must NOT:

- Change onboarding completion semantics without reviewing all dependents.
- Remove startup service initialization.
- Rename navigation destinations without a full repo search.

## Verification Commands

```powershell
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Related Documentation

- `03_ARCHITECTURE.md`
- `06_BUILD_RUN_TEST_DEBUG.md`
- `09_CURRENT_STATUS.md`

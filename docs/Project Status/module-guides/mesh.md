# Module Guide: Mesh

## Purpose

The mesh area supports offline peer messaging through Android device transport and related local repository state.

## Current Status

Partial. Code and simulated tests exist, but physical multi-device verification is not recorded in the current docs.

## Important Files

| Path | Purpose |
|---|---|
| `feature/meshchat` | Mesh chat UI and feature behavior |
| `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/MeshRepository.kt` | Mesh-related persistence and repository behavior |
| `core/network` | Transport-related dependencies and package-store networking |
| `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt` | Startup path that can launch mesh foreground service |

## Public Interfaces

- Mesh chat feature screen.
- Foreground service startup behavior.
- Repository APIs for mesh message state.

## Internal Flow

1. App startup prepares service behavior.
2. Mesh feature interacts with repository state and transport layer.
3. UI presents peer and message state.
4. Tests cover simulated behavior where available.

## Dependencies

### Internal Dependencies

`core:data`, `core:network`, app startup, and feature UI modules.

### External Dependencies

Android foreground services and Nearby-style device transport dependencies visible in Gradle configuration.

## Data and State

Mesh owns local message and peer state through repository code. It must not bypass persistence contracts.

## Known Failure Modes

- Simulated tests can miss physical radio, permission, and service behavior.
- Startup behavior can regress if app shell changes service launch logic.
- Device permissions can differ across Android versions.

## Safe Change Rules

The weak model MAY safely:

- Add repository tests for local mesh state.
- Update UI rendering for existing state.
- Improve error messages for permission or service failures.

## Forbidden Changes

The weak model must NOT:

- Change service startup behavior without app-shell verification.
- Treat simulated transport tests as physical-device proof.
- Remove permission handling.

## Verification Commands

```powershell
./gradlew :feature:meshchat:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Related Documentation

- `05_WORKFLOWS.md`
- `09_CURRENT_STATUS.md`

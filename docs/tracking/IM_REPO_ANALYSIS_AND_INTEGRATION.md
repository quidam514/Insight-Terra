# IM Repo Analysis And Integration

Date: 2026-04-22

## Repo Selection

Active donor:

- `bitchat-android-main`

Repos moved out of active processing:

- `Temp/Repos/IM/processing/*`

## Why `bitchat-android-main`

It is the best fit for the requested donor bundle because it combines:

- BLE mesh
- optional internet relay reachability
- geohash/location channels
- channel-centric UX
- donor crypto/runtime concepts
- source-routing documentation

while remaining Android-native and structurally close to the current Insight Terra module layout.

## Features Evaluated In This Session

Selected and implemented:

- donor-style thread model:
  - direct
  - channel
  - geohash
- donor-style protocol metadata:
  - thread type
  - thread key
  - transport scope
  - security mode
  - route hop list
- signed mesh identity envelopes backed by persisted key material
- source-routed relay forwarding with topology gossip announcements
- hybrid transport binding:
  - BLE local mesh
  - IM internet relay lane
- foreground service runtime ownership
- IM UI entry points for channel and geohash threads
- Room migration for the expanded conversation schema
- persisted thread re-registration on startup
- private direct relay enforcement without plaintext downgrade
- bounded relay resend queue with acknowledgement removal
- nearby-only peer presentation and runtime reset on history clear
- screen lifecycle cleanup so the foreground runtime keeps ownership of scanning

Still pending for deeper donor parity:

- real cross-device external Nostr relay interoperability
- stronger remote key exchange / encryption negotiation
- topology diagnostics UI and device-manager style network health tooling beyond the current compact status card

## Files Changed

- `core/data/.../MeshConversationEntity.kt`
- `core/data/.../MeshConversationDao.kt`
- `core/data/.../SurvivalDatabase.kt`
- `core/data/.../SurvivalDatabaseMigrations.kt`
- `feature/meshchat/.../MeshStores.kt`
- `feature/meshchat/.../RoomMeshStores.kt`
- `feature/meshchat/.../DefaultMeshChatRepository.kt`
- `feature/meshchat/.../MeshPresentationRepository.kt`
- `feature/meshchat/.../MeshEnvelope.kt`
- `feature/meshchat/.../MeshMessageCodec.kt`
- `feature/meshchat/.../MeshRuntimeController.kt`
- `feature/meshchat/.../MeshForegroundService.kt`
- `feature/meshchat/.../HybridMeshTransportManager.kt`
- `feature/meshchat/.../transport/nostr/NostrInternetTransportManager.kt`
- `feature/meshchat/.../identity/DefaultMeshIdentityManager.kt`
- `feature/meshchat/.../MeshViewModels.kt`
- `feature/meshchat/.../MeshScreens.kt`
- `feature/meshchat` tests covering repository, mapper, and codec behavior
- `app/.../SurvivalApp.kt`

## Validation

Verified in this session:

- `./gradlew :feature:meshchat:testDebugUnitTest`
- `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.data.MeshPresentationRepositoryTest" --no-daemon`
- `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrPendingPublishQueueTest" --no-daemon`
- `./gradlew :app:assembleDebug`

## Notes

This file should continue as the running audit as donor features are integrated from `bitchat-android-main` into Insight Mesh.

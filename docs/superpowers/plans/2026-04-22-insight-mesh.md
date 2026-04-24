# Insight Mesh Bitchat-Android Donor Integration Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild `feature:meshchat` around `bitchat-android-main` as the primary donor so Insight Mesh supports donor-grade BLE mesh runtime, channels, location/geohash flows, optional internet relay transport, routing metadata, and crypto-backed identity without breaking the existing app shell.

**Architecture:** Preserve Insight Terra as the source of truth by adapting donor ideas into the existing modular Android app. Expand the current mesh data model from direct peer chat into a transport-aware IM domain with peer chats, named channels, and geohash/location channels backed by shared persistence, service-owned runtime state, and a unified presentation repository. Keep BLE mesh as the offline-first primary path while adding optional Nostr-backed reachability, channel/location metadata, and donor-inspired routing/crypto primitives behind app-owned interfaces.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Room, DataStore, Android BLE, foreground services, Coroutines/Flow, donor-derived crypto/runtime logic from `bitchat-android-main`.

---

### Task 1: Donor Consolidation And Audit Baseline

**Files:**
- Create: `docs/tracking/IM_REPO_ANALYSIS_AND_INTEGRATION.md`
- Modify: `docs/meshchat-reference-analysis.md`
- Modify: `docs/meshchat-implementation-notes.md`

- [ ] Replace the old multi-donor MVP notes with `bitchat-android-main` as the only active donor.
- [ ] Record the donor features that must exist in Insight Mesh after this pass:
  - BLE foreground runtime and connection lifecycle
  - channel messaging
  - geohash/location channels
  - crypto/key state
  - route metadata and topology diagnostics
  - optional internet/Nostr transport path
- [ ] Record explicitly rejected or deferred areas only if they are blocked by platform constraints discovered during implementation.

### Task 2: Processing Folder Cleanup

**Files:**
- Create: `Temp/Repos/IM/processing/`

- [ ] Move every repo in `Temp/Repos/IM` except `bitchat-android-main` into `Temp/Repos/IM/processing/`.
- [ ] Keep `bitchat-android-main` in place as the active donor root.
- [ ] Verify the donor path and processing folder layout after the move.

### Task 3: Domain Model Expansion

**Files:**
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/entity/MeshConversationEntity.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/entity/MeshMessageEntity.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/entity/MeshPeerEntity.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MeshConversationDao.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MeshMessageDao.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MeshPeerDao.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabase.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabaseMigrations.kt`
- Test: `core/data/src/test/`

- [ ] Add failing tests for channel conversations, geohash conversations, per-message transport metadata, encryption state, and route metadata persistence.
- [ ] Expand mesh entities so IM can persist:
  - direct peer conversations
  - named channels
  - geohash/location channels
  - transport kind and reachability
  - route/path metadata
  - message security state
- [ ] Register any required Room migration updates.

### Task 4: Settings, Identity, And Key Material

**Files:**
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/preferences/AppPreferencesRepository.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/preferences/DataStoreAppPreferencesRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/identity/MeshIdentityManager.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/identity/DefaultMeshIdentityManager.kt`
- Create: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/identity/MeshIdentityManagerTest.kt`

- [ ] Add failing tests for persistent mesh identity, signing/encryption key persistence, and feature toggles for internet/location/channel behavior.
- [ ] Add donor-aligned settings for:
  - display alias
  - channel retention behavior
  - location/geohash enablement
  - internet relay/Nostr enablement
  - background runtime
  - routing/diagnostics toggles
- [ ] Implement app-owned identity and key material storage without hard-coding donor package assumptions.

### Task 5: Protocol And Transport Contracts

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/protocol/MeshEnvelope.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/protocol/MeshMessageCodec.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/protocol/MeshDuplicateFilter.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/MeshTransportModels.kt`
- Test: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/protocol/`

- [ ] Add failing tests for versioned envelopes carrying:
  - direct messages
  - channel messages
  - geohash/location messages
  - route metadata
  - crypto metadata
  - ACK and relay behavior
- [ ] Expand the codec and duplicate filter for donor-style routing and richer message types.
- [ ] Keep transport interfaces app-owned so BLE and optional internet transport share one domain contract.

### Task 6: BLE Runtime Hardening

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshTransportManager.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshConstants.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshPermissionManager.kt`
- Create: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/service/`
- Test: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/transport/`

- [ ] Add failing tests for route-aware peer events, channel announcement handling, and background runtime availability.
- [ ] Port the donor ideas for:
  - foreground mesh service ownership
  - connection-health enforcement
  - topology gossip hooks
  - improved relay/TTL handling
- [ ] Keep BLE as the primary offline transport.

### Task 7: Optional Internet Relay Transport

**Files:**
- Create: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/`
- Create: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/di/MeshChatBindings.kt`

- [ ] Add failing tests for optional internet reachability state and transport selection.
- [ ] Implement a scoped internet relay path inspired by donor Nostr architecture behind IM transport abstractions.
- [ ] Keep BLE-first behavior and avoid making internet a requirement for the IM module to function.

### Task 8: Repository And Presentation Rebuild

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshStores.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/RoomMeshStores.kt`
- Test: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/data/MeshChatRepositoryTest.kt`

- [ ] Add failing tests for:
  - direct vs channel send paths
  - geohash conversation creation
  - transport fallback selection
  - queued delivery across service restarts
  - route/topology state propagation
- [ ] Rebuild the repository so IM owns the donor features through app-local stores and use cases instead of donor-global services.

### Task 9: UI, Navigation, And Settings Integration

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshViewModels.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshScreens.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/MeshRoutes.kt`
- Modify: `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/ui/`

- [ ] Add failing tests for the expanded IM surfaces.
- [ ] Expand IM UI to support:
  - peer chats
  - channels
  - location/geohash channels
  - transport/security status
  - topology/diagnostics entry points
- [ ] Wire settings and permissions so every surfaced control has real backing logic.

### Task 10: Verification And Audit Update

**Files:**
- Modify: `docs/tracking/meshchat-validation-checklist.md`
- Modify: `docs/tracking/ROADMAP.md`
- Modify: `docs/tracking/IM_REPO_ANALYSIS_AND_INTEGRATION.md`

- [ ] Run focused meshchat unit tests after each feature slice.
- [ ] Run a build that proves the app and mesh module still compile.
- [ ] Update the running audit with:
  - donor kept
  - repos moved aside
  - features adopted
  - files changed
  - validation evidence

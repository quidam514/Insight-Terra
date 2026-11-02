# Insight Mesh Completion Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is a historical plan for mesh implementation. Unit-level mesh work is broad, but physical multi-device validation remains a release blocker in `ROADMAP.md`. Execute new mesh work from `docs/next_updates.md`, not from this checklist alone.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Complete the existing Insight-native mesh chat workflow with robust BLE transport, relay, identity, queueing, runtime, and UI integration while using Bitchat only as an architectural reference.

**Architecture:** Keep the current `MeshEnvelope`/repository/transport structure. Add minimal focused support types for BLE operation sequencing, bounded reassembly, authenticated sender handling, and relay state rather than replacing the protocol or importing Bitchat code.

**Tech Stack:** Kotlin, Android BLE GATT, Room, Hilt, Kotlin coroutines/Flow, Jetpack Compose.

---

## File Structure

- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshTransportManager.kt` for GATT operation sequencing, chunk bounds, scan failure handling, and send failure propagation.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshConstants.kt` for chunk/reassembly limits.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/protocol/MeshMessageType.kt` if a final delivery receipt type is missing.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt` for signature-before-dedupe, final delivery receipt handling, relay forwarding, queue flushing, and visible/read behavior.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshContactPayloads.kt` to carry public key material in profile/QR payloads.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt` for contact chat availability and QR/profile key persistence.
- Modify `core/data/src/main/java/com/vasyl/survivalai/core/data/db/entity/MeshMessageEntity.kt`, `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MeshMessageDao.kt`, and `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabaseMigrations.kt` only if schema support is necessary.
- Modify `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshScreens.kt` and `MeshViewModels.kt` for contact chat actions, real status display, and permission-aware runtime actions.
- Modify `feature/meshchat/src/main/AndroidManifest.xml` for missing camera/base foreground permissions if absent.

## Tasks

### Task 1: Harden BLE Chunking And GATT Sequencing

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshTransportManager.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshConstants.kt`

- [x] Add bounded chunk constants: max chunks, max active reassemblies, reassembly timeout, operation timeout.
- [x] Replace tight-loop characteristic writes with callback-driven one-at-a-time writes.
- [x] Start payload writes only after notification descriptor setup succeeds or is known unnecessary.
- [x] Require all chunk indexes before decode; reject missing, duplicated-invalid, oversized, expired, or zero-total chunk sets.
- [x] Add scan failure handling that updates transport availability with a useful error message.
- [x] Do not run tests until approved.

### Task 2: Make Envelope Authentication And Dedupe Safer

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshContactPayloads.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt`

- [x] Add public-key encoding to profile and QR payloads while preserving parse tolerance for existing payloads.
- [x] Persist discovered public keys for peers when profile/QR payloads provide them.
- [x] Verify signatures before duplicate filtering when a peer key is known.
- [x] Do not let invalid unsigned spoof envelopes poison duplicate state.
- [x] Remove mutable TTL from the canonical signature payload.
- [x] Keep bootstrap behavior for unknown peers conservative: no trust upgrade by display name alone.
- [x] Do not run tests until approved.

### Task 3: Separate Hop Acceptance From Final Delivery

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/protocol/MeshMessageType.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/ble/BleMeshTransportManager.kt`

- [x] Add or reuse a receipt envelope type for final-recipient delivery.
- [x] Treat BLE transport ACK as hop accepted for routed messages.
- [x] Mark direct one-hop messages delivered on hop ACK only when the target is the final recipient.
- [x] Emit final delivery receipts from final recipients and process them to mark outbound messages delivered.
- [x] Do not run tests until approved.

### Task 4: Complete Relay And Queue Flushing

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshStores.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/RoomMeshStores.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt` if summaries need relay counts.

- [x] Relay direct routed envelopes by next hop with TTL decrement and previous-hop exclusion.
- [x] Relay channel/location broadcast envelopes with TTL decrement, duplicate loop prevention, and inbound-peer exclusion.
- [x] Flush direct queued messages when a route is learned, not only when the final peer appears nearby.
- [x] Flush queued channel/geohash messages when BLE/Nostr transport becomes available.
- [x] Preserve existing Nostr fallback behavior.
- [x] Do not run tests until approved.

### Task 5: Complete Runtime And UX Integration

**Files:**
- Modify: `feature/meshchat/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/vasyl/survivalai/app/SurvivalApp.kt` only if permission-gated startup can be done safely without new architecture.
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshScreens.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshViewModels.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt`

- [x] Declare missing camera and base foreground-service permissions if absent.
- [x] Keep background mesh owned by the foreground service and avoid UI lifecycle stops disabling service-owned runtime.
- [x] Add Chat action to saved contact cards; explain pending contacts.
- [x] Replace hardcoded mesh stats with actual nearby/contact/conversation/relay values or remove the fake stats.
- [x] Surface hop count, relay flag, transport, retry, and error state in message rows where available.
- [x] Keep location/path opt-in semantics unchanged and permission-aware.
- [x] Do not run tests until approved.

### Task 6: Deferred Verification When Approved

**Files:**
- Verify: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/**`
- Verify: `core/data/src/test/**` if schema changes are made.

- [x] Run `./gradlew.bat :feature:meshchat:testDebugUnitTest`.
- [x] Run `./gradlew.bat :app:assembleDebug`.
- [x] Run `git diff --check`.
- [ ] Device-check BLE discovery, multi-chunk send, relayed direct send, channel relay, notification tap/open, and contact chat navigation.

## Self-Review

- Spec coverage: all design requirements map to Tasks 1-6.
- Placeholder scan: no placeholders or unresolved decisions remain.
- Type consistency: all referenced files and concepts exist in the current project or are introduced as minimal modifications.
- User constraint: no test commands are run during implementation until explicitly approved.

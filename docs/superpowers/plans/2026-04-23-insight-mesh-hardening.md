# Insight Mesh Hardening Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Harden Insight Mesh startup recovery, relay correctness, queueing/privacy, runtime ownership, and diagnostics without breaking existing Insight Terra architecture.

**Architecture:** Keep the existing Room plus repository plus transport split, but tighten the contracts around transport state and runtime reset. The repository remains the policy layer that decides when to send, queue, relay, restore, and clear state; BLE and relay managers remain transport implementations behind the shared transport interface.

**Tech Stack:** Kotlin, Coroutines/Flow, Hilt, Room, Compose, Android foreground services, BLE, OkHttp WebSocket.

---

### Task 1: Add Failing Repository Regression Tests

**Files:**
- Modify: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/data/MeshChatRepositoryTest.kt`

- [ ] Add failing tests for persisted thread restoration, runtime reset after clear-history, queued direct sends waiting for relay keys, and flush on non-nearby peer capability discovery.
- [ ] Run: `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.data.MeshChatRepositoryTest"`
- [ ] Confirm the new cases fail for the expected reason before production edits.

### Task 2: Add Failing Relay Transport Tests

**Files:**
- Modify: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrInternetTransportManagerTest.kt`
- Create: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrRelayManagerTest.kt`

- [ ] Add failing tests for private direct relay sends refusing plaintext fallback when no peer relay key is known.
- [ ] Add failing tests for relay queue acknowledgement and reconnect resend semantics.
- [ ] Run the focused mesh relay tests and confirm they fail first.

### Task 3: Extend Transport Contracts For Recovery And Diagnostics

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/MeshTransportModels.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/HybridMeshTransportManager.kt`
- Modify: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/transport/MeshRuntimeControllerTest.kt`
- Modify: `feature/meshchat/src/test/java/com/vasyl/survivalai/feature/meshchat/data/MeshChatRepositoryTest.kt`

- [ ] Add shared runtime diagnostics and explicit thread-reset support to the transport boundary.
- [ ] Add peer update semantics that let the repository flush queued work when relay reachability changes without falsely marking peers nearby.
- [ ] Update transport test doubles and focused tests.

### Task 4: Implement Repository Recovery, Queueing, And Reset Behavior

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/DefaultMeshChatRepository.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshStores.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/RoomMeshStores.kt`

- [ ] Restore persisted channel and geohash registrations during repository startup.
- [ ] Queue direct internet messages until a private relay path is actually available.
- [ ] Flush queued direct messages when a peer gains relay reachability.
- [ ] Reset in-memory topology, duplicate state, pending timers, and thread registrations when mesh data is cleared.
- [ ] Keep TTL and relay behavior safe during forwarding.

### Task 5: Implement Relay Transport Hardening

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrInternetTransportManager.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/transport/nostr/NostrRelayManager.kt`

- [ ] Remove plaintext fallback for direct relay sends.
- [ ] Emit peer updates when relay identity information is learned.
- [ ] Track relay diagnostics and registered thread counts.
- [ ] Bound queued relay publishes and remove them on relay acceptance.

### Task 6: Fix Nearby Filtering And Presentation Integration

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/data/MeshPresentationRepository.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/db/dao/MeshPeerDao.kt`

- [ ] Ensure the nearby peer screen observes nearby peers only.
- [ ] Expose mesh diagnostics to the presentation layer alongside availability and settings state.

### Task 7: Update ViewModels And Screens

**Files:**
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshViewModels.kt`
- Modify: `feature/meshchat/src/main/java/com/vasyl/survivalai/feature/meshchat/ui/MeshScreens.kt`

- [ ] Remove screen-driven pause/resume ownership of the service runtime.
- [ ] Surface diagnostics and send/queue state clearly in IM screens.
- [ ] Make clear-history fully wired to runtime reset, not just database deletion.

### Task 8: Update Audit Notes And Validation Checklist

**Files:**
- Modify: `docs/meshchat-implementation-notes.md`
- Modify: `docs/meshchat-reference-analysis.md`
- Modify: `docs/tracking/IM_REPO_ANALYSIS_AND_INTEGRATION.md`
- Modify: `docs/tracking/meshchat-validation-checklist.md`

- [ ] Record the adopted donor-inspired hardening features.
- [ ] Record intentionally rejected donor behaviors for this pass.
- [ ] Add the exact verification commands and outcomes.

### Task 9: Validate And Patch Until Clean

**Files:**
- Modify whatever files fail verification

- [ ] Run: `./gradlew :feature:meshchat:testDebugUnitTest`
- [ ] Run: `./gradlew :feature:meshchat:lintDebug`
- [ ] Run: `./gradlew :app:assembleDebug`
- [ ] Fix any breakages found and re-run until the impacted mesh flows are clean.

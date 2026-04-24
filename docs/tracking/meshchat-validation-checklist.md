# IM (Insight Mesh) Validation Checklist

Last updated: 2026-04-23

## Automated Verification

- [x] `./gradlew :feature:meshchat:testDebugUnitTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.data.MeshConversationSummaryMapperTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageCodecTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.data.MeshChatRepositoryTest"`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrProtocolModelsTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrMeshBridgeTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrPrivateMessageProtocolTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrInternetTransportManagerTest`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.data.MeshPresentationRepositoryTest" --no-daemon`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrPendingPublishQueueTest" --no-daemon`
- [x] `./gradlew :feature:meshchat:compileDebugKotlin`
- [x] `./gradlew :app:compileDebugKotlin`
- [x] `$env:GRADLE_OPTS='-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8'; ./gradlew :app:assembleDebug --no-daemon`
- [x] `./gradlew :app:testDebugUnitTest --tests "com.vasyl.survivalai.app.MainActivityChromeStateTest"`
- [x] `./gradlew :app:testDebugUnitTest :app:assembleDebug '-Pksp.incremental=false'`
- [x] `./gradlew :feature:meshchat:testDebugUnitTest --no-daemon`
- [x] `./gradlew :feature:meshchat:lintDebug --no-daemon`
- [x] `./gradlew :app:assembleDebug --no-daemon`

## Behavior Covered In JVM Tests

- [x] Queue outbound messages when a peer is unavailable
- [x] Move nearby outbound messages into `SENDING`
- [x] Mark outbound messages `DELIVERED` on ACK
- [x] Requeue timed-out outbound messages while retry budget remains
- [x] Fail outbound messages after bounded retry exhaustion
- [x] Suppress duplicate inbound message persistence
- [x] Flush queued messages when a peer reappears
- [x] Clear unread state when a conversation is opened
- [x] Mark peers unavailable after a transport loss event
- [x] Preserve full UUID peer IDs in BLE advertisement payloads
- [x] Create stable channel conversations without peer bindings
- [x] Create geohash conversations without peer bindings
- [x] Preserve donor-style thread and route metadata in encoded mesh envelopes
- [x] Map channel summaries without requiring a peer row
- [x] Sign outbound channel and geohash envelopes
- [x] Build donor-style direct Nostr events with recipient and route metadata
- [x] Subscribe to a direct Nostr inbox keyed by local peer ID
- [x] Map direct Nostr relay events back into direct IM envelopes
- [x] Wrap internet direct messages as donor-style NIP-17 gift wraps
- [x] Decrypt incoming gift-wrap direct messages back into IM envelopes
- [x] Learn remote relay public keys from identity announcements without a schema bump
- [x] Route direct internet fallback through the private Nostr lane when a peer advertises relay capability
- [x] Keep direct relay messages queued until a private relay key exists instead of downgrading them into plaintext relay events
- [x] Learn relay paths from topology gossip announcements
- [x] Forward source-routed messages without persisting them locally
- [x] Stop route forwarding when TTL is exhausted
- [x] Re-register persisted channel and geohash threads on startup
- [x] Show only nearby peers in the nearby device surface
- [x] Clear runtime-only mesh state together with local mesh history
- [x] Foreground runtime controller starts and stops transport ownership cleanly

## Manual Device Validation Still Required

- [ ] BLE discovery between two physical Android devices
- [ ] Message exchange both directions across physical devices
- [ ] Out-of-range recovery with queued resend
- [ ] Channel broadcast propagation across multiple physical hops
- [ ] Geohash thread propagation over internet relay lane
- [ ] Foreground service restart / sticky recovery after app process pressure
- [ ] Permission denial / grant recovery on Android 12+
- [ ] Bluetooth disabled / re-enabled recovery
- [ ] Process death and relaunch persistence verification
- [ ] Confirm expected internet relay traffic only for hybrid / geohash threads
- [ ] Confirm donor-style private Nostr interoperability with a second physical device and external relay set

## Not Yet Verified In This Session

- [ ] Full physical-device BLE behavior still requires field validation

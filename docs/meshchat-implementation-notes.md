# IM (Insight Mesh) - Implementation Notes

## Current Donor Strategy

Insight Mesh is being rebuilt around `bitchat-android-main` as the primary donor.

Current status:

- sole active donor: `Temp/Repos/IM/bitchat-android-main`
- all other staged IM repos moved to `Temp/Repos/IM/processing`

## What Changed In This Session

### Hardening Pass

- persisted channel and geohash threads are now re-registered on repository startup so relay-backed conversations recover after process death and cold start.
- direct relay sends no longer fall back to public plaintext events when a peer relay key has not been learned yet.
- relay identity announcements now emit a transport peer update without falsely marking the peer as BLE-nearby, which allows queued relay-bound direct messages to flush when a private path becomes available.
- relay resend bookkeeping now uses a bounded pending-publish queue that drops acknowledged relay targets instead of replaying every published event forever.
- source-routed relay forwarding now stops when TTL is exhausted instead of forwarding a zero-life envelope.
- the Nearby screen now observes nearby peers only.
- IM screens no longer pause the service-owned scan runtime on navigation changes.
- clearing mesh history now resets runtime-only topology, duplicate-filter, timer, and registered-thread state in addition to clearing persisted rows.
- mesh settings now show current runtime state and require an explicit confirmation before clearing local mesh history.

### Data Model

- `mesh_conversations` now supports donor-style non-peer threads.
- direct peer chats remain supported.
- channel threads and geohash threads can now exist as first-class IM conversations.

New conversation metadata:

- `conversationType`
- `threadKey`
- `transportHint`
- `securityMode`

### Protocol

- mesh envelopes now preserve donor-style routing and thread metadata.
- versioned envelopes can now carry:
  - channel message context
  - location/geohash context
  - transport scope
  - security mode
  - relay hop list
- direct, channel, location, and announcement message types are now part of the IM protocol surface.
- outbound envelopes are now signed with persisted local mesh identity keys.

### Runtime / Transport

- IM now has a foreground-service-owned mesh runtime.
- app startup brings up `MeshForegroundService`, which starts mesh runtime and scan ownership outside the screen lifecycle.
- transport binding is now hybrid:
  - BLE remains the local mesh carrier
  - a donor-style internet relay lane is available through the IM transport boundary
- repository send logic now routes by thread type instead of assuming peer-bound direct chat only.
- the relay-backed Nostr lane now subscribes to a direct-message inbox keyed to the local peer ID, so internet direct messages can be received without piggybacking on a channel or geohash subscription.
- Nostr event mapping is now handled by a dedicated bridge that normalizes:
  - direct relay events
  - channel relay events
  - geohash relay events
- direct internet messages now use donor-style NIP-17 wrapping:
  - kind `14` rumors for direct payloads
  - kind `13` sealed events
  - kind `1059` gift wraps for recipient delivery
- remote relay keys are now learned into peer capabilities without a schema bump.
- runtime startup now publishes an identity announcement on the relay lane and subscribes for remote identity announcements so peers can discover each other's Nostr public keys across processes and devices.
- known relay-capable peers now receive direct-message internet fallback automatically even when their mesh transport type is still BLE-oriented in local storage.
- channel sends broadcast locally and publish to the internet transport lane.
- geohash sends publish to the internet transport lane and can still fan out over local mesh.
- topology announcements now teach neighbor reachability and feed a route graph for multi-hop delivery.
- direct messages can now source-route through learned next hops when the destination peer is not directly nearby.

### Presentation/UI

- conversation summaries no longer assume every IM thread maps to a peer.
- mesh home screen now allows opening:
  - `#channel` threads
  - geohash threads
- conversation screen now reflects thread type and transport hint.

### Database Safety

- Room database version advanced from `10` to `11`.
- a `10 -> 11` migration now rebuilds `mesh_conversations` with the new schema instead of silently relying on a version mismatch.

## Verification Performed

- `./gradlew :feature:meshchat:testDebugUnitTest`
- `$env:GRADLE_OPTS='-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8'; ./gradlew :app:assembleDebug --no-daemon`

Focused test evidence for landed slices:

- `MeshChatRepositoryTest`
- `MeshPresentationRepositoryTest`
- `MeshConversationSummaryMapperTest`
- `MeshMessageCodecTest`
- `NostrPendingPublishQueueTest`
- `MeshRuntimeControllerTest`
- `NostrMeshBridgeTest`
- `NostrInternetTransportManagerTest`
- `NostrPrivateMessageProtocolTest`
- `NostrProtocolModelsTest`

Build notes:

- `:app:assembleDebug` initially failed after the Nostr crypto dependency landed because `bcprov-jdk18on:1.78.1` duplicated the existing `bcprov-jdk15to18:1.72` classes already pulled in by `pdfbox-android`.
- meshchat was moved onto `bcprov-jdk15to18:1.72`, which removed the duplicate-class failure.
- the Gradle daemon then crashed from native-memory pressure on this workstation while `core:llm` native tasks were running; the final assembly verification passed with a smaller single-use Gradle heap.

## Still Missing For Full Donor Parity

- physical multi-device validation of BLE broadcast and relay behavior
- field validation of donor-compatible private-message interoperability against separate devices/processes and external relays
- deeper topology visualization beyond the current compact runtime status card
- deeper donor parity for device-manager style health heuristics and store-forward backlog policies

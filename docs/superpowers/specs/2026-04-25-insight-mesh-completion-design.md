# Insight Mesh Completion Design

## Current Status Notice

Status date: 2026-05-14. This design remains useful historical context for mesh architecture, but physical multi-device validation is still unresolved. Current execution guidance lives in `docs/next_updates.md`.

## Scope

Complete the existing Insight Mesh workflow using Bitchat only as a reference for proven mesh patterns. Do not connect to Bitchat, import Bitchat code, or make Insight Mesh wire-compatible with Bitchat. Keep changes cohesive with the existing `feature/meshchat`, `core/data`, settings, maps, and app runtime structure.

Tests are not run during implementation until explicitly approved.

## Architecture

Insight Mesh remains protocol-native with these focused improvements:

- BLE transport owns connection-level GATT sequencing, MTU/descriptor/write callbacks, and bounded chunk reassembly.
- Repository owns envelope validation, authenticated duplicate handling, message persistence, relay decisions, and queue flushing.
- Room persistence gains the smallest schema/DAO support needed for authenticated message uniqueness, seen/delivery state, and transactional message/conversation updates.
- UI surfaces actual mesh status and lets contacts start conversations through existing navigation flows.
- Foreground runtime remains the long-running owner of BLE mesh activity, with permission-aware startup and clear notification behavior.

## Required Behavior

- BLE sends one GATT operation at a time and reports failure on rejected writes or timeout.
- Chunk reassembly rejects malformed or oversized fragment sets, requires all chunks, and expires incomplete buffers.
- Signed mesh envelopes are verified before duplicate filtering for known or key-bearing peers.
- Profile and QR payloads carry the local signing public key or fingerprint so contacts can be bound to identity, not just display name.
- Mutable fields such as TTL are not part of the canonical signature payload.
- Direct source-route relay and channel/location broadcast relay decrement TTL, exclude the previous hop, and avoid loops.
- BLE hop ACKs no longer mean final delivery for routed messages; final delivery is represented by an explicit receipt from the destination when available.
- Queued messages flush when direct peers appear, routes are learned, or relevant transports become available.
- Clear-data and runtime reset clear all runtime-only suppression/relay state.
- Contact cards can open chat for saved contacts; pending contacts explain why chat is unavailable.
- UI removes hardcoded mesh stats and shows real relay/hop/transport/status details already persisted.

## Data Flow

1. Transport receives bytes, reassembles bounded chunks, and emits decoded envelopes only after transport-level validation.
2. Repository resolves sender identity, validates signatures when possible, then applies duplicate filtering.
3. Repository persists message and conversation summary atomically where Room is available.
4. Repository processes local delivery, final delivery receipt, or relay forwarding based on recipient, thread type, route, and TTL.
5. UI observes summaries/messages/settings and displays real runtime state.

## Error Handling

- GATT operations have explicit failure and timeout paths.
- Malformed fragments and envelopes are dropped without poisoning duplicate state.
- Unknown unsigned user messages are accepted only through an explicit bootstrap/TOFU path and should not upgrade trust silently.
- Queue retries preserve errors and do not mark final delivery from hop acceptance.

## Non-Goals

- No Bitchat wire compatibility.
- No Noise encryption layer in this pass unless existing Insight interfaces already support it cleanly.
- No background location expansion beyond current opt-in behavior unless required permissions and UX are already present.
- No unrelated app, chat, onboarding, or settings refactors.

## Verification Plan

When test execution is allowed, run targeted mesh unit tests, core data migration/schema checks, and `:app:assembleDebug`. Device validation should cover BLE permission grant/deny, discovery, multi-chunk send, relayed direct send, channel relay, notifications, and contact chat navigation.

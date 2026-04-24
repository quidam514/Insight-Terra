# Insight Mesh Hardening Design

## Goal

Bring the current Insight Mesh implementation up to a production-grade baseline by hardening transport correctness, startup recovery, runtime ownership, peer filtering, and operator visibility while keeping the module native to Insight Terra's architecture and offline-first product shape.

## Current State Summary

The current module already has the right broad structure for Insight Terra:

- Room-backed mesh peers, conversations, and messages
- a repository-owned protocol and routing layer
- BLE and relay-backed transports behind a shared transport interface
- a foreground service runtime owner
- Compose screens and ViewModels wired into app navigation

The main gaps are not missing scaffolding but missing correctness and continuity in the live flows:

- persisted channel and geohash threads are not re-registered after cold start
- direct internet sends can fall back to public plaintext when the peer relay key is unknown
- relay publishing keeps an unbounded resend queue and can duplicate messages after reconnect
- UI screen lifecycle currently disables scanning even though the runtime is service-owned
- nearby peer UI reads all peers instead of nearby peers only
- clear-history only clears the database and leaves runtime caches/subscriptions alive
- transport health is under-exposed in the UI despite hybrid runtime behavior

## Donor Behaviors Worth Adopting

The donor repo is stronger in the following areas and those ideas fit Insight Terra cleanly:

- startup/runtime ownership by the foreground service instead of screen lifecycle
- route-aware messaging with better continuity when peers or routes appear later
- stronger relay hygiene and privacy expectations for direct internet traffic
- better operator-facing status and diagnostics for mesh state
- more careful handling of peer discovery state, runtime backgrounding, and long-lived sessions

## Donor Behaviors Intentionally Not Adopted

These are intentionally not part of this pass:

- donor package structure, naming, or user-facing language
- donor-specific UI metaphors that do not fit Insight Terra's current screens
- a second parallel state system for mesh runtime
- Tor-specific transport or donor-only crypto ceremony that would require a separate architectural lane
- file/media transfer flows because the current Insight Terra IM model does not yet have attachment transport support wired end-to-end

## Design

### 1. Runtime Ownership And Recovery

The foreground service remains the single owner of runtime start/stop. Mesh screens stop controlling scan lifecycle directly. The repository restores persisted channel and geohash thread registrations on startup so relay subscriptions survive process death and app restart.

### 2. Safer Transport Semantics

Direct relay sends must remain private. If a peer is out of BLE reach and has no learned relay key, the message stays queued instead of being published publicly. When the relay identity becomes known later, the repository flushes queued outbound direct messages.

Relay publishing should behave like a bounded resend buffer instead of an ever-growing replay list. Sent events should be removed when acknowledged by the relay. Reconnect should only resend still-pending events.

### 3. Runtime State Hygiene

Runtime-only state such as topology links, duplicate windows, delivery timers, and registered relay threads must have an explicit reset path. Clearing mesh history should reset both persistence and runtime memory so the UI and transport stack do not keep acting on deleted state.

### 4. Presentation And Diagnostics

Insight Mesh should expose a compact diagnostics model suitable for production settings and field use:

- BLE availability/scanning state
- relay connected/disconnected state
- nearby peer count
- registered thread count
- queued outbound message count

This remains in existing IM screens/settings instead of introducing a donor-style manager screen.

### 5. UX Corrections

Nearby peers should only show nearby peers. Conversation send failures should be visible. Mesh settings should surface actual runtime state, not only static preferences. Clear-history should be explicit and fully wired.

## Data Flow

1. App/service starts mesh runtime.
2. Repository bootstraps persisted thread registrations and runtime state observers.
3. BLE and relay transports emit peer and envelope events into the shared transport interface.
4. Repository persists messages, updates peer state, learns routes and relay capabilities, and flushes queued work when a viable path appears.
5. Presentation repository combines database state with transport diagnostics into UI state.

## Error Handling

- Unknown relay key for direct relay send: queue locally, retain error reason, retry when peer capability update arrives.
- Relay disconnect: keep pending publish queue bounded and retry on reconnect.
- Clear-history: clear persistence, cancel pending timers, reset route graph and registered threads, then rebuild clean runtime subscriptions.

## Testing Scope

Add regression coverage for:

- persisted thread registration recovery
- nearby-peer filtering
- no-plaintext direct relay fallback
- queued direct-message flush after relay capability discovery
- relay queue acknowledgement/reconnect behavior
- runtime reset semantics
- screen/runtime behavior no longer pausing service-owned scanning

## Implementation Sections

1. Transport and repository correctness
2. Runtime reset/recovery hooks
3. Presentation diagnostics and UX fixes
4. Settings/runtime integration and validation

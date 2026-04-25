# Offline Contract

This document defines expected behavior when the device has no internet connectivity.

## Offline-Required Flows

- `feature/chat`: local session history, local model usage, and attachment handling continue without network.
- `feature/meshchat`: local peer discovery/messaging paths remain functional over BLE runtime.
- `feature/maps`: map UI, telemetry, saved places/tracks, and map-to-chat attachments degrade gracefully.
- `feature/settings`: local runtime/settings inspection remains available.

## Network-Optional Flows

- `feature:packs`: remote catalog browsing can require network, but local installed-package management must still work.
- `feature:onboarding`: network may be required for initial downloads; existing local setup must remain readable offline.
- Node services (`backend/`, `Insight Package Store/`) are optional for local/offline Android core flows.

## Degradation Rules

- No silent failures for network-dependent actions.
- Show explicit user-visible offline/fallback state.
- Do not crash core screens when remote sources are unreachable.

## Validation Minimum

- Run airplane-mode smoke tests for chat, meshchat, maps, and settings before release.
- Record any network-required path exceptions in `ROADMAP.md` or `RELEASE.md`.

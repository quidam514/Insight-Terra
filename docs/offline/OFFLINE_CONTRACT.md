# Offline Contract

This document defines expected behavior when the device has no internet connectivity.

Status date: 2026-05-14. This contract is still valid. Archive-backed MBTiles/PMTiles maps are not part of the required offline contract until the archive pipeline is fully wired and verified.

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
- Record release evidence in `docs/Project Status/09_CURRENT_STATUS.md` and `docs/Project Status/audit-notes/session_log.md` after the handoff package is generated.

# Offline Contract

## Scope

This document defines the expected no-network behavior for the current shipped modules.

## Offline-Required Modules

- `feature/chat`: local inference, saved sessions, attachment context, and chat-backed retrieval should continue without network.
- `feature/meshchat`: local peer discovery, message persistence, and BLE message exchange should continue without network.
- `feature/maps`: cached/offline map content and GPS display should degrade gracefully with no network.
- `feature/settings`: local agent/runtime inspection, package selection, and knowledge-vault management should work without network.

## Network-Optional Modules

- `feature:packs`: browsing remote catalogs may require network, but installed-package management must continue offline.
- `feature:onboarding`: downloading models/packs requires network; existing local setup should remain readable offline.

## Degradation Rules

- Missing network must produce explicit user-visible state, not silent failure.
- Modules marked offline-required must not crash or hang when network is unavailable.
- Knowledge Vault retrieval remains available through chat-backed RAG using already indexed local content.

## Validation

- Airplane-mode smoke test each offline-required feature before release.
- Keep this document aligned with tracking docs and README status statements.

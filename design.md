# Design

Status date: 2026-05-14. This design summary is current at the module-boundary level. For detailed active tasks and partial work, use `docs/next_updates.md` and the generated `docs/Project Status/` package.

## Intent

Insight Terra is built as an offline-first Android field assistant with optional remote services for package metadata and discovery. The goal is to keep core interactions functional without relying on live network access while still supporting catalog-based updates and richer online sources.

## System Layers

- `app/`
  - Compose single-activity host and route orchestration.
  - Hosts shell chrome and onboarding gate.
- `core/`
  - `common`: pure utilities and shared domain helpers.
  - `data`: persistence and repositories for user state and metadata.
  - `network`: package-store client, endpoint adapters, download URL resolution, and error mapping.
  - `llm`: local model/runtime bridge for on-device inference.
  - `storage`: storage helpers and capability checks.
  - `ui`: shared components and styling tokens.
  - `vision`: vision model integration and plant workflow support.
- `feature/`
  - `chat`: local agent experience.
  - `maps`: map rendering, telemetry, saved places, and map attachments.
  - `meshchat`: peer-to-peer + relay-aware messaging flows.
  - `onboarding`: first-run setup.
  - `packs`: installed-pack state and catalog-driven package actions.
  - `settings`: runtime and feature configuration.
- `backend/`
  - Fastify API that mirrors shared package-store contracts and supports `/api/v1` prefixed routes.
- `Insight Package Store/`
  - Fastify API with direct catalog endpoints.
- `shared/package-store/`
  - Canonical catalog definitions and route contract shared by Node services.

## Runtime Flow

1. App launch goes to onboarding when setup is incomplete.
2. When onboarding is complete, `SurvivalAppRoot` starts the shell from `home`.
3. Route transitions stay in Compose and are controlled by a shared route map in `app/MainActivity`.
4. Feature views read state from repositories in `core/data`.
5. Network-driven package and map/catalog actions flow through `core/network` into shared package-store catalog definitions.

## Route Surface and Shell Behavior

Primary shell routes:

- `home`, `chat`, `meshchat`, `maps`, `settings`

Secondary routes:

- `meshchat/nearby`, `meshchat/settings`, `meshchat/conversation/{conversationId}`
- `maps/fullscreen`
- `packs`, `insight-store`, `settings/package-store`

Chrome rules:

- `maps/fullscreen` hides top and bottom bars.
- `maps` hides only the top bar.
- all other routes show both bars.

## Package and Catalog Strategy

- `shared/package-store/service.mts` defines API and behavior for all catalog endpoints.
- `core/network/PackageStoreRepository` handles:
  - online catalog fetch
  - offline fallback when base URL is unavailable
  - map overlay generation resolution
  - package and knowledge-vault download URL resolution.
- Android clients preserve graceful degradation and expose actionable errors when upstream catalogs fail.

## API Contracts (Node)

Common catalog endpoints:

- `GET /packs`
- `GET /catalog/summary`
- `GET /map-sources/:packId/options`
- `GET /knowledge-vault-sources/:packId/options`
- `POST /packs/download-url`
- `GET /downloads/:packId`
- `GET /generated-map-overlays/:optionId`
- `POST /device/capability`

Error contract expected by both services:

- `400 invalid_request`
- `404 not_found`
- `409 unsupported_operation`
- `502 upstream_unavailable`

## Offline and Validation Design Goals

- Keep local chat maps and model flows resilient when remote catalog access is unavailable.
- Use embedded/offline catalog fallback for package metadata in default development mode when required.
- Validate runtime integrity through test and verification targets for Android and Node services.

## Extensibility Points

- Add new feature modules by extending route registration and composing through shared UI tokens.
- Add new catalog source types in `shared/package-store/catalog` and implement endpoint handlers around existing error conventions.
- Add new package types with schema-compatible metadata in `packManifest` and related DTOs in `core/network`.
- Complete archive-backed offline maps by wiring validation, catalog publication, Android fallback catalog parity, renderer registration, and focused tests together; do not claim the feature as release-ready while any of those seams are missing.

## Documentation Map

- `ARCHITECTURE.md` - component boundaries and major runtime flow.
- `BACKEND.md` - Node service behavior and API details.
- `FRONTEND.md` - route model and UI contract.
- `BUILD.md` and `RELEASE.md` - operational commands and release checks.
- `ROADMAP.md` - active unresolved tasks.
- `docs/offline/OFFLINE_CONTRACT.md` - offline expectations.
- `docs/next_updates.md` - active update plan.
- `docs/Project Status/00_READ_FIRST.md` - local-model handoff entrypoint.

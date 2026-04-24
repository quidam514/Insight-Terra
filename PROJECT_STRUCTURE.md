# Project Structure

Last updated: 2026-04-17

## Primary Product Surface

The primary product is the Android app. The shipped shell is built around `Chat`, `Maps`, and `Settings`, with onboarding and package provisioning supporting that shell rather than acting as separate destination tabs.

Supporting Node services exist under `backend/` and `Insight Package Store/`, but they are secondary to the Android app and were not the focus of the latest Android integration pass.

## Top-Level Layout

- `app`
  - Android application entrypoint, navigation shell, Hilt integration, packaging.
- `core/common`
  - Shared models, formatting helpers, geometry/math, cross-feature contracts.
- `core/data`
  - Room entities, repositories, package registration/install flows, retrieval metadata, and persistence.
- `core/llm`
  - Local LLM runtime integration and native build hooks.
- `core/network`
  - Package Store networking, catalog DTOs, download client, remote package access.
- `core/storage`
  - File paths, storage monitoring, device capability analysis, hardware profiling.
- `core/ui`
  - Shared Compose components, theme primitives, buttons/cards/layout helpers.
- `core/vision`
  - Vision support abstractions used by attachment-aware chat flows.
- `core/plant-id`
  - Plant identification support used by backend chat orchestration.
- `feature/chat`
  - Main assistant/chat UI and shared-context intake.
- `feature/maps`
  - Offline maps, GPS telemetry, saved locations, chat/map context sharing.
- `feature/onboarding`
  - First-run setup and best-fit model selection.
- `feature/packs`
  - Package provisioning and Package Store flows.
- `feature/settings`
  - Agent configuration, Knowledge Vault entry, diagnostics, package entry, and system settings.
- `backend`
  - Supporting backend for health, catalog, download, and device-capability endpoints.
- `Insight Package Store`
  - Supporting package-store catalog service.
- `docs`
  - Tracking, offline contract, release notes, and architecture/project docs.

## Android Module Graph

### App Shell

- `app`
  - depends on: `core:common`, `core:data`, `core:storage`, `core:ui`
  - depends on feature modules: `chat`, `maps`, `onboarding`, `packs`, `settings`

### Shared Core

- `core:common`
  - shared models and pure utilities
- `core:storage`
  - device capability analysis and file/storage utilities
- `core:data`
  - repositories and persistence
- `core:network`
  - remote catalog and package downloads
- `core:llm`
  - local inference stack
- `core:vision`
  - image-analysis support
- `core:plant-id`
  - plant-identification support
- `core:ui`
  - shared Compose primitives

### Feature Surfaces

- `feature:chat`
  - primary conversational surface
- `feature:maps`
  - map, location, and saved-place workflows
- `feature:packs`
  - package management and catalog flows
- `feature:settings`
  - app/system configuration, vault entry, agent configuration
- `feature:onboarding`
  - first-run path

## Deliberately Removed From The Active Build Graph

- `feature:library`
- `feature:vault`
- `feature:vision`
- `feature:workspace`
- `feature:radio`

These standalone surfaces are not part of the current shipped shell. Knowledge Vault behavior is expected to surface through agent retrieval and Settings-managed configuration instead.

## Current Stability Notes

- Android assembly is currently the strongest verified path.
- Chat now models model readiness with explicit engine states instead of a loose boolean.
- Plant handling remains backend-driven from chat attachments rather than a dedicated UI mode.
- Real-device `llama.cpp` and knowledge-vault retrieval validation remain open release risks.

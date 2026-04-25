# Architecture Overview

## System Summary

Insight Terra is an offline-first Android app backed by two optional Node services. The Android app is the primary product surface; backend services provide catalog and package delivery support.

## Top-Level Components

- `app/` - Compose single-activity host, route graph, shell chrome
- `core/common` - shared domain models and pure helpers
- `core/data` - Room/DataStore persistence and repositories
- `core/llm` - local llama runtime bridge and model execution integration
- `core/network` - package-store HTTP clients and remote catalog integration
- `core/storage` - storage/device capability helpers
- `core/ui` - shared Compose components and theme tokens
- `core/vision` - vision and Plant ID runtime support abstractions
- `feature/chat` - agent chat workflow and tool orchestration
- `feature/meshchat` - Insight Mesh messaging domain (BLE plus relay-aware transport)
- `feature/maps` - map rendering, telemetry, saved places/tracks, map attachments
- `feature/onboarding` - first-run setup flow
- `feature/packs` - local package management and catalog browser UI
- `feature/settings` - settings hub for runtime, maps, and package-store entry
- `backend/` - Fastify service exposing health plus package/catalog APIs
- `Insight Package Store/` - Fastify service for package catalog endpoints
- `shared/package-store/` - shared catalog definitions and route handlers used by both Node services

## Android Runtime Flow

1. `MainActivity` launches `SurvivalAppRoot`.
2. If `onboardingComplete` is false, onboarding owns the screen.
3. Otherwise the app shell starts at `home` and routes to feature modules.
4. Features read/write state through `core:data` repositories.
5. Network-backed catalog operations go through `core:network`.
6. Local model inference goes through `core:llm`.

## Service Boundaries

- Android can run with embedded/offline package metadata for local/offline flows.
- `backend/` and `Insight Package Store/` share a single catalog contract from `shared/package-store/`.
- The backend exposes both unversioned and `/api/v1` prefixed routes for compatibility.

## Key Architectural Rules

- Keep Android features functional in offline mode for core user flows.
- Treat `shared/package-store/` as the package API source of truth.
- Keep settings and runtime behavior connected; avoid UI-only toggles.
- Prefer explicit error contracts in Node APIs (`400/404/409/502`) over generic failures.

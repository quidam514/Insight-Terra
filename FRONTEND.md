# Frontend Guide

## Navigation Contract

Primary shell tabs:

- `home` (Dashboard)
- `chat` (Agent)
- `meshchat` (Insight Mesh)
- `maps`
- `settings`

Secondary routes:

- `meshchat/nearby`
- `meshchat/settings`
- `meshchat/conversation/{conversationId}`
- `maps/fullscreen`
- `packs`
- `insight-store`
- `settings/package-store`

## Shell Chrome Rules

Defined in `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`:

- `maps/fullscreen`: hide top bar and bottom bar
- `maps`: hide top bar, keep bottom bar
- all other shell routes: show both top and bottom bars

Top bar route labels:

- `home -> Dashboard`
- `chat -> Agent`
- `meshchat* -> Insight Mesh`
- `maps -> Maps`
- `settings -> Settings`
- `packs -> Packages`
- `settings/package-store -> Package Store`
- `insight-store -> Store`

## Startup And Readiness

- Onboarding is shown until `onboardingComplete` is true.
- Main shell readiness currently depends on:
  - a usable active chat model path
  - at least one render-ready map pack

## Screen Responsibilities

- Home: operational summary and quick actions into chat/maps/packs/store/settings
- Chat: session-based local-agent conversation with attachments, plant workflow, and shared context
- Insight Mesh: peer and thread messaging workflows (direct/channel/geohash conversation patterns)
- Maps: telemetry, search, saved places/tracks, navigation preview, and map-to-chat attachment workflows
- Settings: nested settings views (main, agent, maps) and package-store entry
- Packs/Store: package browsing, install state, and catalog-backed content acquisition

## UI System

- Shared design tokens and reusable components are under `core/ui/`.
- Keep new UI work on shared tokens/components before adding local one-off primitives.
- Keep route and shell behavior aligned with `MainActivity` route rules.

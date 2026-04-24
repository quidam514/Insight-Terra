# Routing Map

Last updated: 2026-04-20

## Android Entrypoint

- `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
  - `MainActivity` hosts the Compose app shell.
  - `SurvivalAppRoot()` chooses between onboarding and the main app based on persisted preferences.

## Startup Decision

1. App launches into `MainActivity`.
2. `MainViewModel` reads `AppPreferences`.
3. If `onboardingComplete == false`, the user stays in `OnboardingScreen`.
4. If `onboardingComplete == true`, the user enters the main app shell.

## Primary Navigation Shell

Bottom-navigation destinations:

- `homeRoute`
  - Home dashboard with quick actions into Chat, Maps, settings, package manager, and store
- `chatRoute`
  - Chat / field-agent surface
- `mapsRoute`
  - Offline maps and saved locations
- `settingsRoute`
  - Central configuration hub for agents, packages, knowledge vault management, and diagnostics

## Secondary In-App Routes

The main navigation graph also hosts configuration routes entered from Settings:

- `mapsFullscreenRoute`
  - Fullscreen Maps experience layered above standard `mapsRoute`
- `packsRoute`
  - Local Package Manager
- `insightStoreRoute`
  - Insight Terra Package Store catalog

Settings route split (verified in this stabilization pass):

- Main Settings `Packages` card -> `packsRoute`
- Agent Settings package CTA (vision/package-store prompt) -> `insightStoreRoute`

`homeRoute` is the shell start destination after onboarding completion.

## Flow Map

### First Run

1. Launch app
2. `OnboardingScreen`
3. Device suitability review
4. Best-fit model selection with alternatives
5. Initial package selection
6. Persist onboarding completion
7. Enter `Home`

### Returning User

1. Launch app
2. Enter `Home`
3. Move between primary tabs:
   - Home
   - Chat
   - Maps
   - Settings

## Cross-Feature Handoffs

- Maps -> Chat
  - shares coordinates into the chat context
- Image attachment -> Chat
  - image analysis is integrated into the chat flow rather than exposed as a separate route
- Knowledge Vault -> Chat
  - retrieval-backed context is available to the assistant through normal chat questions
- Package Store / Package Manager -> Chat / Maps / Settings
  - downloaded and installed assets feed the active offline stack

## Runtime Guards

- Onboarding short-circuits the main shell until first-run completion.
- Release network base URL is compiled from explicit config or a non-production HTTPS placeholder, so repo-wide build/lint paths remain stable without machine-specific secrets.

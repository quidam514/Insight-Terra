# Insight Terra Android UI Design

Last updated: 2026-04-24

## 1) Objective

This document is the production design contract for the current shipped Android shell. It should be used by Google Stitch for UI implementation and refinement so style, routing behavior, and component usage stay consistent with the existing product.

The scope is intentionally narrow: active app entry and feature routes plus package and onboarding flows that are currently wired into the app shell.

## 2) Source of truth

- **Navigation**: `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`
- **Route constants**: `app/home/HomeScreen.kt`, `feature/chat/ChatScreen.kt`, `feature/maps/MapsScreen.kt`, `feature/packs/PacksScreen.kt`, `feature/settings/SettingsScreen.kt`, `feature/meshchat/MeshRoutes.kt`
- **Theme primitives**: `core/ui/src/main/java/com/vasyl/survivalai/core/ui/theme`
- **Reusable components**: `core/ui/src/main/java/com/vasyl/survivalai/core/ui/components`
- **Visual direction reference**: `Temp/FRONTEND/obsidian_field/DESIGN.md`
- **Refactor summary**: `docs/frontend_refactor_summary_2026-04-22.md`
- **Navigation chrome tests**: `app/src/test/java/com/vasyl/survivalai/app/MainActivityChromeStateTest.kt`

## 3) Visual direction

- **North star**: Kinetic Monolith
- Treat the app as a tactical instrument, not a generic dashboard.
- Use high-density panels and meaningful micro-level asymmetry (status, controls, and telemetry should feel purposeful, not grid-perfect).
- Keep palette dark, matte, and restrained.
- Use depth by stacking surfaces, not strong card shadows.

## 4) Color system

### Base surfaces
- `BgDeep` = `#0B0F18`
- `BgCard` = `#131926`
- `BgCardElevated` = `#1C2435`
- `BgCardAccent` = `#0E1E2C`

### Accent colors
- `AccentTeal` = `#00E5C8` (primary action and active state)
- `AccentGreen` = `#2ECC8F` (positive status, success, ready)
- `AccentAmber` = `#F59E0B` (warning / caution)
- `AccentRed` = `#EF4444` (error)

### Text hierarchy
- `TextPrimary` = `#E8EAED`
- `TextSecondary` = `#8B95A5`
- `TextMuted` = `#4A5468`

### Border and outline tokens
- `BorderSubtle` = `#1E2A3C`
- `BorderAccent` = `#3000E5C8`

### Rules
- Prefer `ConsoleSurface` for base containers and `ConsoleSurfaceHigh`/`ConsoleSurfaceHighest` for elevated panels.
- Avoid hard separators. Use layered backgrounds, spacing, and subtle outlines.
- Keep pure white off for body text; use muted text colors by default.

## 5) Typography

Use project typography from `core/ui/theme/Type.kt`.

- Primary display and headline typeface: `SpaceGrotesk`
  - Use for route headers, section headers, status titles, quick stats.
- Body typeface: `Inter`
  - Use for paragraph text, cards, controls, and summary copy.

Primary styles and hierarchy:

- `headlineLarge` + `headlineMedium` for major page framing
- `titleLarge` + `titleMedium` for command modules and grouped headers
- `bodyLarge` / `bodyMedium` for standard readable content
- `labelSmall` + `labelLarge` for metadata, tags, pills, and chip text

## 6) Spacing and shape

Use `LocalSpacing` as default spacing scale:

- `xs` 4dp, `sm` 8dp, `md` 16dp, `lg` 24dp, `xl` 32dp, `xxl` 48dp

Shape defaults:

- `small` = `12.dp`
- `medium` = `18.dp`
- `large` = `28.dp`

## 7) Motion guidance

- Keep motion deliberate and tactical:
  - Fade+rise reveals for new content
  - Short `300ms` to `450ms` easing windows
  - Subtle panel transitions, not heavy choreography
- Use motion to reveal readiness changes, loading transitions, and map/tool focus states.

## 8) App shell layout and routing contract

### Lifecycle
- On first run: `OnboardingRoute` drives completion path.
- After onboarding complete, shell start destination is `homeRoute`.

### Top bar rules
- Show top bar on all routes except:
  - `mapsRoute`
  - `mapsFullscreenRoute`
- Keep shell top bar hidden for both map modes (`mapsRoute` and `mapsFullscreenRoute`) to preserve current immersive map treatment.

### Bottom bar rules
- Show bottom bar on all non-fullscreen routes except:
  - `mapsFullscreenRoute`
- Keep bottom bar visible for nested maps and settings routes that are still in the stack flow.

### Destination list in bottom bar
- `Home`
- `Agent`
- `IM` (`meshChatRoute` family)
- `Maps`
- `Settings`

### Route labeling in top bar
- `homeRoute` -> `Dashboard`
- `chatRoute` -> `Agent`
- `meshChatRoute` and descendants -> `Insight Mesh`
- `mapsRoute` -> `Maps`
- `settingsRoute` -> `Settings`
- `packsRoute` -> `Packages`
- `insightStoreRoute` -> `Store`
- `SETTINGS_PACKAGE_STORE_ROUTE` -> `Package Store`

### Header state chips
- Home should display `SYSTEM READY` when active root destination is `homeRoute`.
- Non-home root destinations should display `FIELD VIEW`.

## 9) Core interaction model

- **Primary controls** use `PrimaryButton` and `ConsoleToolTile` where action density is high.
- Use `GhostButton` for secondary or safe alternative actions.
- Use shared cards instead of one-off panel implementations unless there is no existing component.
- Keep rows and cards dense but scannable; prefer high signal-to-noise.
- Preserve real state from ViewModels; avoid placeholder actions or static demo content.

## 10) Screen contracts

### 10.1 Onboarding
- Dedicated full-screen flow outside shell chrome.
- Show capability checks and provisioning progress.
- CTA to continue only when required setup is complete.

### 10.2 Home
- Serves as mission dashboard and hub.
- Must expose quick entry to:
  - Chat
  - Maps
  - Package Manager
  - Package Store
  - Settings
- Show system health summary: model readiness, map pack status, optional warning/amber for blocked states.
- Use status strip and quick cards, but keep top-level density moderate.

### 10.3 Agent (`chatRoute`)
- Primary operational interface for conversation.
- Show session toolbar with model/vision/tool context.
- Present message cards and conversation history with clear ownership semantics (user vs assistant).
- Composer must clearly represent:
  - attachment flow
  - blocked send state and reason
  - generation/typing state
  - send/discard/attach controls

### 10.4 Insight Mesh (`meshChatRoute` and descendants)
- Use route family naming (`meshchat` roots and `meshchat/conversation/{conversationId}`).
- Show IM-style list/presence flows and conversation detail surfaces within shell conventions.
- Preserve back navigation behavior and allow top/bottom bars where shell chrome is enabled.

### 10.5 Maps (`mapsRoute`)
- Standard maps screen with top overlay panels for telemetry, search, and quick tools.
- Primary use is offline-first and offline map pack selection.
- Show active pack status and permission-sensitive states.
- Ensure navigation/search results and map controls are always legible over map backgrounds.

### 10.6 Maps fullscreen (`mapsFullscreenRoute`)
- Must hide shell chrome completely (top bar and bottom bar both hidden).
- Keep critical controls available for exit and map state actions.
- Favor immersive presentation with full-bleed map canvas.

### 10.7 Settings
- Container route with backstack-controlled nested screens.
- `Main` screen cards:
  - general toggles and default chat mode
  - package entry point
  - links to Agent and Maps settings
- `Agent` screen:
  - model/vision settings and agent tuning
  - model import and runtime tuning blocks
- `Maps` screen:
  - active base map choice
  - backtrack/location flags
  - save/apply flow

### 10.8 Package Manager (`packsRoute`)
- Local package manager and installed catalog.
- Emphasize current package set and management actions (download/install/remove/status).
- Show map and model progress surfaces with explicit empty states and blocked conditions.

### 10.9 Package Store (`insightStoreRoute` + `SETTINGS_PACKAGE_STORE_ROUTE`)
- Search/filter, section summaries, and download/install actions for:
  - Agent models
  - Vision models
  - Map packs
  - Knowledge packs
- Always show category labels and install progress where background downloads are active.

## 11) State and status conventions

- Use neutral muted copy for unknown/pending states.
- Use `AccentGreen` only for positive/readiness.
- Use `AccentAmber` for in-progress caution, limits, and non-blocking notices.
- Use `AccentRed` for blocking errors.

## 12) Accessibility, input, and touch

- Use high-contrast foreground text on dark surfaces.
- Keep touch targets at or above comfortable mobile minimums.
- Provide descriptive content descriptions for icon-only actions.
- Maintain a11y-safe contrast for disabled and warning states.

## 13) Exclusions and protections

- Do not introduce hidden destination routes that are not part of active shell.
- Do not switch to a white/bright template style as default.
- Do not fabricate state values or add fake model/map status.
- Keep map/fullscreen and onboarding behavior unchanged unless route logic is updated deliberately.
- Keep existing shell entry points intact: Settings has dedicated package store entry and package manager routes are available from home/maps/settings/agent flows.

## 14) Implementation check list

- Respect existing route semantics and back-stack behavior.
- Apply tokens from `core/ui` before introducing new colors.
- Favor reusable components from `core/ui` for consistency.
- Keep `Home`, `Chat`, `Maps`, and `Settings` as the active first-class shell surface.
- Keep hidden modules out of the tab bar and avoid unsupported destination labels.

## 15) Change request boundaries

Any future implementation should:

- stay within active shipped navigation
- preserve package and map readiness logic
- avoid layout regressions in compact devices and landscape
- preserve bottom bar and status/field bars according to route contract above

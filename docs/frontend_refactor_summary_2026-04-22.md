# Frontend Refactor Summary

Date: 2026-04-22

## Screens Updated

- App shell chrome
  - Top bar route treatment
  - Bottom navigation selection treatment
- Home
  - Header hero
  - Status strip
  - Active agent card
  - Quick action chips
  - Shared dashboard card treatment
- Chat
  - Session toolbar
  - Session history sheet rows
  - Text message cards
  - Composer attachments, status state, blocked-send treatment, attach/send controls
- Maps
  - Top telemetry/map stack overlays
  - Search panel container treatment
  - Floating action controls
  - Status chips
  - Blocking renderer state overlay
- Settings
  - Shared settings header/card/row primitives
  - Main settings screen grouping and copy density
  - Maps settings row clarity
  - Package Store overview and status wording
- Packs
  - Local package manager wording and section hierarchy
- Onboarding
  - Device assessment copy
  - Final launch CTA wording

## Templates Referenced

Primary references selectively adapted from `Temp/FRONTEND`:

- `home_dashboard_tactical_hub`
- `home_command_center_v1`
- `home_operations_grid`
- `active_chat_thread_with_plant_id`
- `chat_header_widget`
- `chat_input_composer`
- `chat_tools_row_utility_belt`
- `tactical_map_main_view`
- `tactical_map_collapsed_tools_1`
- `tactical_map_collapsed_tools_3`
- `tactical_map_search_overlay`
- `settings_tab_dense_tactical`
- `settings_operations_card`
- `local_package_manager`
- `compatible_model_card_component`
- `package_store_active_catalog`
- `onboarding_mission_ready`

## Major UI Decisions

- Preserved the shipped route structure as source of truth: `Home`, `Chat`, `Maps`, `Settings`, plus onboarding and package flows.
- Pulled the template direction into shared visual language instead of copying page HTML:
  - darker tactical surfaces
  - higher-contrast route/status chips
  - tighter card radii and section framing
  - denser action controls with less filler text
- Kept Compose state and ViewModel wiring intact. No new unsupported tabs, fake actions, or placeholder data were introduced.
- Reused shared styling patterns where practical rather than introducing template-specific one-off components.

## Elements Intentionally Not Imported

- Standalone Library, Vault, Workspace, Vision, and Radio screens shown in templates were not imported because they are not active primary surfaces in the current shipped shell.
- Template logos and third-party branding were rejected in favor of existing Insight Terra assets only.
- Template bottom-nav structures that added unsupported destinations were rejected.
- Template controls implying online-only search, unsupported filters, or fake package workflows were rejected.
- Template map layouts that buried real offline state and permission handling behind decorative overlays were adapted, not copied.

## Remaining UI Debt

- `HomeScreen.kt`, `ChatScreen.kt`, and `MapsScreen.kt` remain very large files. The visual refresh improved them in place, but they still need follow-up decomposition into smaller composables if the team wants easier iteration.
- `PacksScreen.kt` and `PackageStoreScreen.kt` still contain large amounts of screen-specific UI logic and could benefit from a later extraction pass into shared package cards/headers.
- A fuller tab-by-tab redesign for removed feature modules would require those modules to be restored to the active build graph first.

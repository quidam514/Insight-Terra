# Frontend Guide

Status date: 2026-05-14. This guide covers the Android Compose app shell and feature surfaces. The current source keeps onboarding as the hard startup gate; setup readiness for model/map assets is surfaced in shell/home state.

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

## Navigation Behaviour

- Switching tabs restores that tab's saved stack. Re-tapping the selected tab returns to its root.
- Every non-tab route stacks on the current tab, so Back returns to the caller. Library and Store keep the tab they were opened from selected.
- Tab routes show the logo in the top bar; nested routes show a back arrow in its place.
- The `NavHost` owns system back. Do not add a shell-level `BackHandler`.
- Use `navigateUpIfResumed` for on-screen back actions so a double tap pops one screen.

## Shell Chrome Rules

Defined in `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`:

- `maps/fullscreen`: hide top bar and bottom bar
- `maps`: hide top bar, keep bottom bar
- all other shell routes: show both top and bottom bars

Top bar route labels (defined by `routeLabel` in `MainActivity.kt`):

- `home -> Home`
- `chat -> Assistant`
- `meshchat* -> Insight Mesh` (bottom tab label: `Mesh`)
- `maps -> Maps`
- `settings -> Settings`
- `packs -> Library`
- `settings/package-store -> Downloads`
- `insight-store -> Store`

The top bar shows a `Needs setup` badge only while setup is incomplete (`routeStatusLabel`); a ready app shows no badge.

System bars: the app is dark-only, so `MainActivity` pins `SystemBarStyle.dark` for the status and navigation bars. Do not use the default `enableEdgeToEdge()`, which follows the device theme and renders dark status icons over the dark UI on light-mode phones.

Insets: the shell applies `consumeWindowInsets(paddingValues)` to the `NavHost`. Screens inside it must not add their own `navigationBarsPadding()`, which would be counted twice above the bottom bar. `imePadding()` is fine.

## Startup And Readiness

- Onboarding is shown until `onboardingComplete` is true.
- Main shell readiness currently depends on:
  - a usable active chat model path
  - at least one render-ready map pack
- If readiness is false after onboarding, the shell can still open and shows a `Needs setup` badge in the top bar; recovery actions are distributed through Home, Packs, Store, Settings, and Maps entry points.

## Screen Responsibilities

- Home: operational summary and quick actions into chat/maps/packs/store/settings
- Chat: session-based local-agent conversation with attachments, plant workflow, and shared context
- Insight Mesh: peer and thread messaging workflows (direct/channel/geohash conversation patterns)
- Maps: telemetry, search, saved places/tracks, navigation preview, and map-to-chat attachment workflows
- Settings: nested settings views (main, agent, maps) and package-store entry
- Packs/Store: package browsing, install state, and catalog-backed content acquisition

## Naming Glossary

User-facing text uses plain, consistent product language. Do not use tactical or military wording (for example "field", "provisioning", "tactical", "sector", "mission", "operator", "expedition", "brief") in labels, titles, messages, or descriptions. Internal identifiers, persisted keys, legacy file names, and LLM prompt wording are not covered by this rule.

| Concept | Use | Do not use |
| --- | --- | --- |
| Home screen | Home | Dashboard |
| Chat feature | Assistant | Agent |
| Installed items screen | Library | Packages, My files, Local package manager |
| Downloadable catalog | Store | Catalog, Downloads (for the store) |
| Settings downloads screen | Downloads | Package Store |
| Fallback map | Basic map | Tactical grid, Offline grid |
| Saved map location | Place | Waypoint |
| Map or route context sent to chat | Summary | Brief |
| Map region | Area | Sector |
| Installing a package | Install, set up | Provision |
| Local plant model files | Offline data | Assets |
| Device performance level | Basic, Standard, High-end | Field, Expedition, Command |
| Knowledge packages | Knowledge | Vault |
| Image-understanding model | Image model | Vision support stack |

## Current UI Risk Notes

- Large Compose surfaces remain in `ChatScreen.kt`, `MapsScreen.kt`, `PacksScreen.kt`, and settings files. Extract behavior only behind tests and do not redesign unrelated screens during cleanup.
- `feature:onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt` has in-progress visual/layout changes in the working tree.
- Offline archive map rendering is not a user-ready surface until renderer integration and package catalog entries are confirmed.

## UI System

- Shared design tokens and reusable components are under `core/ui/`.
- Keep new UI work on shared tokens/components before adding local one-off primitives.
- Keep route and shell behavior aligned with `MainActivity` route rules.

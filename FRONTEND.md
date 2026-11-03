# Frontend Guide

Status date: 2026-11-02. This guide covers the Android Compose app shell and feature surfaces. The current source keeps onboarding as the hard startup gate; setup readiness for model/map assets is surfaced in shell/home state.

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
- `settings/agent` (labelled My Agent)
- `settings/maps` (labelled Map settings)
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
- Settings: grouped rows with real sub-routes (main, agent, maps) sharing one view model, and the Downloads entry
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
| Setup state of Home items | Setup | Readiness |
| Urgent problem | Needs attention, Missing | Critical |

## Current UI Risk Notes

- Large Compose surfaces remain in `ChatScreen.kt`, `MapsScreen.kt`, `PacksScreen.kt`, and settings files. Extract behavior only behind tests and do not redesign unrelated screens during cleanup.
- Offline archive map rendering is not a user-ready surface until renderer integration and package catalog entries are confirmed.

## UI System

Shared design tokens and reusable components live under `core/ui/`. Build new UI on them before adding local one-off primitives, and keep route and shell behaviour aligned with `MainActivity`.

### Tokens

| Token | Value | Use |
| --- | --- | --- |
| `AppBackground` / `AppBackgroundDeep` | `#070D14` / `#0C1520` | Screen background, bottom bar |
| `AppSurface` | `#101C28` | Sections, inputs, bars |
| `AppRaised` | `#152433` | Pressed, selected and nested fills |
| `AppBorder` | `#1E3442` | The single 1dp border of a surface, dividers |
| `AppText` / `AppTextSecondary` | `#E8F4F8` / `#9DB4BF` | Primary and secondary text |
| `AppAccent` / `AppOnAccent` | `#3FD6E8` / `#031318` | Primary action, active state (cyan of the logo road) |
| `AppAccentSecondary` | `#5FB58A` | Secondary meters (green of "TERRA") |
| `AppWarning` / `AppDanger` | `#D9A441` / `#E0605F` | Only for an input or banner in that state |

Type is Inter at 20, 16, 14 and 12sp (`AppTypography`). `AppMonoFamily` is reserved for coordinates, IDs and file sizes. Radius is 6dp for badges, 8dp for buttons and inputs, 12dp for sections; circles only for avatars and switch thumbs. Spacing steps are 4, 8, 12, 16, 24 and 32dp.

### Components

`AppButton` (Primary, Secondary, Text, Destructive), `AppBadge`, `AppSection`, `AppRow`, `AppSwitchRow`, `AppBanner`, `AppLoadingState`, `AppEmptyState`, `AppErrorState`, `AppTextField` (label above the field, IME actions passed through), `AppTopBar` and `AppContentColumn`.

- Scrolling screens use `AppContentColumn`, which centres content at a 720dp maximum so tablets and landscape stay readable.
- Rows use `heightIn(min = 48.dp)`, never a fixed height, so they grow at large font sizes. Touch targets are at least 48dp and icon-only controls carry a content description.
- Expandable rows announce `Expanded` or `Collapsed` through `stateDescription`.
- Motion is limited to 100-200ms fades. Gradients are built only in `AppPanel.kt` (`appPanel`, `AppHairline`): a faint surface shade and 1dp luminous lines. No glass, noise, shadows on in-flow content, or uppercase and tracked labels. Home has a calm `HomeMeshBackground` (Canvas, Handler-ticked so it never holds Compose busy, still when animations are off) and the tall logo header.

### Guard test

`UiConsistencyTest` scans every `src/main` Kotlin file. It fails on `Brush.`, `RoundedCornerShape` radii above 12dp (including named corners), `.uppercase()` in composable files, `letterSpacing`, `Color(0x` outside `theme/`, and the retired token and font names (`Terra*`, `Bg*`, `Accent*`, `Console*`, `OutfitFamily`, `SpaceGroteskFamily`, `DmMonoFamily`). Its `allowedFiles` set is empty and should stay empty.

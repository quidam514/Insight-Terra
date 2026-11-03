# Frontend Redesign: Uncodixfy Pass

Date: 2026-11-02. Status: awaiting review.

## Goal

Make every existing screen of the Android app calm, consistent and easy to navigate, using
`E:\CODEX\Insight-Terminal\Uncodixfy.md` as the design standard. "Expand UI" means finishing existing
screens: complete states, easier reach, and tablet and landscape support. No new screens or features.

Success looks like this:

- One colour set, one radius scale and one border rule, with no local palettes or private button variants.
- Each fact appears once per screen, and each screen has one header.
- Every screen has real loading, empty and error states.
- The layout works from a small phone to a tablet, in both orientations.

## How Uncodixfy applies here

The source file is written for Insight Terminal, so these parts are adapted:

| Rule in the file | Decision for Insight Terra |
|---|---|
| Obsidian tokens, navigation rail, dock tabs | Do not apply |
| Keep project colours, but no blue-black with bright accents | Keep the green hue, muted. Surfaces become neutral dark |
| No Inter unless the product already uses it | Inter stays. Space Grotesk is removed |
| No headlines | No marketing or hero headlines. Plain screen titles stay |
| No transform animation, 100-200ms | Fades only, including the requested splash animation |

## Already done

Shipped in the working tree before this spec, with unit tests, and checked on the emulator:

- Secondary screens stack on the current tab, so Back returns to the caller.
- Re-tapping a tab returns to its root. Switching tabs restores that tab's stack.
- Library and Store keep the tab they were opened from selected.
- The back arrow sits top left on nested screens only. The Home button is gone.
- Screens fade out in 70ms, then the next fades in over 150ms, so text never overlaps.
- A double tap on Back pops one screen.
- Mesh conversation IDs are URL-encoded in routes.
- Re-tapping Settings returns to its main page. Settings subpages are also saved when leaving and returning, but
  that path was not exercised on the emulator.
- The 5dp teal ring around the top bar logo is removed.

## Design tokens

These replace `Color.kt` values. The `Console*`, `Accent*`, `Bg*` and duplicate aliases are removed.

| Token | Value | Use |
|---|---|---|
| Background | `#121315` | Screen, top bar, bottom bar, window background |
| Surface | `#18191C` | Sections and inputs |
| Raised | `#1F2023` | Pressed and selected rows |
| Border | `#2A2C30` | Every border and divider, solid 1dp |
| Text | `#E8E9EB` | Primary text |
| Text secondary | `#A3A6AD` | Supporting text |
| Accent | `#5DBB9A` | Primary button fill, selected tab, switches |
| On accent | `#0B1410` | Text on the accent |
| Warning | `#D9A441` | Needs attention |
| Danger | `#E0605F` | Failed or destructive |

- **Removed colours:** info blue, purple, gold, the logo gradient and all tinted "dim" and "ring" variants.
- **Radius:** 6dp for badges, 8dp for buttons and inputs, 12dp for sections. Circles only for avatars and switch
  thumbs.
- **Spacing:** 4, 8, 12, 16, 24, 32dp.
- **Type:** Inter throughout at 20 (screen title), 16 (section title), 14-16 (body) and 12 (caption). Monospace
  only for coordinates and file sizes. No uppercase tracked labels. The clock is not monospace.
- **Removed effects:** gradients, glass cards, noise overlay, glow halos and shadows on in-flow content.

## Borders

- Width is always 1dp, in the one border colour, with no gradient borders.
- One border per surface. A section never contains a bordered card; inner items are rows split by dividers.
- Status is shown by text and a small icon, not a coloured ring. Warning and Danger may colour the border of an
  input or banner that is in that state.
- Left accent stripes on cards are removed.
- The launcher icon's green background becomes the badge's navy (`#050E2A`). The icon's 24dp inset implies a green
  ring around the badge, but this has not been seen on a launcher yet, so confirm it before changing.

## Shared components (`core/ui`)

`AppTopBar`, `AppButton` (primary, secondary, text, destructive), `AppBadge`, `AppSection`, `AppRow`,
`AppSwitchRow`, `AppTextField` (label above), `AppBanner`, `AppEmptyState`, `AppLoadingState`, `AppErrorState`
and `AppContentColumn`.

These replace the 30 private button, chip, pill and badge variants and the local palettes in `HomeScreen.kt`,
`MapsBottomSheet.kt`, `MapsNavigationScreenContent.kt`, `CompassWidget.kt`, `OnboardingScreen.kt` and
`SettingsPalette.kt`. Unused components are deleted, including `ConsolePageHeader`, `ConsoleTelemetryStrip`,
`ConsoleChip`, `ConsoleToolTile` and `TerraVisuals.kt` effects.

## Screens

**Splash.** Add `androidx.core:core-splashscreen` so every API level from 26 matches. The system splash is the
plain background colour with a transparent icon, because every existing logo asset contains a wordmark and looks
heavy at system splash size. Compose then fades in the badge at 96dp while a 1dp line draws beneath it, and fades
into the app. It runs for at most 700ms and never waits on anything but preferences. With system animations off,
it shows the badge without motion. Lives in `app/.../StartupSplash.kt`.

**Onboarding.** Plain sections on the shared tokens. Remove the gradient, noise, card reveal slides and local
palette. `OnboardingVisualRulesTest` pins current values and is updated to match.

**Home.** A single column in this order: setup banner (only when something needs attention, naming it and linking
to it), continue row, Library and Store rows, readiness list, recent chat.

- Removed: device status card, uptime, `--` placeholders, monospace clock, donut, percentage, and shortcuts that
  repeat bottom tabs.
- Bug to fix: Home shows false readiness while loading (seen: "17% ready, 5 critical" for a setup at 76% with
  1 critical). Show the loading state until data has arrived. Downloads counts also changed between visits (6 models, then 2),
  so check whether it has the same issue.

**Assistant.** Plain top row with the session name and an overflow menu holding History, Export and Clear; New
stays visible.

- Fix: the white outline around the composer, the "Line 1 Line 2 Line 3" placeholder, and the gradient button.
- Model-missing state uses `AppEmptyState`. Debug-style lines ("Template source", "Max output") move to Settings.

**Mesh.** Labels on the channel and thread fields, which currently look empty. Underlined text tabs replace the
pill tabs. Monospace limited to IDs. Status line in plain text.

**Maps.** The map stays full-bleed. Controls use square 8dp buttons in one group, status pills become one plain
line, and the bottom sheet uses shared rows. "Searching" currently has unreadable amber text on the light map, so
status text sits on a solid surface. Map behaviour is unchanged.

**Settings.** Remove the second header and `SYS.READY`, which is hardcoded and shows even when setup is needed.
Plain grouped rows replace the three Configure cards. Add Library and Store rows so both are reachable outside
Home.

**Library, Store, Downloads.**

- Fix: "Refresh" buttons that fill about a third of the screen become a small text action.
- Remove the duplicate inner header and back arrow, and the invisible dark title text.
- Move developer detail (`offline.invalid`, ABI, "Catalog Source Link", "Compute Core") to an expandable
  Details row in Settings.
- The Downloads floating button that covers list items becomes a top bar action. Clipped search placeholder is
  fixed. Blue Download buttons become the secondary button.

## States

Every screen that loads data gets `AppLoadingState`, `AppEmptyState` with one clear action, and `AppErrorState`
with retry. Loading shows no numbers or statuses until real values arrive.

## Tablet and landscape

There is no adaptive layout today. `AppContentColumn` centres content at a maximum width of 720dp at any larger
width. Bottom navigation stays at all sizes, since five tabs do not need a rail. Landscape phones keep the same
structure and scroll. Maps stays full-bleed. Tested at 360dp phone, phone landscape and 800dp tablet.

## Hardening

- Touch targets at least 48dp, and accessibility labels on every icon-only control.
- Layout survives 200% font size, with no fixed-height rows that clip text.
- `feature/*` user-facing strings are not moved to resources in this pass, since the app is English only and this
  would add churn across about 66 call sites.

## Testing

- Unit tests for any new pure logic, including "no values shown while loading".
- `UserFacingVocabularyTest` continues to guard copy.
- Instrumented tests keep their test tags. `AppNavigationSmokeTest` text lookups are updated where copy changes.
- Instrumented tests can wipe app data through uninstall, so they run on a separate emulator from the one holding
  downloaded packages.
- Screenshots of every screen before and after on the emulator, in both orientations.

## Order of work

1. Tokens, type and shared components, keeping old names as temporary aliases so the app builds throughout.
2. Splash, launcher and shell.
3. Home, then Settings, then Library, Store and Downloads.
4. Assistant, Mesh, Onboarding, then Maps chrome.
5. States, adaptive layout and hardening sweep, then remove aliases and dead code.

## Out of scope

- New screens or features, and map rendering or mesh transport changes.
- Merging Store and Downloads. Both browse the same catalog, which is confusing, but merging changes product
  structure and should be its own decision.
- Light theme, and new logo artwork. A text-free mark would suit the splash better, but needs an asset.
- Splitting `MapsScreen.kt`, `ChatScreen.kt` and `PacksScreen.kt` beyond what this work touches.

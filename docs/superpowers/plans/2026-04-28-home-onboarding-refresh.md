# Home Onboarding Refresh Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is a historical UI refresh plan. Current source includes later app shell and onboarding edits, so use current tests and `docs/next_updates.md` before applying any remaining unchecked UI steps.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Refresh Home and onboarding UI using the strongest Stitch visual ideas while preserving existing app state, routes, labels, and setup behavior.

**Architecture:** Keep state mapping in existing Home and onboarding models. Add small pure permission helpers for onboarding, then render compact cards and status rows with shared Terra palette/components. Avoid unsupported routes, fake activity, and template wording.

**Tech Stack:** Android Compose, Material 3, Hilt ViewModels, Gradle, JUnit4.

---

### Task 1: Lock Behavior With Focused Tests

**Files:**
- Modify: `app/src/test/java/com/vasyl/survivalai/app/home/HomeDashboardLogicTest.kt`
- Modify: `feature/onboarding/src/test/java/com/vasyl/survivalai/feature/onboarding/OnboardingVisualRulesTest.kt`
- Create: `feature/onboarding/src/test/java/com/vasyl/survivalai/feature/onboarding/OnboardingPermissionLogicTest.kt`

- [ ] Add tests that quick actions expose Assistant, Map, Downloads, and My files using supported `HomeAction` values.
- [ ] Add tests that Home labels avoid blocked wording in generated state.
- [ ] Add tests for onboarding logo sizing constants and permission checklist classification.
- [ ] Run focused tests and confirm the new tests fail before implementation.

### Task 2: Shared Visual Tokens

**Files:**
- Modify: `core/ui/src/main/java/com/vasyl/survivalai/core/ui/components/TerraVisuals.kt`
- Modify: `core/ui/src/main/java/com/vasyl/survivalai/core/ui/theme/Color.kt`

- [ ] Add reusable card radius, card border, status surface, and accent helpers only if needed by both Home and onboarding.
- [ ] Keep existing Terra palette as source of truth; do not scatter one-off colors.

### Task 3: Home Screen Refresh

**Files:**
- Modify: `app/src/main/java/com/vasyl/survivalai/app/home/HomeModels.kt`
- Modify: `app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/vasyl/survivalai/app/MainActivity.kt`

- [ ] Update header: refined logo, same-size INSIGHT TERRA and Dashboard text, compact READY pill, no blocked wording.
- [ ] Replace large top status card with compact live status grid for time, battery, location, connection/offline status, and active map/offline content.
- [ ] Replace chip row with touch-friendly 2-column quick action cards for Assistant, Map, Downloads, and My files.
- [ ] Improve assistant readiness card using existing readiness percentage and friendly labels.
- [ ] Improve readiness list status pills and labels.
- [ ] Add continue/current content card and recent activity only from real existing state.

### Task 4: Onboarding Refresh And Permissions

**Files:**
- Create: `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingPermissions.kt`
- Modify: `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`

- [ ] Add responsive logo treatment with refined border/glow and max width.
- [ ] Add permission checklist card with Location required, Camera optional, Notifications optional, Nearby devices optional, and Offline content informational row.
- [ ] Request normal runtime permissions together through `ActivityResultContracts.RequestMultiplePermissions` from a clear button.
- [ ] Open settings for permissions that are denied with “Don’t ask again” or for location provider settings where needed.
- [ ] Refresh permission state after dialogs/settings on resume.
- [ ] Keep provisioning flow and continue gating unchanged.

### Task 5: Verification And Commit

**Files:**
- All modified files.

- [ ] Run focused unit tests for Home and onboarding.
- [ ] Run focused Gradle compile checks for `:app` and `:feature:onboarding`.
- [ ] Fix compile/test issues with the smallest correct changes.
- [ ] Commit all changes after successful focused verification.

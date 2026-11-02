# Onboarding UI Audit Fixes Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is a historical implementation plan. Current source has additional in-progress onboarding UI edits in `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`; verify current code and tests before reusing any step below. Use `docs/next_updates.md` for active task sequencing.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix onboarding-only visual defects around safe-area spacing, bottom CTA positioning, contrast, and divider spacing without redesigning the screen.

**Architecture:** Keep all UI behavior inside `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`. Add small internal constants/functions where they make the visual rules testable, then wire those values into existing composables.

**Tech Stack:** Kotlin, Jetpack Compose, Android Gradle Plugin, JUnit4 local tests.

---

### Task 1: Add Testable Onboarding Visual Rules

**Files:**
- Create: `feature/onboarding/src/test/java/com/vasyl/survivalai/feature/onboarding/OnboardingVisualRulesTest.kt`
- Modify: `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`

- [x] **Step 1: Write the failing test**

```kotlin
package com.vasyl.survivalai.feature.onboarding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingVisualRulesTest {
    @Test
    fun logoTopPaddingProvidesBreathingRoomBelowStatusBar() {
        assertEquals(16.dp, OnboardingLogoTopPadding)
    }

    @Test
    fun progressSummaryUsesReadableBodyTextColor() {
        assertEquals(TextPrimary, progressSummaryTextColor())
    }

    @Test
    fun tierLabelUsesAtLeastSeventyPercentPrimaryText() {
        assertEquals(TextPrimary.copy(alpha = 0.7f), tierLabelTextColor())
    }

    @Test
    fun tierValueUsesPrimaryTextColor() {
        assertEquals(TextPrimary, tierValueTextColor())
    }

    @Test
    fun decorativeDividerHasEightDpSpacingFromText() {
        assertEquals(8.dp, ProgressDividerVerticalPadding)
    }
}
```

- [x] **Step 2: Run test to verify it fails**

Run: `./gradlew :feature:onboarding:testDebugUnitTest --tests "com.vasyl.survivalai.feature.onboarding.OnboardingVisualRulesTest"`

Expected: FAIL because `OnboardingLogoTopPadding`, `progressSummaryTextColor`, `tierLabelTextColor`, `tierValueTextColor`, and `ProgressDividerVerticalPadding` do not exist yet.

- [x] **Step 3: Write minimal implementation**

In `OnboardingScreen.kt`, add internal visual-rule values near the existing color constants:

```kotlin
internal val OnboardingLogoTopPadding = 16.dp
internal val ProgressDividerVerticalPadding = 8.dp

internal fun progressSummaryTextColor(): Color = TextPrimary
internal fun tierLabelTextColor(): Color = TextPrimary.copy(alpha = 0.7f)
internal fun tierValueTextColor(): Color = TextPrimary
```

Then use these values in `LogoHeader`, `TierMetricCard`, and `ProgressSummary`.

- [x] **Step 4: Run test to verify it passes**

Run: `./gradlew :feature:onboarding:testDebugUnitTest --tests "com.vasyl.survivalai.feature.onboarding.OnboardingVisualRulesTest"`

Expected: PASS.

### Task 2: Fix Onboarding Layout Spacing

**Files:**
- Modify: `feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt`

- [x] **Step 1: Update root layout**

Replace the single root content flow and weighted spacer with a root `Column` using `verticalArrangement = Arrangement.SpaceBetween`. Put logo, stats, and provisioning card in a top `Column`; put `ProgressSummary` and `ContinueButton` in a bottom `Column`.

- [x] **Step 2: Preserve existing animations and callbacks**

Keep every existing `EntryReveal`, `onRetryItem`, and `onContinue` call unchanged except for moving them into top or bottom groups.

- [x] **Step 3: Run module tests**

Run: `./gradlew :feature:onboarding:testDebugUnitTest`

Expected: PASS.

### Task 3: Verify Build And Behavior Scope

**Files:**
- No additional production files.

- [x] **Step 1: Run compile verification**

Run: `./gradlew :feature:onboarding:compileDebugKotlin`

Expected: PASS.

- [x] **Step 2: Check git diff scope**

Run: `git diff -- feature/onboarding/src/main/java/com/vasyl/survivalai/feature/onboarding/OnboardingScreen.kt feature/onboarding/src/test/java/com/vasyl/survivalai/feature/onboarding/OnboardingVisualRulesTest.kt docs/superpowers/plans/2026-04-24-onboarding-ui-audit-fixes.md`

Expected: Only onboarding visual-rule tests, onboarding UI layout/color fixes, and this plan file changed.

## Self-Review

Spec coverage: Each requested issue maps to Task 1 visual rules or Task 2 layout wiring. No backend, navigation, route, typography, shape, or card-style changes are included.

Placeholder scan: No placeholders remain.

Type consistency: Kotlin symbols and file paths match the existing package and Compose imports.

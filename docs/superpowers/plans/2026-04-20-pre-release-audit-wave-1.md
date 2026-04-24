# Pre-Release Audit Wave 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stabilize the shipped Android critical path for INSIGHT TERRA, patching the highest-impact regressions and documenting a real pre-release audit trail.

**Architecture:** Execute the audit as a verify-fix-reverify loop centered on the active Android build graph. Use existing failing tests as the red phase where available, add targeted regression tests for new fixes, and update release-tracking docs as the source of truth for routing, settings propagation, installed-content ownership, and remaining risks.

**Tech Stack:** Android Gradle, Kotlin, Compose, Hilt, Room/DataStore, Robolectric/JUnit4, llama.cpp native bridge, WSL-hosted Gradle execution

---

## File Structure

- `docs/tracking/pre_release_audit_report.md`
  - Primary audit ledger: scope, module inventory, baseline results, routing matrix, settings propagation matrix, installed-content ownership matrix, severity, and release-confidence summary.
- `docs/tracking/pre_release_test_matrix.md`
  - Verification ledger by feature and test command.
- `docs/tracking/pre_release_patch_log.md`
  - Patch-by-patch change log with problem, fix summary, and verification evidence.
- `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt`
  - Pack conversion helpers; first confirmed regression source.
- `core/common/src/test/kotlin/com/vasyl/survivalai/core/common/model/GeoMathAndPackModelsTest.kt`
  - Existing failing regression tests for map metadata preservation.
- `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsScreen.kt`
  - Settings route wiring; likely source of Package Store navigation mismatch.
- `feature/settings/src/test/java/com/vasyl/survivalai/feature/settings/SettingsSubscreenLogicTest.kt`
  - Target for route-wiring regression coverage if a pure-logic seam is needed.
- `feature/packs/src/main/java/com/vasyl/survivalai/feature/packs/PacksScreen.kt`
  - Visible model filter wiring; current warnings point to unconsumed state.
- `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolver.kt`
  - Offline map runtime glue; current warnings point to cleanup and possible ownership-state follow-up.

### Task 1: Establish Audit Artifacts And Baseline Ledger

**Files:**
- Create: `docs/tracking/pre_release_audit_report.md`
- Create: `docs/tracking/pre_release_test_matrix.md`
- Create: `docs/tracking/pre_release_patch_log.md`

- [ ] **Step 1: Write the initial tracking files**

```markdown
# Pre-Release Audit Report

## Scope

- Android critical path: `app`, `core:*`, `feature:{chat,maps,onboarding,packs,settings}`
- Support services only when Android workflows depend on them

## Baseline Commands

- `./gradlew clean`
- `./gradlew assembleDebug`
- `./gradlew test`
- `./gradlew lint`
- `./gradlew detekt`

## Initial Findings

- `clean`: pass
- `assembleDebug`: pass with warnings
- `test`: failing in `core:common` map metadata conversion
```

- [ ] **Step 2: Run baseline commands and record real results**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew clean assembleDebug test"`
Expected: `clean` and `assembleDebug` succeed, `test` surfaces the first concrete regression to patch.

- [ ] **Step 3: Update the report with the WSL execution detail**

```markdown
## Environment Notes

- PowerShell cannot run Gradle directly from the WSL UNC workspace root.
- All Gradle verification commands run through `wsl.exe -d Ubuntu -e sh -lc`.
```

### Task 2: Fix Map Metadata Preservation Regression

**Files:**
- Modify: `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt:172-186`
- Test: `core/common/src/test/kotlin/com/vasyl/survivalai/core/common/model/GeoMathAndPackModelsTest.kt:50-124`
- Modify: `docs/tracking/pre_release_patch_log.md`

- [ ] **Step 1: Run the existing failing regression tests**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew :core:common:test --tests com.vasyl.survivalai.core.common.model.GeoMathAndPackModelsTest"`
Expected: FAIL on `map source option conversion preserves source metadata` and `geoboundaries map conversion keeps metadata source url for overlay rendering`.

- [ ] **Step 2: Implement the minimal fix in `PackModels.kt`**

```kotlin
fun GeneratedMapDownloadJob.toPackStoreSummary(): PackStoreSummary = PackStoreSummary(
    id = packId,
    title = title,
    fileName = fileName,
    category = PackCategory.Maps,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    hardwareFit = "Storage bound",
    tags = tags,
    deliveryMode = PackStoreDeliveryMode.DirectDownload,
    providerLabel = providerLabel,
    sourceUrl = sourceUrl.ifBlank { downloadUrl },
    sha256 = sha256,
)
```

- [ ] **Step 3: Re-run the focused regression test**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew :core:common:test --tests com.vasyl.survivalai.core.common.model.GeoMathAndPackModelsTest"`
Expected: PASS.

- [ ] **Step 4: Re-run the full JVM test baseline**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew test"`
Expected: either PASS or expose the next concrete regression.

- [ ] **Step 5: Record the fix in the patch log**

```markdown
- Files: `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/PackModels.kt`
- Problem: generated map packs replaced source metadata URLs with download URLs
- Patch: preserve source metadata and fall back to download URL only when metadata is blank
- Verification: `./gradlew :core:common:test --tests com.vasyl.survivalai.core.common.model.GeoMathAndPackModelsTest`
```

### Task 3: Verify Static Analysis And Route Warnings

**Files:**
- Modify: `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsScreen.kt`
- Modify: `feature/settings/src/test/java/com/vasyl/survivalai/feature/settings/SettingsSubscreenLogicTest.kt`
- Modify: `feature/packs/src/main/java/com/vasyl/survivalai/feature/packs/PacksScreen.kt`
- Modify: `feature/maps/src/main/java/com/vasyl/survivalai/feature/maps/OfflineMapPackResolver.kt`
- Modify: `docs/tracking/pre_release_audit_report.md`

- [ ] **Step 1: Run static-analysis commands after the first test fix**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew lint detekt"`
Expected: either PASS or surface actionable warnings / failures in settings, packs, or maps.

- [ ] **Step 2: Reproduce the settings routing mismatch with a regression seam**

```kotlin
@Test
fun `settings package store route uses insight store handler`() {
    val route = resolveSettingsPackageRoute(
        onOpenPacks = { "packs" },
        onOpenInsightStore = { "store" },
    )

    assertEquals("store", route())
}
```

- [ ] **Step 3: Implement the minimal route wiring fix**

```kotlin
SettingsDestination.Main -> MainSettingsScreen(
    viewModel = viewModel,
    onOpenAgent = { destination = SettingsDestination.Agent },
    onOpenMaps = { destination = SettingsDestination.Maps },
    onOpenPackageStore = onOpenInsightStore,
)

SettingsDestination.Agent -> AgentSettingsScreen(
    viewModel = viewModel,
    onBack = { destination = SettingsDestination.Main },
    onOpenPackageStore = onOpenInsightStore,
)
```

- [ ] **Step 4: Re-run the smallest relevant verification for route wiring**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew :feature:settings:testDebugUnitTest"`
Expected: PASS.

- [ ] **Step 5: Clean up warning-backed dead state only if verification proves it is unconsumed**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew :feature:packs:compileDebugKotlin :feature:maps:compileDebugKotlin"`
Expected: warning list narrows or reveals the next real gap to patch.

### Task 4: Expand Audit Documentation With Real Routing And Ownership Evidence

**Files:**
- Modify: `docs/tracking/pre_release_audit_report.md`
- Modify: `docs/tracking/pre_release_test_matrix.md`
- Modify: `docs/tracking/pre_release_patch_log.md`
- Modify: `ROUTING_MAP.md`

- [ ] **Step 1: Populate the routing matrix from verified app routes**

```markdown
| From | To | Path | Status | Evidence |
| --- | --- | --- | --- | --- |
| Home | Settings | `settingsRoute` | verified | `assembleDebug`, route review |
| Settings | Insight Store | `insightStoreRoute` | fixed | `feature:settings:testDebugUnitTest` |
| Settings | Packs | `packsRoute` | review pending | follow-up audit |
```

- [ ] **Step 2: Populate settings propagation and installed-content ownership matrices**

```markdown
| Setting | Persistence Owner | Runtime Consumer | Status |
| --- | --- | --- | --- |
| Location context | `AppPreferencesRepository` | chat/maps context assembly | verified |
| Plant ID auto-route | `AppPreferencesRepository` | chat attachment routing | review pending |
```

- [ ] **Step 3: Record every command and outcome in the test matrix**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew testFeatureSuite"`
Expected: PASS or a narrowed set of feature-level failures to continue fixing.

### Task 5: Final Verification And Release Confidence Update

**Files:**
- Modify: `docs/tracking/pre_release_audit_report.md`
- Modify: `docs/tracking/pre_release_test_matrix.md`
- Modify: `docs/tracking/pre_release_patch_log.md`

- [ ] **Step 1: Run the final Android verification set reached by this wave**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew assembleDebug test lint detekt"`
Expected: all completed tasks pass, or remaining failures are isolated and documented with severity.

- [ ] **Step 2: Write the release-confidence summary**

Add a `## Final Release Confidence` section to `docs/tracking/pre_release_audit_report.md` that records the actual final status for build, tests, lint, and detekt, followed by explicit bullet lists for critical routing fixes, settings propagation fixes, installed-content fixes, and remaining risks.

- [ ] **Step 3: Record the session handoff state**

Run: `wsl.exe -d Ubuntu -e sh -lc "cd /home/vasyl/projects/insight-terra && ./gradlew tasks --all > /tmp/insight-terra-gradle-tasks.txt && wc -l /tmp/insight-terra-gradle-tasks.txt"`
Expected: a reproducible task inventory snapshot is available for later audit continuation.

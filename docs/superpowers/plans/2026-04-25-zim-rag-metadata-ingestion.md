# ZIM RAG Metadata Ingestion Implementation Plan

## Current Status Notice

Status date: 2026-05-14. This is a historical plan. Split-ZIM validation and honest metadata wording have code/test evidence, but article-level ZIM extraction and search remain unimplemented. Use `docs/next_updates.md` before changing vault/RAG behavior.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make installed standalone and split ZIM packages reliably appear in Agent RAG context as honest metadata-aware offline sources.

**Architecture:** Keep the current package install and Agent prompt flow. Extend ZIM validation to operate on resolved archive sets, then tighten the Knowledge Vault prompt wording so the Agent knows what is installed without claiming article retrieval.

**Tech Stack:** Kotlin, Android Room repositories, JUnit4 unit tests, existing Gradle module test tasks.

---

## File Structure

- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidator.kt`
- Modify: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidatorTest.kt`
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/VaultRepository.kt`
- Test: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/VaultRagContextFormattingTest.kt`

### Task 1: Split ZIM Validation

**Files:**
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidator.kt`
- Modify: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidatorTest.kt`

- [x] **Step 1: Write failing split validation tests**

Add tests that create `wikipedia.zimaa` and `wikipedia.zimab`, write a header whose checksum position equals aggregate archive length minus 16, and assert validation passes. Add a second test where the aggregate checksum position is wrong and assert validation fails.

- [x] **Step 2: Run the focused test**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests "com.vasyl.survivalai.core.data.repository.ZimArchiveValidatorTest"`

Expected: split validation test fails before implementation.

- [x] **Step 3: Implement archive-set-aware validation**

Update `ZimArchiveValidator.validationErrorOrNull(file)` to resolve archive parts with `resolveInstalledZimArchiveFiles(file)`, read the header from the first part, and compare checksum position with `archiveFiles.sumOf(File::length) - 16L`.

- [x] **Step 4: Run the focused test again**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests "com.vasyl.survivalai.core.data.repository.ZimArchiveValidatorTest"`

Expected: all `ZimArchiveValidatorTest` tests pass.

### Task 2: Agent RAG Context Wording

**Files:**
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/VaultRepository.kt`
- Test: `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/VaultRagContextFormattingTest.kt`

- [x] **Step 1: Add a focused formatting test seam**

Extract the package-context formatting in `VaultRepository.buildRagContext` into an internal pure function such as `appendKnowledgePackageContext(builder, pack)` so it can be tested without Android `Context`, Room, or `StorageManager`.

- [x] **Step 2: Write failing wording test**

Add `VaultRagContextFormattingTest` with a synthetic `PackEntity` for `wikipedia_en_all_mini_2025-12.zim`. Assert the produced context contains `Installed offline ZIM source`, contains the file name, and contains `Article-level retrieval is not implemented yet`.

- [x] **Step 3: Run the focused test**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests "com.vasyl.survivalai.core.data.repository.VaultRagContextFormattingTest"`

Expected: formatting test fails before wording is updated.

- [x] **Step 4: Implement honest package wording**

Replace `Package retrieval is available through the knowledge vault package catalog.` with wording that says the package is installed as offline ZIM package metadata for Agent awareness, and that article-level retrieval is not implemented yet.

- [ ] **Step 5: Run the focused test again**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests "com.vasyl.survivalai.core.data.repository.VaultRagContextFormattingTest"`

Expected: formatting test passes.

### Task 3: Regression Verification

**Files:**
- Existing tests in `core/data/src/test/java/com/vasyl/survivalai/core/data/repository/`

- [ ] **Step 1: Run repository tests covering install/RAG behavior**

Run: `./gradlew.bat :core:data:testDebugUnitTest --tests "com.vasyl.survivalai.core.data.repository.*"`

Expected: repository tests pass.

- [ ] **Step 2: Inspect git diff**

Run: `git diff -- core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidator.kt core/data/src/test/java/com/vasyl/survivalai/core/data/repository/ZimArchiveValidatorTest.kt core/data/src/main/java/com/vasyl/survivalai/core/data/repository/VaultRepository.kt core/data/src/test/java/com/vasyl/survivalai/core/data/repository/VaultRagContextFormattingTest.kt`

Expected: changes are limited to split-ZIM validation, Agent context wording, and focused tests.

## Self-Review

- Spec coverage: split validation, honest Agent context wording, and focused tests are covered.
- Placeholder scan: no TBD/TODO placeholders.
- Type consistency: tasks use existing `PackEntity`, `ZimArchiveValidator.validationErrorOrNull`, and `VaultRepository.buildRagContext` names.

## Execution Note

Final verification steps are intentionally unchecked because implementation was committed before additional testing at the user's request.

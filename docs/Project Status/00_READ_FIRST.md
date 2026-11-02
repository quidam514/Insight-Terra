# Read First

This folder is the handoff system for continuing this project with a smaller local model.

## Golden Rules

1. The current repository code is the source of truth. Not these docs.
2. Do not guess. Inspect first.
3. Do not rewrite unrelated areas.
4. Do not delete working behavior.
5. Do not add empty future-work markers.
6. Make the smallest safe change.
7. Verify every change with the smallest relevant command.
8. Update these docs when behavior changes.
9. If you are unsure, stop and read more code before acting.
10. If a command stalls, stop it, record the stall, then continue with smaller checks.

## Required Reading Order

1. `../next_updates.md` - detailed next-update roadmap
2. `09_CURRENT_STATUS.md` - current verified status
3. `10_GAPS_RISKS_TECH_DEBT.md` - known risks and gaps
4. `01_PROJECT_OVERVIEW.md` - what the project is
5. `02_REPOSITORY_MAP.md` - where things live
6. `03_ARCHITECTURE.md` - how things connect
7. `04_FEATURE_INVENTORY.md` - what exists and what does not
8. Relevant file under `module-guides/` - deep dive on your area
9. `13_SAFE_CHANGE_POLICY.md` - what you can and cannot change
10. `06_BUILD_RUN_TEST_DEBUG.md` - how to build, run, and verify

## Before Editing Code

Answer all five questions:

1. What area am I changing?
2. Which files own that behavior?
3. What depends on those files?
4. What is the smallest safe change?
5. What command verifies the change?

If you cannot answer all five, do not edit. Read more.

## Current Critical Warning

The working tree is dirty as of 2026-05-14. Run `git status --short` before changing source. Preserve user changes.

## If Unsure

Stop. Inspect more code. Do not invent behavior.

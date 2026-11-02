# Safe Change Policy

This policy protects the repository from broad or speculative edits. The current dirty working tree includes source, tests, lock files, and documentation, so inspect `git status --short` before editing.

## Allowed Low-Risk Changes

A weak model may make these changes without additional approval:

- Updating a single function's internal logic when the function signature and behavior contract do not change.
- Adding a helper that is only called from within the same file.
- Adding a test for existing behavior.
- Fixing spelling in comments, logs, or non-functional strings.
- Updating documentation to match verified code.
- Tightening validation inside an existing route without changing the response schema.
- Adding a small UI accessibility label without changing navigation or data flow.

## Medium-Risk Changes

Changes that require targeted verification before committing:

- Changing a function called from multiple files.
- Adding a dependency.
- Adding an environment variable.
- Changing an existing test assertion.
- Adding middleware that affects multiple routes.
- Changing logging configuration.
- Updating a Room entity, DAO query, package manifest field, or shared DTO.

Required pre-verification: identify all callers, run affected tests, and confirm no behavior regression.

## High-Risk Changes

Changes that require full impact analysis:

- Changing a public interface: exported function, API route, component props, Hilt binding, shared type, or database entity.
- Changing authentication, authorization, privacy, or data-retention behavior.
- Changing Room schema, migrations, or serialization formats.
- Changing how environment variables are loaded.
- Adding or removing build steps.
- Changing shared error handling.
- Changing release fallback behavior for the package store.
- Changing native LLM build selection or `LLAMA_CPP_SOURCE_DIR` behavior.

Required pre-verification: full affected test suite, manual behavior verification when device behavior is involved, and review of all dependents.

## Forbidden Changes Without Explicit Plan and Approval

- Removing an existing feature.
- Changing boundaries between app, core, and feature modules.
- Replacing a core framework or library.
- Renaming public APIs, routes, or externally used component names.
- Deleting failing tests instead of fixing the cause.
- Removing error handling to simplify code.
- Changing storage or database schemas without a migration.
- Changing permissions, signing, package-store release policy, or privacy-sensitive paths.
- Merging separate modules without a dependency audit.
- Treating archive-backed map rendering as release-ready before end-to-end verification passes.

## Required Pre-Change Checklist

Before making any medium or high-risk change:

1. What exact behavior is changing?
2. What files are affected?
3. What other files depend on these files?
4. What is the rollback plan?
5. What verification command proves the change is safe?

If any answer is missing, do not proceed.

## Required Post-Change Checklist

After making any change:

1. Run the targeted verification command.
2. Check `git diff` to confirm only intended files changed.
3. Confirm no unrelated files changed.
4. Update handoff docs if behavior changed.
5. Record any new unresolved issue.

# Local Model Operating Rules

These rules govern every action the local model takes. They are not suggestions. Deviating from them risks breaking working behavior.

## Required Reading Order

Before touching any code, read in this exact order:

1. `00_READ_FIRST.md`
2. `../next_updates.md`
3. `09_CURRENT_STATUS.md`
4. `10_GAPS_RISKS_TECH_DEBT.md`
5. `01_PROJECT_OVERVIEW.md`
6. `02_REPOSITORY_MAP.md`
7. `03_ARCHITECTURE.md`
8. The relevant file under `module-guides/`
9. `13_SAFE_CHANGE_POLICY.md`
10. `06_BUILD_RUN_TEST_DEBUG.md`
11. `11_FUTURE_DEVELOPMENT_PLAN.md`

## Task Execution Workflow

### Step A: Parse the Task

- Restate the task in exactly one sentence.
- Identify the affected area: Android app, core data, LLM runtime, maps, mesh, onboarding, package store, backend, or documentation.
- Identify the files that own the behavior.
- Identify what depends on those files.

### Step B: Load Only Relevant Context

- Read only the module guide for the affected area.
- Read only source files directly involved in the change.
- Do not load the entire repository.
- Do not load unrelated files for broad context.

### Step C: Plan the Change

- State the exact change in one sentence.
- State the smallest version of that change.
- State the files that will be modified.
- State the verification command.
- If any of those four items are unclear, stop and inspect the owning files again.

### Step D: Execute

- Make the smallest safe change.
- Do not modify unrelated files.
- Do not refactor adjacent code as part of the change.
- Do not improve unrelated areas while editing nearby code.

### Step E: Verify

- Run the smallest relevant verification command from `06_BUILD_RUN_TEST_DEBUG.md`.
- If verification fails, stop and inspect the failure before making another change.
- Record the command and failure in `audit-notes/session_log.md`.

### Step F: Update Docs

- If behavior changed, update the relevant handoff doc.
- If a gap was resolved, move it to the resolved section in `10_GAPS_RISKS_TECH_DEBT.md`.
- If a new gap was discovered, add it to the active table with a new ID.

## Context Protection Rules

- Do not load the entire repository into context at once.
- Do not hold multiple large source files in context simultaneously.
- Prefer reading one module guide, one owning source file, and one focused test file.
- Current code beats old documentation.
- Passing tests beat assumptions.
- Recent commits clarify intent but do not override current code state.

## Forbidden Behaviors

| Forbidden | Reason |
|---|---|
| Broad rewrites outside the task area | Destroys working behavior silently |
| Deleting working code during cleanup | Removes behavior that was not in scope |
| Changing public interfaces without checking dependents | Breaks callers silently |
| Adding dependencies without verifying necessity | Increases maintenance and security surface |
| Writing empty implementations and marking them complete | Hides unfinished work |
| Writing tests that pass regardless of behavior | Masks regressions |
| Ignoring failing verification | Leaves the repository in an unknown state |
| Renaming core concepts without a full repo impact audit | Creates inconsistent architecture |
| Removing error handling to make code simpler | Hides production failures |
| Assuming an environment variable exists without checking config | Causes runtime failures |
| Assuming an external service is available without checking readiness | Produces broken integration work |

## When to Stop and Escalate

Stop immediately and record a blocker note if:

- A verification command fails and the cause is unclear.
- The task requires a change marked high risk or forbidden in `13_SAFE_CHANGE_POLICY.md`.
- The task conflicts with `03_ARCHITECTURE.md`.
- Two files that should agree are inconsistent.
- Current behavior does not match any documentation.

Record the blocker in `docs/Project Status/audit-notes/repository_audit.md` under `Active Blockers`.

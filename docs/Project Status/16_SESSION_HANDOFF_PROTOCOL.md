# Session Handoff Protocol

This file exists because local models lose context when a session ends or a context window is exceeded. Use this protocol to resume work safely.

## Before Ending a Session

Record the following at the end of every work session in `docs/Project Status/audit-notes/session_log.md`:

```md
## Session [date]

### Task
[What task was being worked on]

### Status
[Complete / In Progress / Blocked]

### Files Changed
[List files modified with one-line descriptions]

### Last Verified State
[Command run and result]

### Next Action
[Exact next step including file path and command]

### Blockers
[Any unresolved problems]
```

## When Resuming After Context Loss

1. Read `00_READ_FIRST.md`.
2. Read `docs/next_updates.md`.
3. Read `docs/Project Status/audit-notes/session_log.md` and find the most recent entry.
4. Read the relevant module guide.
5. Run the verification command from `Last Verified State`.
6. If verification passes, continue from `Next Action`.
7. If verification fails, read `10_GAPS_RISKS_TECH_DEBT.md` and record the regression.

## If the Session Log Is Empty or Missing

1. Read `00_READ_FIRST.md`.
2. Read `docs/next_updates.md`.
3. Read `09_CURRENT_STATUS.md`.
4. Run the project build and test commands from `06_BUILD_RUN_TEST_DEBUG.md` that fit the current task.
5. Record the current verified state in a new session log entry.
6. Identify the highest-priority unresolved task from `docs/next_updates.md` and `11_FUTURE_DEVELOPMENT_PLAN.md`.
7. Begin from Step A in `12_LOCAL_MODEL_OPERATING_RULES.md`.

## Minimum Context Load for a New Session

Load in this order, stopping when the task can be stated, scoped, and verified:

| Load Order | File | When to Stop Loading More |
|---|---|---|
| 1 | `00_READ_FIRST.md` | Never skip |
| 2 | `../next_updates.md` | If it identifies a P0 blocker, resolve that first |
| 3 | `09_CURRENT_STATUS.md` | If task is P0, stop here and resolve it first |
| 4 | `10_GAPS_RISKS_TECH_DEBT.md` | Stop if the task touches a high-severity gap |
| 5 | `03_ARCHITECTURE.md` | Load for cross-cutting work |
| 6 | Relevant module guide | Stop here for most module-specific tasks |
| 7 | `06_BUILD_RUN_TEST_DEBUG.md` | Load only relevant commands |

Do not load files you do not need for the current task.

## Context Recovery Commands

```powershell
git status --short
git log --oneline -10
```

Use the targeted command from `06_BUILD_RUN_TEST_DEBUG.md` for the affected area.

# Documentation Maintenance

Update these handoff docs immediately when code behavior, commands, status, or risks change.

## When to Update These Docs

| Trigger | Which Doc to Update |
|---|---|
| Architecture changes | `03_ARCHITECTURE.md`, relevant module guide |
| New feature area added | `04_FEATURE_INVENTORY.md`, new module guide |
| Feature completed | `04_FEATURE_INVENTORY.md`, `09_CURRENT_STATUS.md` |
| Feature broken | `09_CURRENT_STATUS.md`, `10_GAPS_RISKS_TECH_DEBT.md` |
| Build or test command changed | `06_BUILD_RUN_TEST_DEBUG.md` |
| New dependency added | `07_DEPENDENCIES_AND_ENVIRONMENT.md` |
| New environment variable added | `07_DEPENDENCIES_AND_ENVIRONMENT.md` |
| Gap resolved | Move it from active to resolved in `10_GAPS_RISKS_TECH_DEBT.md` |
| New gap discovered | Add it to the active table in `10_GAPS_RISKS_TECH_DEBT.md` |
| Public interface changed | Update architecture doc and affected module guides |
| Integration completed | Update `15_INTEGRATION_READINESS.md` and `11_FUTURE_DEVELOPMENT_PLAN.md` |

## Update Rules

- Update the smallest relevant doc.
- Do not duplicate long explanations across files; link to the canonical status doc instead.
- Keep `00_READ_FIRST.md` under 60 lines.
- Keep `12_LOCAL_MODEL_OPERATING_RULES.md` under 120 lines.
- Keep module guides under 150 lines each.
- Move resolved gaps out of the active table immediately.
- Never leave stale commands, paths, or architecture claims after a behavior change.
- After every significant commit, ask which handoff docs are now wrong.

## Review Checklist

Run this checklist whenever a significant code change is made:

1. Are all commands in `06_BUILD_RUN_TEST_DEBUG.md` still valid?
2. Do docs match current code structure and file paths?
3. Are completed tasks removed from active gap sections?
4. Are new risks documented?
5. Can a weak model follow `../next_updates.md` without guessing?
6. Is `09_CURRENT_STATUS.md` still accurate?
7. Are module guides consistent with current source code?

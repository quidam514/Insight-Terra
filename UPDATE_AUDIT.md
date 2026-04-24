# Updates Audit and Update Plan Generation

## Objective

Audit the current repository/project in depth and produce a **state-based update plan**, not implementation.

This instruction is intentionally **generic** and must be usable across different projects, stacks, architectures, and product types.

Your job is to:

1. audit the real current state of the project
2. identify gaps, errors, inconsistencies, stale logic, outdated plans, and missing integrations
3. identify update instructions, markdown plans, notes, or backlog items that are no longer aligned with the project’s actual current state
4. propose a **detailed, structured, project-specific update plan**
5. create that update plan as a new markdown file inside:

`root/temp/updates/`

using this exact naming format:

`update_dd_mm_hh_mm.md`

Where:
- `dd` = current day
- `mm` = current month
- `hh` = current hour
- `mm` = current minute

Example:
`update_16_04_11_42.md`

---

## Hard Rules

- **Do not implement anything**
- **Do not refactor anything**
- **Do not patch code**
- **Do not rename or move files**
- **Do not delete anything**
- **Do not generate code changes**
- **Do not create fake conclusions based on assumptions**
- **Do not rely on old plans without validating against current repo state**
- **Do not treat markdown/update docs as source of truth unless verified**
- The final output of this task is a **detailed update plan markdown file only**

This is an **audit + planning task**, not a development task.

---

## Core Principle

All conclusions must be based on the **actual current project state**.

That means you must verify against:
- live code
- active modules
- file structure
- configs
- tests
- routes
- services
- build/release files
- UI wiring
- docs
- temp/update folders
- task notes
- agent/orchestration files if applicable
- data/provider/integration layers if applicable

Do **not** assume something exists because it was planned before.

Distinguish clearly between:
- implemented and working
- implemented but incomplete
- partially wired
- placeholder/stub logic
- documented but not implemented
- outdated plan
- state-misaligned update
- valid future enhancement

---

## Audit Goals

The audit must identify, where applicable:

### 1. Structural Gaps
- missing modules
- incomplete subsystems
- broken architecture boundaries
- weak orchestration
- disconnected features
- poor cohesion between major areas

### 2. Errors and Weaknesses
- obvious bugs
- dead flows
- fragile glue code
- hidden coupling
- missing validation
- weak fallback handling
- state mismatch between frontend/backend/services
- configuration weaknesses
- broken UX flows
- inconsistent naming and navigation

### 3. Outdated Update Instructions
Review existing update documents, plans, temp notes, architecture docs, backlog markdowns, and similar instruction files.

Identify:
- updates already implemented
- updates partially implemented
- updates still relevant
- updates now outdated
- updates that conflict with the real current project structure
- updates that would be unsafe or misleading if applied blindly
- updates that need rewrite before use

These must be treated as **state-misaligned updates** when they no longer match reality.

### 4. Improvement Opportunities
Identify high-value, repo-specific improvements based on actual state, such as:
- architecture cleanup
- routing cleanup
- config consolidation
- missing feature completion
- UX consistency
- data normalization
- observability/logging
- stability hardening
- testing improvements
- release readiness
- platform consistency
- modularity improvements
- maintainability improvements

These are recommendations only. No implementation.

---

## Audit Method

Follow this sequence.

### Phase 1 — Project Inventory
Map the repository:
- top-level structure
- active application areas
- entrypoints
- services
- UI/app shells
- APIs
- agents/orchestrators if present
- storage/state layers
- settings/configuration systems
- docs/update folders
- test suites
- scripts
- release/build/packaging paths
- temp/reference/archive folders

Separate:
- active production code
- experimental code
- temp/reference code
- likely legacy/dead areas

### Phase 2 — Real Flow Assessment
Trace the actual working structure:
- startup/bootstrap flow
- routing/navigation flow
- request/task flow
- state/data flow
- user interaction flow
- settings/config flow
- provider/integration flow
- report/export/build flow where applicable

Identify mismatches between intended structure and actual wiring.

### Phase 3 — Feature State Review
Review each major subsystem and classify it:
- working
- incomplete
- inconsistent
- broken
- stubbed
- outdated
- overbuilt
- underbuilt
- not integrated

For each one, assess:
- actual state
- evidence
- gaps
- risks
- recommended update direction

### Phase 4 — Existing Updates / Docs / Plans Review
Review all relevant markdowns, notes, update docs, architecture docs, feature docs, temporary planning docs, and related instruction files.

For each one determine:
- still aligned with repo state
- partially aligned
- outdated
- contradictory
- risky to apply
- needs rewrite
- still valuable

### Phase 5 — Update Strategy Synthesis
Using only the validated audit findings, build a **new extensive update plan** that is grounded in the current state of the project.

This plan must:
- reflect the real repo condition now
- avoid repeating stale or invalid assumptions
- preserve working architecture where appropriate
- improve weak areas without breaking current system logic
- prioritize cohesion, stability, and maintainability
- be specific enough for future implementation work

---

## Required Output File

Create a new markdown file at:

`root/temp/updates/update_dd_mm_hh_mm.md`

If the folder does not exist, create it.

The file name must use the current date/time in this format:

`update_dd_mm_hh_mm.md`

Example:
`root/temp/updates/update_16_04_11_42.md`

Do not overwrite older update files unless explicitly instructed.

---

## Required Structure of the Generated Update File

The generated file must use the following structure.

# Project Update Plan

## 1. Executive State Summary
Provide a blunt summary of the project’s current condition:
- overall health
- main strengths
- major weaknesses
- biggest architecture concern
- biggest product concern
- biggest maintainability concern
- overall update priority assessment

## 2. Audit Basis
State what this plan was based on:
- code inspected
- modules reviewed
- docs reviewed
- update files reviewed
- limitations/uncertainties if any

## 3. Current State Overview
Summarize:
- active subsystems
- incomplete subsystems
- legacy/temp/reference areas
- architectural shape
- maturity snapshot

## 4. Key Findings
For each major finding include:
- title
- severity
- category
- evidence
- why it matters
- risk
- update direction

Severity levels:
- Critical
- High
- Medium
- Low

## 5. State-Misaligned Updates Review
This section is mandatory.

Create a table with:
- File / Update / Instruction
- Current mismatch
- Evidence from repo
- Risk if used blindly
- Status

Status must be one of:
- outdated
- partially outdated
- still aligned
- needs rewrite

Then add a written analysis of the worst mismatches.

## 6. Feature and System Update Plan
Break down the update plan by major subsystem.

For each subsystem include:
- current state
- main issues
- required update direction
- dependencies/constraints
- caution points to avoid breaking current logic

Examples of subsystems depending on project:
- app shell
- backend
- frontend
- routing
- chat
- charting
- reports
- settings
- agents
- orchestration
- RAG
- uploads
- maps
- dashboards
- portfolio
- screener
- auth
- workspace/project handling
- jobs/scheduler
- integrations/providers
- build/release
- testing/diagnostics

Use only what actually exists in the project.

## 7. Architecture Update Direction
Describe how future updates should approach:
- boundaries
- orchestration
- routing
- state flow
- module cohesion
- settings/config cohesion
- platform/environment consistency
- extensibility

This must be grounded in current repo state.

## 8. Reliability and Stability Priorities
List the most important update areas for:
- correctness
- resilience
- validation
- error handling
- state integrity
- environment robustness
- release/build confidence
- testing

## 9. Product Cohesion Priorities
Describe the update direction needed to make the project feel like one cohesive system:
- terminology
- navigation
- section consistency
- feature discoverability
- settings coherence
- UX continuity
- cross-feature integration
- context awareness where relevant

## 10. Prioritized Update Roadmap
Group recommendations into:

### Immediate
Critical or blocking update items.

### Near-Term
High-value structural and functional improvements.

### Strategic
Longer-horizon improvements that should only happen after re-baselining.

Each item must be concrete and tied to actual audit findings.

## 11. Quick Wins
List practical, high-value update opportunities that are obvious from the audit and low-risk to plan next.

## 12. Constraints and Guardrails for Future Implementation
Describe what future implementation work must respect, such as:
- preserve working flows
- avoid replacing stable existing systems without reason
- do not apply outdated markdown instructions blindly
- re-verify temp/reference repos before reuse
- maintain architecture cohesion
- avoid duplicate parallel systems
- avoid UI-only fake completeness
- preserve validated naming and routing unless justified

## 13. Evidence Index
Index the key files, modules, folders, docs, and references that justified the plan.

---

## Required Quality Standard

The generated update plan must be:

- extensive
- grounded
- critical
- specific
- structured
- evidence-based
- generic enough to apply to any repo type
- detailed enough to guide future implementation safely

It must **not** be:
- generic filler
- motivational commentary
- a vague wishlist
- based on old assumptions
- disconnected from current codebase reality

---

## Additional Required Analysis

Explicitly look for and call out:

### Illusion of Completeness
Features that look present in docs/UI/folder structure but are not actually complete underneath.

### Orphan Systems
Subsystems, docs, folders, utilities, or flows with weak or no real connection to live project execution.

### Fragile Bridges
Adapters or glue logic holding unrelated pieces together in brittle ways.

### Future-Work Traps
Old plans or tempting update instructions that should **not** be used until the project is re-baselined.

### Parallel Logic Risk
Cases where multiple overlapping systems appear to solve the same problem in inconsistent ways.

### Configuration Sprawl
Cases where settings, providers, toggles, environments, or model/data source configuration are spread inconsistently.

---

## Working Style

- Think before concluding.
- Verify against real files and wiring.
- Be skeptical of documentation until confirmed.
- Tell it like it is.
- Prefer deeply justified findings over shallow quantity.
- Cover the repo broadly, but keep recommendations grounded.
- No implementation.

---

## Final Deliverable

Create only:

`root/temp/updates/update_dd_mm_hh_mm.md`

This file must contain the full detailed update plan derived from the audit.

No implementation.
No code changes.
No refactors.
No fixes.
No placeholder summary outside the generated update file.
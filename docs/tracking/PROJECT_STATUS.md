# Project Status

Last updated: 2026-04-17

## Overall

The Android product shell is currently aligned around `Chat`, `Maps`, and `Settings`, and `:app:assembleDebug` succeeds in WSL with `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`. Radio has been removed from the active product and from the deeper shared/data layers that previously supported it. Knowledge Vault, Package Store, and Agent Configuration are treated as `Settings` responsibilities, while Chat remains the primary user-facing entry point for model interaction and knowledge retrieval.

The repo now reflects the intended shell more closely than before: dormant standalone `library`, `vault`, `vision`, and `workspace` feature modules have been removed from the active Gradle build graph, and chat now models engine readiness with explicit states instead of a loose ready/not-ready boolean. The remaining major uncertainty is still real-device validation, especially around `llama.cpp` / GGUF runtime behavior and broader regression coverage.

## Subsystem Status

| Area | Status | Notes |
| --- | --- | --- |
| Android app shell | Active | `Chat`, `Maps`, and `Settings` are the shipped shell and assemble successfully. |
| Local LLM integration | Partial | Build integration is in place and the repo vendors `third_party/llama.cpp-b8565`, but no real-device GGUF generation pass is recorded here. |
| Chat orchestration | Active | Attachment-aware chat flow, explicit engine-state handling, transcript export, and local sessions exist in the active shell. |
| Knowledge Vault / RAG | Partial | Vault content is treated as agent-fed retrieval infrastructure rather than a standalone reader surface. |
| Maps / GPS | Partial | Offline maps, waypoints, and chat handoff are present, but device-backed navigation confidence still needs broader validation. |
| Package Store | Active | Package browsing and install flows remain available through the Settings-driven configuration path. |
| Plant identification | Partial | Plant handling is retained as backend agent logic driven from chat attachments rather than a dedicated mode. |
| Backend services | Active minimal service | `backend/` and `Insight Package Store/` remain part of the repo, but this pass focused on Android integration rather than rerunning Node verification. |

## Recent Progress

- Simplified the active shell to `Chat`, `Maps`, and `Settings`.
- Removed radio from the app shell, shared models, data layer, and database schema.
- Moved Knowledge Vault, Package Store, and Agent Configuration expectations under Settings.
- Simplified onboarding so it defaults to the best-fit model while still offering alternatives through a dropdown.
- Removed dormant `feature:library`, `feature:vault`, `feature:vision`, and `feature:workspace` modules from the active Gradle build graph.
- Replaced the old chat readiness boolean with explicit engine states: `Unknown`, `NoModel`, `Loading`, `Ready`, `Error`.
- Added targeted JVM coverage for chat engine-state resolution.
- Reduced visible UI clutter across chat, maps, and settings so visible controls map to real backend support.
- Updated repo routing/offline documentation to reflect the current shell contract instead of the older standalone-surface design.

## Current Definition Of Done

For active Android work, a change should generally meet the following:

- Relevant modules compile.
- The shipped app shell exposes only backend-backed flows.
- User-facing states are explicit when inference or package prerequisites are missing.
- Tracking docs are updated when the product contract materially changes.

## Not Yet Done

- Real-device GGUF inference validation against the vendored `llama.cpp` runtime.
- Real-device validation for knowledge-vault `.zim` ingestion and agent retrieval behavior.
- Broader Compose/UI coverage across chat, maps, and settings.
- Broader end-to-end regression coverage for package install and backend-assisted flows.
- Production signing/distribution setup and live release endpoint verification.

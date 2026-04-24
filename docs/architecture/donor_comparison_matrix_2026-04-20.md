# Donor Comparison Matrix: Insight Terra vs PocketLLM Donor

Date: 2026-04-20

## Scope and Constraints

- Target project: Insight Terra (offline-first Android app with local GGUF inference).
- Donor baseline: `Temp/PocketLLM-feature-backend-api-dev` (Flutter + FastAPI cloud/provider orchestration).
- Adoption rule used in this pass: keep Insight Terra offline-first and local-runtime-first; import only patterns that improve reliability without introducing cloud dependency requirements.

## Matrix

| Workflow Area | Insight Terra (Current) | Donor Pattern | Gap Severity | Decision / Action |
| --- | --- | --- | --- | --- |
| Chat session lifecycle | Room-backed local sessions/messages with history, clear, delete, rename, export in `feature/chat/ChatScreen.kt` and `core/data/repository/ChatRepository.kt`. | Explicit backend chat CRUD (`/v1/chats`, `/v1/chats/{id}/messages`) with typed schemas. | Low | Keep local-first architecture; no backend orchestration adoption needed. |
| Streaming and cancellation | Local streaming generation, cancellation paths, and send recovery logic in chat ViewModel flows. | Backend currently rejects stream (`501`) in `pocketllm-backend/app/services/chats.py`. | None | No donor adoption; Insight Terra is already stronger for local generation streaming. |
| Model lifecycle | Offline package import/install/remove/recovery and GGUF preflight/smoke checks in packs/settings flows. | Remote provider activation + model import/default selection, with fallback catalog messaging. | Low | Keep current local model lifecycle; continue borrowing status-message clarity patterns where useful. |
| Agent identity and model binding | DB-backed agent profiles with active agent switching and model pack binding (`AgentRepository`). | Per-chat `model_config_id` assignment and update APIs. | Medium | Keep agent-centric local binding; donor per-chat model binding is not required for current product contract. |
| Attachment shortcuts (file/image/location) entry routing | Chat composer supports image/file/location attach; Home quick actions previously routed only new chat/file/image into chat entry queue. | Donor composer supports multiple attach affordances (image/file/camera/search). | High | Fixed: added Home quick action route for location-to-chat entry (new pending action). |
| Vision + Plant ID bridge | Local Plant ID assets, orchestrator heuristics, and fallback card rendering in chat and settings. | No equivalent donor plant/vision offline bridge. | None | Keep Insight Terra implementation; donor is not a source for this workflow. |
| Settings routing and control surface | Multi-screen settings with central ViewModel and runtime diagnostics export. | Donor settings include several sections marked coming soon. | Low | Keep Insight Terra settings structure; no donor migration needed. |
| Package store resilience | Package store repo with checksum verification and embedded catalog fallback. | Provider model catalog fallback to public list and explicit messages. | Low | Keep current package store architecture; continue explicit fallback messaging style where relevant. |
| Test hardening discipline | Broad unit tests exist; one chat integration test fake drifted behind DAO interface. | Donor backend includes focused service-level tests for provider/chat behaviors. | Medium | Fixed the interface drift in local test fake and added coverage for new location shortcut behavior. |

## Applied Borrowed Pattern(s)

- Improved entry-point reliability by making attachment routing explicit and test-backed, similar in spirit to donor's explicit endpoint-driven state transitions.
- Preserved Insight Terra's offline-first runtime contract while adopting the donor's reliability style (typed, explicit flow transitions and clearer path coverage).

## Deferred / Non-Adopted Donor Patterns

- Cloud provider activation and key-managed backend inference orchestration.
- Supabase-backed chat history persistence.
- Remote multi-provider model brokerage as a runtime requirement.

These were intentionally not adopted because they conflict with Insight Terra's local/offline model contract.

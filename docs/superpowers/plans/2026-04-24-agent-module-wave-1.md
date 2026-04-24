# Agent Module Wave 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the active agent path deterministic, runtime-settings-backed, and verifiable for code-level readiness.

**Architecture:** Keep the existing module graph and extract only small focused helpers from `ChatViewModel` behavior. Prompt assembly becomes a tested context builder, runtime settings gain persisted `topP`, and pending Plant ID resume follows the same context behavior as normal chat sends.

**Tech Stack:** Kotlin, Android Compose, Hilt, Room, DataStore, kotlinx.coroutines Flow, llama.cpp JNI bridge, JUnit.

---

## File Structure

- Modify: `core/common/src/main/kotlin/com/vasyl/survivalai/core/common/model/LlmRuntimeSettings.kt` to add normalized `topP`.
- Modify: `core/data/src/main/java/com/vasyl/survivalai/core/data/preferences/DataStoreAppPreferencesRepository.kt` to persist `topP`.
- Modify: `core/llm/src/main/java/com/vasyl/survivalai/core/llm/NativeBridge.kt` and `NativeLlamaEngine.kt` to pass `topP` into context preparation.
- Modify: `core/llm/src/main/cpp/llama_bridge.cpp` and `llama_bridge_stub.cpp` to accept the new JNI parameter without changing failure semantics.
- Create: `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/AgentPromptContextBuilder.kt` for deterministic source ordering and compact trimming.
- Modify: `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatContextEnvelope.kt` to delegate system sections to the builder.
- Modify: `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt` to use the builder for normal sends and pending Plant ID resume.
- Modify: `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/AgentSettingsScreen.kt` and `SettingsViewModel.kt` to expose and save `top_p`.
- Test: `feature/chat/src/test/java/com/vasyl/survivalai/feature/chat/AgentPromptContextBuilderTest.kt`.
- Test: update `feature/chat/src/test/java/com/vasyl/survivalai/feature/chat/ChatContextEnvelopeTest.kt`.
- Test: update `feature/settings/src/test/java/com/vasyl/survivalai/feature/settings/SettingsSubscreenLogicTest.kt` if pure helper coverage is needed.
- Modify: `docs/tracking/WORKLOG.md` or `docs/tracking/TEST_STATUS.md` with validation outcomes and any stalls.

### Task 1: Runtime Top-P Setting

- [ ] Add `defaultLlmTopP = 0.95f` and `topP: Float = defaultLlmTopP` to `LlmRuntimeSettings`.
- [ ] Normalize `topP` with `topP.coerceIn(0f, 1f)`.
- [ ] Add DataStore key `llm_top_p`, load it in `buildLlmRuntimeSettings`, and write it in `setLlmRuntimeSettings`.
- [ ] Add `topP` to `NativeBridge.prepareContext` and `NativeLlamaEngine.PreparedRuntimeState`.
- [ ] Pass `topP` from normalized runtime settings to native context preparation.
- [ ] Update JNI C++ signatures to include `topP`; set llama sampling params if the bridge has an existing sampling parameter object, otherwise accept the parameter and leave runtime behavior unchanged only in the stub path.
- [ ] Run `./gradlew.bat :core:common:test :core:data:test :core:llm:test`.

### Task 2: Deterministic Agent Prompt Context Builder

- [ ] Create `AgentPromptContextBuilder.kt` with `AgentPromptContextBuilder`, `AgentPromptContextInput`, and `AgentPromptContextResult`.
- [ ] Implement section generation in the required order: persona, safety/offline rules, location, vision, plant, vault, history.
- [ ] Keep user input outside system sections as the compiled prompt user text.
- [ ] Compact whitespace and trim each block to a bounded character budget while preserving source headings.
- [ ] Add tests proving ordering, missing-source omission, and history trimming.
- [ ] Run `./gradlew.bat :feature:chat:test`.

### Task 3: Chat Flow Builder Integration

- [ ] Replace direct `buildChatSystemSections` call sites in `ChatScreen.kt` with the new builder.
- [ ] Keep existing conversation-aware user prompt behavior, but ensure the latest user request remains last.
- [ ] Make pending Plant ID resume call `locationContextProvider.buildLocationBlock()` when location context is enabled and mode requires it.
- [ ] Ensure generation failure still deletes the user turn and restores input/attachments.
- [ ] Run `./gradlew.bat :feature:chat:test`.

### Task 4: Settings UI Wiring

- [ ] Add `top_p` slider/input state beside temperature and min-p in `AgentSettingsScreen.kt`.
- [ ] Update `saveLlmRuntimeSettings` to accept and validate `topPInput`.
- [ ] Ensure reset defaults clears top-p to `defaultLlmTopP`.
- [ ] Keep unsupported UI out of the screen; no dead toggle is added for vision if no real selectable pack exists.
- [ ] Run `./gradlew.bat :feature:settings:test`.

### Task 5: Donor Audit Notes

- [ ] Record PocketPal features reviewed: runtime tuning, model UX, memory/performance diagnostics, message editing/retry, HF model handling.
- [ ] Mark Wave 1 adopted feature: persisted `top_p` runtime tuning.
- [ ] Mark later-wave candidates: token/s performance diagnostics, richer model metadata, retry-with-model UX.
- [ ] Confirm no donor branding or code is copied.

### Task 6: Full Validation

- [ ] Run `./gradlew.bat clean`.
- [ ] Run `./gradlew.bat test`.
- [ ] Run `./gradlew.bat lint`.
- [ ] Run `./gradlew.bat assembleDebug`.
- [ ] If a command stalls, stop it, document the stall in tracking docs, and continue to the next command.

## Self-Review

- Spec coverage: Wave 1 covers prompt ordering, runtime settings, chat flow integration, settings wiring, donor audit notes, and code-level validation.
- Placeholder scan: No placeholder implementation steps remain.
- Type consistency: Runtime setting name is `topP`; UI label is `top_p`; persisted key is `llm_top_p`.

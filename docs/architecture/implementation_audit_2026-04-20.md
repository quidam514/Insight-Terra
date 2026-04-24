# Implementation Audit: Agent + Chat + Model Workflows

Date: 2026-04-20

## Objective

Audit and harden Insight Terra's agent/chat/model workflow edges against the donor baseline while preserving offline-first behavior and local GGUF inference.

## Evidence Reviewed

- Architecture and routing docs:
  - `README.md`
  - `PROJECT_STRUCTURE.md`
  - `ROUTING_MAP.md`
  - `Agents.md`
- Insight Terra implementation areas:
  - `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt`
  - `feature/settings/src/main/java/com/vasyl/survivalai/feature/settings/SettingsViewModel.kt`
  - `app/src/main/java/com/vasyl/survivalai/app/home/HomeModels.kt`
  - `app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt`
  - `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/AgentRepository.kt`
  - `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ChatRepository.kt`
  - `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ChatEntryRequestRepository.kt`
- Donor references:
  - `Temp/PocketLLM-feature-backend-api-dev/lib/services/remote_chat_service.dart`
  - `Temp/PocketLLM-feature-backend-api-dev/lib/services/chat_history_service.dart`
  - `Temp/PocketLLM-feature-backend-api-dev/lib/services/remote_model_service.dart`
  - `Temp/PocketLLM-feature-backend-api-dev/pocketllm-backend/app/services/chats.py`
  - `Temp/PocketLLM-feature-backend-api-dev/pocketllm-backend/app/services/provider_configs.py`

## Key Findings

1. High: Home-level chat entry routing did not include a direct location attachment action.
   - Chat composer already supported location attachment, but Home quick actions only queued new chat/file/image entry actions.
   - This left location context less reachable from the top-level UI launch path.

2. Medium: Unit test contract drift was present in chat integration tests.
   - `VaultDao` added `deleteById`, but the test fake in `ChatViewModelSendIntegrationTest` did not implement it.
   - This broke broader chat unit test compilation when running feature-level tests.

3. Medium (observed, not fixed in this pass): legacy agent profile fields still exist in preferences while active agent identity is DB-backed.
   - This is not currently breaking behavior but remains a state-model duplication risk.

## Hardening Implemented in This Pass

- Added a dedicated Home quick action for location-to-chat routing.
- Extended chat entry action queue with location action support and handling in chat pending-entry consumption.
- Added/updated tests validating quick-action presence and location quick-action summary behavior.
- Fixed `VaultDao` fake implementation drift in chat integration tests to restore feature test compilation path.

## Validation Executed

- `wsl.exe -d Ubuntu --cd "/home/vasyl/projects/insight-terra" ./gradlew :app:testDebugUnitTest --tests "com.vasyl.survivalai.app.home.HomeDashboardLogicTest"`
  - Result: PASS
- `wsl.exe -d Ubuntu --cd "/home/vasyl/projects/insight-terra" ./gradlew :feature:chat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.chat.ChatScreenLogicTest"`
  - Result: PASS
- `wsl.exe -d Ubuntu --cd "/home/vasyl/projects/insight-terra" ./gradlew :feature:chat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.chat.ChatViewModelSendIntegrationTest"`
  - Result: PASS
- `wsl.exe -d Ubuntu --cd "/home/vasyl/projects/insight-terra" ./gradlew :app:testDebugUnitTest --rerun-tasks`
  - Result: PASS (fresh run)
- `wsl.exe -d Ubuntu --cd "/home/vasyl/projects/insight-terra" ./gradlew :feature:chat:testDebugUnitTest --rerun-tasks`
  - Result: PASS (fresh run)

## Remaining Risks and Follow-Ups

- Preferences-vs-DB agent profile duplication should be normalized into one authoritative model surface.
- `feature/chat/ChatScreen.kt` remains large and highly coupled; future extraction into focused units would reduce regression risk.
- Full project-wide verification was not run in this pass; app and chat module-wide unit suites and targeted touched-workflow suites were run.

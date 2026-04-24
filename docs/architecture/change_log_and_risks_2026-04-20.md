# Change Log and Remaining Risks

Date: 2026-04-20

## File-Level Change Log

### Functional updates

- `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ChatEntryRequestRepository.kt`
  - Added `ChatEntryAction.AttachLocation`.

- `app/src/main/java/com/vasyl/survivalai/app/home/HomeModels.kt`
  - Added new `HomeAction.ShareLocationToChat`.
  - Added `Share Location` quick action in `buildQuickActions(...)`.
  - Quick action summary now reflects whether a live fix is currently available.

- `app/src/main/java/com/vasyl/survivalai/app/home/HomeScreen.kt`
  - Routed `HomeAction.ShareLocationToChat` to chat entry queue with `ChatEntryAction.AttachLocation` and chat navigation.
  - Added icon mapping for the new home action.

- `feature/chat/src/main/java/com/vasyl/survivalai/feature/chat/ChatScreen.kt`
  - Added pending-entry handler branch for `ChatEntryAction.AttachLocation`, routed to `viewModel.attachCurrentLocation()`.

### Test updates

- `app/src/test/java/com/vasyl/survivalai/app/home/HomeDashboardLogicTest.kt`
  - Updated quick-action count expectation to include location shortcut.
  - Added assertions that location quick action is present and summary text changes based on location availability.

- `feature/chat/src/test/java/com/vasyl/survivalai/feature/chat/ChatViewModelSendIntegrationTest.kt`
  - Updated `FakeVaultDao` to implement `deleteById(id: String)` after DAO contract expansion.

## Validation Commands and Outcome

- `:app:testDebugUnitTest --tests "com.vasyl.survivalai.app.home.HomeDashboardLogicTest"` -> PASS
- `:feature:chat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.chat.ChatScreenLogicTest"` -> PASS
- `:feature:chat:testDebugUnitTest --tests "com.vasyl.survivalai.feature.chat.ChatViewModelSendIntegrationTest"` -> PASS
- `:app:testDebugUnitTest --rerun-tasks` -> PASS (fresh run)
- `:feature:chat:testDebugUnitTest --rerun-tasks` -> PASS (fresh run)

All commands were executed through WSL Ubuntu from the project directory.

## Remaining Risks

1. Agent profile duplication risk remains
   - Agent persona/name/instructions exist in preferences and in DB-backed agent entities; runtime authority should be further consolidated.

2. Large chat module blast radius
   - `ChatScreen.kt` still concentrates view, state orchestration, and side effects in one large unit; future refactors remain high-impact.

3. Entry-path dependency on context availability
   - Home `Share Location` route now reaches chat reliably, but final attachment still depends on current/last-known location context and location-context preference state.

4. Verification scope
   - App and chat module unit suites passed, but full-project unit/instrumentation/e2e runs were not executed in this pass.

## Suggested Next Steps

1. Run cross-module unit coverage beyond app/chat and add instrumentation checks for high-risk UI flows.
2. Plan a focused cleanup to retire or bridge legacy preference-based agent profile fields.
3. Extract chat entry-action routing logic into a dedicated, directly unit-tested mapper to reduce UI branching drift.

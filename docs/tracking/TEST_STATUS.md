# Test Status

Last updated: 2026-04-24

## Current Confidence Sources

- `:app:assembleDebug` succeeds in WSL with `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`.
- The active app shell now builds without the dormant standalone `library`, `vault`, `vision`, or `workspace` feature modules in the Gradle graph.
- `feature:chat` contains targeted JVM coverage for session export logic, send gating, send-failure input restoration, session-title derivation, engine-state resolution, attachment-only send orchestration, plant attachment routing, and `ChatViewModel` send failure/recovery integration paths for no-model, invalid-GGUF, runtime-failure, stop/cancel, and recovery-to-success scenarios.
- `feature:maps`, `feature:packs`, `feature:settings`, `core:common`, and `core:data` still contain targeted JVM tests from earlier stabilization work.
- `feature:settings` now contains targeted JVM coverage for diagnostics export, support-pack resolution, and state aggregation for selected agent/support-pack/map-pack metadata.
- `core:data` now contains targeted JVM coverage for one-time migration of legacy preference-backed agent identity into the first DB-backed active agent, closing the documented parallel-authority risk in agent setup.
- The repo vendors `third_party/llama.cpp-b8565`, so compile-time integration does not depend on an external checkout.
- Direct Windows verification now also confirms `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest` passes from `E:\CODEX\insight-terra`.
- Connected Android coverage now runs successfully on the `Medium_Phone` emulator via direct `adb.exe` and Gradle invocation.
- Manual emulator smoke now confirms a cold launch resolves `com.vasyl.survivalai/.app.MainActivity` and stays top-resumed without an `AndroidRuntime` crash.
- `feature:maps` compile verification now runs clean after the diagnostics/parser cleanup and scoped legacy MapLibre suppression.
- Backend and package-store published start commands both boot successfully and answer live HTTP probes.
- Package source verification now passes across the catalog (`82` checks).

## Verified Commands

- `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :app:assembleDebug`
- `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon clean :app:assembleDebug`
- `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest :feature:settings:testDebugUnitTest`
- `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest`
- `./gradlew :core:data:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:maps:testDebugUnitTest :feature:chat:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`
- `.\gradlew.bat assembleDebug lint detekt testFeatureSuite`
- `.\gradlew.bat connectedDebugAndroidTest`
- `.\gradlew.bat :feature:maps:compileDebugKotlin --warning-mode all --rerun-tasks`
- `.\gradlew.bat assembleDebug lint detekt testFeatureSuite connectedDebugAndroidTest`
- `adb shell am instrument -w -e additionalTestOutputDir /sdcard/Android/media/com.vasyl.survivalai/additional_test_output com.vasyl.survivalai.test/androidx.test.runner.AndroidJUnitRunner`
- `adb shell am start -W -n com.vasyl.survivalai/.app.MainActivity`
- `npm run verify:sources`
- backend `npm start` with `HOST=127.0.0.1 PORT=18080` + `GET /health`
- package store `npm start` with `HOST=127.0.0.1 PORT=18081` + `GET /packs`
- `C:\Users\Vasyl\AppData\Local\Android\Sdk\platform-tools\adb.exe devices` (`emulator-5554 device`)
- `.\gradlew.bat clean`
- `.\gradlew.bat test`
- `.\gradlew.bat lint` after fixing the existing BLE legacy-write lint blocker in `feature:meshchat`
- `.\gradlew.bat assembleDebug`

## Current Gaps

- No real-device record yet for GGUF generation against the vendored `llama.cpp` runtime.
- No real-device record yet for knowledge-vault `.zim` ingestion and retrieval through the chat agent flow.
- Compose UI coverage exists for the shipped shell through `app` and `feature:chat` connected tests, but it is still narrow.
- No end-to-end package installation regression suite is recorded in this pass.
- `adb.exe` is not on `PATH` in the current shell, so emulator automation still depends on the explicit SDK path.

## Next Test Targets

### `feature:chat`

- Keyboard and tab-return lifecycle behavior
- Additional attachment coverage beyond shared-context and plant-orchestrator routing
- Additional `ChatViewModel` failure coverage beyond no-model / invalid-model / runtime-failure / stop-cancel / recovery-to-success
- Explicit engine-state rendering branches

### `feature:maps`

- Lifecycle recovery after background/return
- Chat handoff for waypoint and navigation context
- GPS unavailable/error rendering

### `feature:settings`

- Knowledge Vault ingestion state handling
- Package Store entry and view-model flow coverage beyond pure state aggregation
- Agent configuration persistence

### `core:data`

- Package install and cleanup behavior
- Plant asset install and verification flow
- Retrieval registration for imported knowledge assets

## Exit Criteria For Better Coverage

The project should not rely only on successful assembly for core user flows. A stronger baseline should include:

- targeted view-model or repository coverage for the shipped shell modules
- at least one executed instrumentation path for the active shell beyond the current home/chat coverage
- at least one real-device GGUF smoke pass
- at least one real-device knowledge-vault retrieval pass through chat

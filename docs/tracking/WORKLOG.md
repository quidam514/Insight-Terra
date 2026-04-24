# Worklog

## 2026-04-24

- Started Agent Module Wave 1 hardening with a staged design and plan under `docs/superpowers` because the full request spans chat, GGUF runtime, context, location, vision, plant ID, settings, packages, and donor review.
- Added persisted `top_p` runtime configuration and wired it through DataStore, settings UI state, `NativeLlamaEngine`, the JNI bridge signature, and the llama.cpp sampling setup.
- Added a centralized prompt-context builder for deterministic agent context ordering: persona, safety/offline rules, location, vision attachments, Plant ID, vault retrieval, and chat history.
- Updated pending Plant ID resume so follow-up inference can include the same automatic location context path used by normal chat sends.
- Reviewed the PocketPal donor repo for local model UX, runtime tuning, chat UX, metadata, and diagnostics. Wave 1 ports the fitting `top_p` runtime tuning concept; performance metrics and richer model metadata remain later-wave candidates.
- Fixed an existing `feature:meshchat` BLE lint blocker by annotating legacy GATT descriptor/characteristic write helpers after confirming transport availability already gates required BLE permissions.
- Verified Agent Module Wave 1 with `.\gradlew.bat clean`, `.\gradlew.bat test`, `.\gradlew.bat lint`, and `.\gradlew.bat assembleDebug`.

## 2026-04-21

- Consolidated the remaining legacy agent-state bridge so `AgentRepository.seedDefaultAgent()` now consumes old preference-backed agent identity once, seeds the first DB-backed active agent from it when needed, and clears the legacy preference keys instead of leaving two competing authorities in place.
- Added `core:data` JVM coverage for that migration path in `AgentRepositoryLegacyMigrationTest`, covering both customized legacy-agent migration and the default bundled-agent fallback when no legacy identity is present.
- Fixed stale `feature:settings` JVM expectations that still referenced the removed `extractBillionParams` helper, aligning the subscreen test with the shipped `estimateParamsLabel()` behavior so the broader repo verification pass runs cleanly again.
- Verified the active Android shell and core data path with `./gradlew :core:data:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:maps:testDebugUnitTest :feature:chat:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug --rerun-tasks`.

## 2026-04-18

- Extracted `feature:settings` state aggregation into a testable helper and added JVM coverage for selected-agent fallback, support-pack resolution, active map-pack metadata, and storage usage totals.
- Added `feature:chat` JVM coverage for send blocking, submit gating, and session-title derivation so chat readiness logic is exercised beyond the earlier engine-state checks.
- Extracted the chat send prerequisite failure state into a dedicated helper so the input-restoration contract is covered directly without duplicating the full `ChatViewModel` dependency graph in tests.
- Added a Robolectric-backed `ChatViewModel` integration test that covers no-model failure, invalid-GGUF failure, and recovery to a successful local send after replacing the model payload with a valid GGUF file.
- Expanded the Robolectric chat harness to cover a runtime inference failure and recovery on the next successful send, so the real `ChatViewModel` send path now exercises both preflight and generation-time failure handling.
- Extended the same chat harness to cover `stopGeneration()` so cancellation now verifies partial assistant reply preservation, cleared streaming state, and the expected stopped-status message.
- Added an attachment-only send case to the Robolectric chat harness so shared context handoff now verifies synthetic prompt construction, successful local send, and pending-attachment cleanup.
- Added dedicated `PlantChatOrchestrator` Robolectric coverage for plant-image asset gating, successful recognized-card generation with installed offline assets, cached identical-image reuse, and memory-only follow-up injection without a new image.
- Fixed the `OrganicMapsRuntimeEngine` runtime-interface drift that surfaced during the chat test pass so the full `feature:chat` unit-test graph compiles again with route-guidance listener support wired back into the Organic Maps engine.
- Aligned `feature:chat` unit-test configuration with the maps module by enabling Android resource-backed unit tests, Robolectric, and core-library desugaring required by the transitive maps/organicmaps dependency path.
- Verified the new coverage with `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest :feature:settings:testDebugUnitTest`.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after wiring the send-failure helper into `sendMessage()`.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after adding the `ChatViewModel` integration harness and the chat-module test configuration updates.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after extending the harness for generation-time runtime failure and recovery.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after adding the stop/cancel chat path.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after adding the shared-attachment-only send case.
- Re-ran `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew --no-daemon :feature:chat:testDebugUnitTest` after adding the plant orchestrator coverage and repairing the Organic Maps runtime compile drift it surfaced.

## 2026-04-15

- Added `scripts/setup-android-build-env.sh` so local and CI Android verification auto-detect common Linux/WSL JDK and SDK installs and create an ignored `local.properties` when missing.
- Expanded Android CI to cover `:app:assembleRelease` and `:app:lintRelease` with the explicit offline fallback used for local verification builds.
- Normalized remaining repo-level release/operator naming drift by renaming the Gradle root project and backend health/package metadata to `insight-terra`.
- Fixed onboarding/chat regressions uncovered by the release pass: the GPS location helper now satisfies lint's permission contract, the onboarding main-model dropdown uses compatible Material 3 APIs, and the chat status card compiles again.
- Fixed the Insight Package Store compiled-test script path and applied the Fastify security update in both Node services via `npm audit fix`, then re-ran local build/test/audit successfully.
- Re-ran `./gradlew test`, re-validated Android release assemble/lint through the bootstrap path, and produced a local installable debug-signed release APK with `./scripts/build-local-install-apk.sh`.
- Added `feature:settings` JVM coverage for diagnostics export and support-pack selection logic, and verified it with `:feature:settings:testDebugUnitTest`.
- Promoted Node security audit checks into the normal CI lanes and added a secret-gated live Android release verification job for environments that provide the real HTTPS Package Store endpoint.
- Added `scripts/clean-workspace.sh` plus repo docs/tracking updates so disposable build artifacts can be pruned from one repeatable command.
- Scrubbed the remaining legacy `Survival AI` branding and stale path examples from the older audit/tooling docs.
- Vendored `third_party/llama.cpp-b8565` so Android native LLM builds now have a repo-owned default source tree.
- Populated the curated Hugging Face Package Store entries with official upstream file sizes and SHA-256 values in both the shared manifest and the embedded Android fallback catalog.

## 2026-04-03

- Standardized the live product branding to `Insight Terra` across the Android app, onboarding, Home, Maps, settings, package-store UI copy, and the published package-store manifest.
- Added a repo-local portable Node 20.20.2 toolchain under `.tools/` so backend and package-store verification can run even when the WSL shell has no system `node` installed.
- Re-ran the full pre-release validation pass: Android build/lint/release, backend build/test/audit, and package-store build/test/audit all passed.
- Implemented split-ZIM catalog grouping, multipart Wikimedia download metadata, Android multipart staging, and install/remove support for split or zipped Knowledge Vault archives.
- Added package-store tests for multipart Wikipedia source parsing and re-verified Android plus Node build/test/audit after the split-ZIM changes.

## 2026-04-02

- Installed Node 20 via `nvm` in the WSL environment and verified both `backend/` and `Insight Package Store/` locally.
- Generated `package-lock.json` for both Node projects so `npm ci` now has a valid lockfile path.
- Fixed broken Node test scripts that pointed at non-matching compiled test globs.
- Added backend route compatibility aliases for the Android/unversioned contract alongside `/api/v1/...`.
- Expanded Node-side smoke tests and added a dedicated backend CI job.
- Added library unit tests and reader-side support for handing locally present split `.zim` segments to Kiwix.
- Audited the Android project and fixed compile issues in `feature/packs`.
- Fixed Android manifest/theme configuration issues and backup metadata.
- Added first-party unit tests in `core/common`.
- Added Wikipedia as a source option in the Package Store.
- Added Wikipedia `.zim` download flow from Wikimedia/Kiwix dumps.
- Verified structural `.zim` support and tightened package download handling.
- Added a Kiwix-based reader shell in `feature/library` for installed single-file `.zim` archives.
- Generated `References/GPTBRIDGE.txt` with the project mapping script.
- Added `References/gptbridgesummary.txt` containing only core project elements.
- Added this tracking directory to keep project state, roadmap, risks, and validation status current.
- Added SHA-256 package checksum plumbing and Android-side verification for Package Store downloads.
- Added GGUF header validation during model import/install.
- Added package-store Node setup files, CI/test scaffolding, Dependabot config, and developer workflow docs.
- Added offline contract, privacy, dependency, backend status, and module status docs.
- Implemented a real minimal backend service in `backend/` with health and versioned catalog routes.
- Removed the published placeholder package entry from the live Package Store manifest.

## Logging Guidance

Append new entries using this format:

- Date header in `YYYY-MM-DD`
- Flat bullets for substantive engineering changes
- Include only meaningful progress, regressions, or decisions

# Agent Module Wave 1 Design

## Scope

Wave 1 hardens the active Android agent path without broad rewrites. It focuses on deterministic prompt assembly, chat lifecycle recovery, settings that affect real runtime behavior, and package/model readiness checks. Real-device GGUF generation remains a documented validation item because this workspace has no provided device/model smoke-test workflow.

## Architecture

The agent remains centered on `feature:chat`, `core:data`, `core:llm`, `core:vision`, `feature:maps`, `feature:packs`, and `feature:settings`. Prompt construction moves behind a focused context-builder contract in `feature/chat` so source order and trimming are testable outside `ChatViewModel`. Runtime settings stay in `LlmRuntimeSettings` and DataStore, but missing generation controls are added only when they can reach the native bridge.

## Required Ordering

Prompt context is assembled in this order:

1. System persona
2. Safety/offline rules
3. Location context
4. Vision context
5. Plant ID context
6. Retrieved vault/library context
7. Chat history
8. User input

Missing sources are omitted, not replaced with fake text. Context trimming preserves persona and safety sections first, then keeps compact source blocks in priority order, then trims history before user input.

## Wave 1 Features

- Centralize context section ordering and add regression tests.
- Ensure `top_p` is a persisted runtime setting and is passed to the native bridge next to temperature and min-p.
- Keep stop/cancel and failed generation recovery intact while avoiding duplicate generation calls.
- Repair the pending Plant ID resume path so it uses the same location-aware context builder as normal sends.
- Make settings UI labels match behavior and persist all changed runtime values before returning.
- Update tracking docs with code-level validation limits and donor findings.

## Donor Feature Policy

PocketPal donor features are only ported when they fit Insight Terra's offline architecture. Wave 1 adopts the useful runtime-tuning concept of `top_p` and treats performance diagnostics as a later wave because Insight Terra already has model preflight and smoke-test surfaces.

## Validation

Run `./gradlew.bat clean`, `./gradlew.bat test`, `./gradlew.bat lint`, and `./gradlew.bat assembleDebug`. If a command stalls, stop it, record it in tracking docs, and continue with the next validation command.

## Non-Goals

- No branding or React Native code from PocketPal.
- No fake vision, plant, or GGUF success states.
- No new standalone feature surfaces outside the current Chat, Maps, Settings, Packs shell.

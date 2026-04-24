# Plant ID Integration Plan

## Audit Summary
- Current chat is a single-screen composer and thread in `feature/chat`, but messages are persisted as plain role/content strings only.
- Current vision support is a lightweight `VisionAnalyzer` abstraction in `core/vision` with a fake implementation. It is already injected into chat and can be extended instead of bypassed.
- Current onboarding already provisions optional offline capabilities, but only through Package Store packs. Plant ID must use the same onboarding philosophy while bypassing Package Store.
- Current app preferences can store feature readiness and selected shared models. They can be extended for Plant ID enablement and activation state.
- Current storage manager already owns app-managed directories and should remain the source of truth for downloaded plant assets.

## PlantRecog Findings
- `References/PlantRecog-2.0.0` does not ship a TFLite export.
- The reference server loads a TF.js Layers model from `server/tfjs-models/v0.3.5/model.json`.
- The model is Keras-origin and uses:
  - input shape `224 x 224 x 3`
  - resize to `224 x 224`
  - float normalization `(pixel - 127.5) / 127.5`
  - top-5 ranking over the `classes.json` mapping
- The reference app itself mainly proxies to the remote API, so the reusable implementation foundation is the server-side model assets, label map, and preprocessing semantics.
- Because only TF.js Layers assets are present, conversion must follow `TF.js Layers -> Keras -> TFLite`, with parity validation against the reference ranking path.

## Required Architecture
1. Persistence and asset state
   - Extend app preferences with Plant ID enablement and readiness state.
   - Add structured chat message metadata so Plant ID cards persist as first-class thread artifacts.
   - Add a local plant asset registry with version, checksum, install state, and timestamps.
2. Runtime and conversion
   - Add a reproducible Python conversion script under `tools/plant_id/`.
   - Generate app-consumable assets: `.tflite`, ordered labels, metadata manifest.
   - Add a TFLite runtime wrapper in `core/vision` and keep inference off the main thread.
3. Plant module
   - Add a cohesive plant recognition module around availability, asset management, inference, result normalization, and fusion with generic vision.
4. Chat orchestration and UI
   - Extend the chat composer with a Plant ID toggle in the existing tool row.
   - Insert Plant ID Cards directly into the chat thread.
   - Inject structured Plant ID data into session context before the LLM call.
5. Onboarding and first-use activation
   - Add Plant ID as an optional onboarding capability.
   - Add first-use activation/download flow from chat when assets are missing.
   - Use WorkManager for download/install so progress, retry, and resume are robust.
6. Verification
   - Add unit tests for Plant ID parsing, normalization, memory injection, toggle behavior, and activation state.
   - Re-run module tests plus full `test`, `lint`, `assembleDebug`, and `assembleRelease`.

## Implementation Order
1. Extend persistence models and preferences for structured chat artifacts and Plant ID state.
2. Add PlantRecog conversion tooling and app asset manifest format.
3. Add plant asset download/install manager and worker.
4. Add TFLite inference runtime and fusion/coordinator layer.
5. Wire chat toggle, Plant ID card rendering, and structured prompt/context injection.
6. Wire onboarding and deferred activation UX.
7. Add tests and run full verification.

## UX Decisions
- Plant ID stays in chat only. No new tab or detached workflow.
- The Plant ID toggle remains sticky until the user turns it off. This matches a tool-mode mental model and makes repeated scans in the same thread predictable.
- Plant results are always stored as structured card data plus a human-readable summary message so both the UI and the local agent can reuse them in follow-up turns.
- Low-confidence or safety-sensitive outputs must be uncertainty-aware by default.

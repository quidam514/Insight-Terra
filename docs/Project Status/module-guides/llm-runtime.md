# Module Guide: LLM Runtime

## Purpose

The LLM runtime loads local chat model packs and bridges Android/Kotlin code to the native llama.cpp runtime when available.

## Current Status

Partial. Build selection supports external, vendored, and unavailable native bridge paths, but real GGUF smoke verification is not current.

## Important Files

| Path | Purpose |
|---|---|
| `core/llm/build.gradle.kts` | Native build configuration |
| `core/llm/src/main/cpp/CMakeLists.txt` | llama.cpp source selection and fallback bridge |
| `core/llm/src/main/java/com/vasyl/survivalai/core/llm/NativeLlamaEngine.kt` | Kotlin native engine wrapper |
| `core/llm/src/main/java/com/vasyl/survivalai/core/llm/ModelSmokeTestService.kt` | Model smoke test service |
| `core/common/src/main/java/com/vasyl/survivalai/core/common/model` | Shared model metadata types |

## Public Interfaces

- Native engine calls exposed through `core:llm`.
- Model smoke test service used to validate selected model packs.
- App readiness gates that require a usable active chat model path.

## Internal Flow

1. Pack metadata and install state identify the active model file.
2. Readiness gates require a usable local model path.
3. `NativeLlamaEngine` calls JNI/native bridge functions.
4. CMake selects a llama.cpp source path or unavailable bridge.
5. Smoke tests validate whether a model can be loaded.

## Dependencies

### Internal Dependencies

`core:common`, `core:data`, app readiness code, and chat feature code.

### External Dependencies

CMake, Android NDK, llama.cpp source, JNI, Kotlin coroutines where used.

## Data and State

The runtime consumes installed model paths and does not own package catalog state. Model install state belongs to the data/package layer.

## Known Failure Modes

- Native bridge can compile in unavailable mode when llama.cpp source is not found.
- Real model loading can fail despite build success.
- Dirty LLM files must be inspected before edits.

## Safe Change Rules

The weak model MAY safely:

- Add tests around unavailable-runtime error messaging.
- Update docs for verified build paths.
- Add defensive checks that do not change public APIs.

## Forbidden Changes

The weak model must NOT:

- Change native bridge signatures without updating Kotlin callers and C++ implementation together.
- Remove unavailable-runtime handling.
- Claim GGUF runtime support without a real model smoke result.

## Verification Commands

```powershell
./gradlew :core:llm:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

## Related Documentation

- `15_INTEGRATION_READINESS.md`
- `06_BUILD_RUN_TEST_DEBUG.md`

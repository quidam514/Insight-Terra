# Integration Audit

## Scan Summary

Integration evidence was gathered from Gradle config, package manifests, Node service files, Android repositories, tests, and CI.

## External Services and Runtime Surfaces

| Surface | Evidence | Current Readiness |
|---|---|---|
| Release package-store endpoint | `RELEASE_PACK_STORE_BASE_URL` in CI and Gradle config | Needs live endpoint verification |
| Android signing | Release signing variables in Gradle and CI expectations | Needs secure CI/local configuration |
| Node package-store API | Fastify services and shared route module | Local tests support integrated status |
| MapLibre rendering | `feature/maps`, MapLibre dependency, app startup initialization | Partial because archive rendering is not end-to-end verified |
| llama.cpp native runtime | `core/llm` CMake and Gradle files | Partial because real GGUF smoke is not current |
| Mesh transport | Mesh feature and app startup service path | Partial because physical device verification is not recorded |
| ZIM vault content | Vault repository and package source metadata | Partial because full article extraction/search is not confirmed |

## Installed But Sensitive Dependencies

| Dependency Area | Why Sensitive |
|---|---|
| Native LLM / NDK | Build selection can silently move between real and unavailable bridge paths |
| MapLibre / offline archives | Unit tests do not prove device render behavior |
| Fastify package-store services | Route shape is consumed by Android clients |
| Room | Schema changes affect existing local data |

## Verification Needed First

1. Run targeted package-store tests in both Node roots.
2. Run `:feature:maps:testDebugUnitTest` after archive map edits.
3. Run a device smoke for model loading and package download.
4. Run release assembly with embedded package-store fallback disabled before release sign-off.

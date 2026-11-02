# Feature Inventory

## Core Features

| Feature | Status | Evidence | Main Files | Notes |
|---|---|---|---|---|
| Android single-activity shell | Implemented | `MainActivity.kt` routes and shell chrome | `app/src/main/java/.../MainActivity.kt` | Onboarding remains hard startup gate |
| Startup loading surface | Implemented | `shouldShowStartupLoading`, `StartupLoadingSurface` | `MainActivity.kt` | Preferences load first |
| Setup readiness calculation | Implemented | `MainViewModel` checks active agent path and render-ready maps | `MainActivity.kt` | Readiness is surfaced, not hard-blocking shell |
| Onboarding package provisioning | Implemented | WorkManager worker | `OnboardingViewModel.kt`, `OnboardingPackProvisionWorker.kt` | Recovery still needs hardening |
| Local chat sessions | Implemented | Chat repositories/tests | `feature/chat`, `core/data` | Large surface |
| Local LLM preflight/smoke | Implemented | `ModelPreflightService`, `ModelSmokeTestService` | `core/llm` | Real-device evidence missing |
| Native llama.cpp bridge | Partial | CMake real/unavailable bridge selection | `core/llm/src/main/cpp` | Device validation missing |
| Offline maps with MapLibre/style/overlays | Implemented | Maps runtime and tests | `feature/maps`, `core/data` | Archive rendering partial |
| Map imports/exports | Implemented | `MapsInterchangeRepository.kt`, tests | `feature/maps` | Error taxonomy incomplete |
| Insight Mesh messaging | Implemented | BLE/debug/Nostr modules and tests | `feature/meshchat` | Physical multi-device validation missing |
| Package Store and Packs UI | Implemented | `feature/packs`, `feature/settings/PackageStoreScreen.kt` | `feature/packs`, `feature/settings` | Long operations need durability |
| Knowledge Vault metadata/context | Partial | `VaultRepository`, tests | `core/data`, `feature/chat` | Article-level ZIM retrieval absent |
| Plant recognition/vision | Implemented | TFLite assets and services | `core/vision`, chat plant flow | Asset recovery needs hardening |
| Settings diagnostics | Implemented | Settings diagnostics logic/tests | `feature/settings` | Diagnostics archive/redaction can improve |

## Integration Features

| Feature | Status | Evidence | Main Files | Notes |
|---|---|---|---|---|
| Backend health routes | Implemented | `backend/src/routes/health.ts`, tests | `backend` | Both root and `/api/v1` |
| Shared package catalog routes | Implemented | `shared/package-store/service.mts` | `backend`, `Insight Package Store`, `shared` | Shared by both Node services |
| Package Store CORS/security headers | Implemented | service app builders and tests | `backend`, `Insight Package Store`, `shared/package-store/securityHeaders.mjs` | Deny-by-default CORS |
| Device capability endpoint | Implemented backend, unconfirmed Android use | `POST /device/capability`, Retrofit models | `shared/package-store`, `core/network` | Android currently uses local analyzer |
| Hugging Face model source | Partial | API client and package manifest URLs | `core/network`, `feature/packs` | Auth decision open |
| Wikimedia/Kiwix catalog | Implemented as package source | Source catalog code/tests | `shared/package-store`, `core/network` | Android installs package metadata; no article search |
| geoBoundaries overlays | Implemented | map overlay catalogs/tests | `shared/package-store`, `feature/maps` | Overlay, not full basemap |
| Archive-backed maps | Partial | Archive descriptors/readers/provider | `core/common`, `feature/maps` | Renderer/catalog wiring not confirmed |

## Administrative / Internal Features

| Feature | Status | Evidence | Main Files | Notes |
|---|---|---|---|---|
| CI | Implemented | `.github/workflows/ci.yml` | `.github/workflows/ci.yml` | Android, backend, package-store jobs |
| Dependabot | Implemented | `.github/dependabot.yml` | `.github/dependabot.yml` | Gradle and two npm packages |
| Release build guard | Implemented | `core/network/build.gradle.kts` | `core/network` | Requires HTTPS URL or explicit fallback for release packaging |
| Local release APK helper | Implemented | `scripts/build-local-install-apk.sh` | `scripts` | Debug-signed fallback only |
| Workspace cleanup | Implemented | `scripts/clean-workspace.sh` | `scripts` | Avoid source deletion |

## Partially Implemented Features

| Feature | Confirmed Implemented | Missing or Incomplete | Files Involved |
|---|---|---|---|
| Archive-backed maps | Common/runtime archive fields, tile readers, provider, tests | Manifest basemap entries, Android fallback parity, inspector/renderability consistency, `MapRenderCoordinator` registration | `core/common`, `core/data`, `feature/maps`, `shared/package-store`, `core/network` |
| ZIM knowledge retrieval | Split-ZIM validation and metadata wording | Article extraction, indexing, search/ranking, citations | `VaultRepository.kt`, `ZimArchiveValidator.kt`, chat RAG |
| Durable downloads | Onboarding worker path | Store/settings/maps long-operation persistence, retry/cancel across process death | `feature/onboarding`, `feature/packs`, `feature/maps`, `feature/settings` |
| Release readiness | Build scripts, release docs, CI fallback/live conditional job | Signed/live endpoint evidence, physical runtime/package/mesh smoke, traffic capture | `RELEASE.md`, CI, app instrumentation |

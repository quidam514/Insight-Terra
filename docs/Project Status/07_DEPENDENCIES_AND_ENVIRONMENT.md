# Dependencies and Environment

## Package Managers

| Area | Package Manager | Evidence |
|---|---|---|
| Android | Gradle wrapper | `gradlew`, `gradlew.bat`, `settings.gradle.kts` |
| Backend | npm | `backend/package-lock.json`, `backend/package.json` |
| Package Store | npm | `Insight Package Store/package-lock.json`, package scripts |

## Runtime Versions

| Runtime | Required / Used | Evidence |
|---|---|---|
| Java | 17 | `.github/workflows/ci.yml`, `BUILD.md` |
| Android compile SDK | 36 | Android Gradle files |
| Android min SDK | 26 | Android Gradle files |
| Node | 20 in CI | `.github/workflows/ci.yml` |
| CMake | 3.22.1 for `core/llm` | `core/llm/build.gradle.kts` |

## Key Android Dependencies

| Dependency | Version | Purpose | Evidence |
|---|---:|---|---|
| Kotlin | 2.1.20 | Android/Kotlin language | `gradle/libs.versions.toml` |
| Android Gradle Plugin | 8.10.0 | Android build | version catalog |
| Compose BOM | 2026.04.01 | UI | version catalog |
| Hilt | 2.58 | DI | version catalog |
| Room | 2.8.4 | Persistence | version catalog |
| WorkManager | 2.9.0 | Background work | version catalog |
| MapLibre | 13.0.1 | Maps | version catalog |
| Retrofit | 2.11.0 | HTTP client | version catalog |
| OkHttp | 4.12.0 | HTTP and map archive provider | version catalog, maps Gradle |
| TensorFlow Lite | 2.16.1 | Plant recognition | version catalog |
| Markwon | 4.6.2 | Chat Markdown rendering | version catalog |

## Node Dependencies

| Package | Version Range | Area | Evidence |
|---|---|---|---|
| Fastify | `^5.6.0` | Backend and Package Store | package.json files |
| `@fastify/cors` | `^10.0.1` | CORS | package.json files |
| zod | `^4.1.12` | Env/body validation | package.json files |
| dotenv | `^16.6.1` | Env loading | package.json files |
| TypeScript | `^5.9.3` | Build | package.json files |
| tsx | `^4.20.6` | Dev runtime/scripts | package.json files |

## Environment Variables

| Variable | Area | Purpose | Evidence |
|---|---|---|---|
| `HOST` | Node | Bind host | `.env.example`, env parsers |
| `PORT` | Node | Bind port | `.env.example`, env parsers |
| `PACKS_DIR` | Node | Local package asset directory | `.env.example`, env parsers |
| `PACK_STORE_PUBLIC_BASE_URL` | Node | Public download URL base, required in production | `.env.example`, env tests |
| `CORS_ALLOWED_ORIGINS` | Node | HTTP(S) origin allowlist | `.env.example`, tests |
| `OUTBOUND_HTTP_TIMEOUT_MS` | Node | External source timeout | `.env.example`, env parsers |
| `RELEASE_PACK_STORE_BASE_URL` | Android | Release package-store URL | `core/network/build.gradle.kts`, CI |
| `ALLOW_EMBEDDED_PACK_STORE_RELEASE_FALLBACK` | Android | Explicit local fallback release build | `core/network/build.gradle.kts` |
| `RELEASE_STORE_FILE` | Android signing | Release keystore path | `app/build.gradle.kts` |
| `RELEASE_STORE_PASSWORD` | Android signing | Keystore password | `app/build.gradle.kts` |
| `RELEASE_KEY_ALIAS` | Android signing | Signing key alias | `app/build.gradle.kts` |
| `RELEASE_KEY_PASSWORD` | Android signing | Signing key password | `app/build.gradle.kts` |
| `LLAMA_CPP_SOURCE_DIR` | Native runtime | Override llama.cpp source path | `core/llm/build.gradle.kts` |
| `SOURCE_VERIFY_TIMEOUT_MS` | Package Store | Source verifier timeout | `Insight Package Store/scripts/verifySources.ts` |
| `SOURCE_VERIFY_ATTEMPTS` | Package Store | Source verifier attempts | verifier script |
| `SOURCE_VERIFY_RETRY_DELAY_MS` | Package Store | Source verifier retry delay | verifier script |

## External Services

| Service | Use | Evidence | Risk |
|---|---|---|---|
| Hugging Face | Direct model and vision model downloads/search | `packManifest.mts`, `HuggingFaceApiService.kt` | Auth/rate limits |
| Wikimedia/Kiwix dumps | Knowledge vault ZIM catalog/downloads | `knowledgeVaultSourceCatalog.mts` | Schema/page drift |
| geoBoundaries | Generated map boundary overlays | `mapOverlayCatalog.mts` | External availability |
| Nostr relays | Mesh relay transport | `feature/meshchat/transport/nostr` | Field reliability/privacy |

## Local Sensitive Files

| File | Status | Rule |
|---|---|---|
| `local.properties` | Present locally, ignored | Do not document machine paths in public docs |
| `release.keystore` | Present locally, ignored | Do not use as production signing proof |

## Dependency Risks

| Risk | Evidence | Recommended Action |
|---|---|---|
| Dirty npm lockfiles | `git status --short` | Run Node build/tests before accepting lockfile changes |
| Native runtime provenance | vendored `third_party/llama.cpp-b8565` | Document update process before native source upgrades |
| External source drift | HF/Wikimedia/geoBoundaries clients | Keep mocked schema tests and fallback messages |

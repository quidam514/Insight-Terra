# Project Overview

## What This Project Is

Insight Terra is an offline-first Android field assistant. The app combines local LLM chat, package-managed model/map/knowledge assets, offline maps, mesh messaging, settings, onboarding, and optional Node services for catalog/package endpoints.

## What It Is Not

- It is not a cloud-only assistant. Core app workflows are designed to keep working offline.
- It is not release-ready yet. Real-device GGUF, package download, physical mesh, live release endpoint, and privacy traffic evidence remain open.
- It is not confirmed to support article-level ZIM search. Current verified behavior is package metadata awareness plus document excerpt RAG.
- It is not confirmed to support release-ready MBTiles/PMTiles rendering. Archive metadata/readers exist, but renderer integration and catalog publication are not confirmed.

## Current Development Phase

Feature-rich internal beta with active hardening. Evidence: broad feature modules and tests exist, while `ROADMAP.md`, `RELEASE.md`, and `docs/next_updates.md` still list release blockers.

## Technology Summary

| Layer | Technology | Version | Evidence |
|---|---|---:|---|
| Android build | Android Gradle Plugin | 8.10.0 | `gradle/libs.versions.toml` |
| Language | Kotlin | 2.1.20 | `gradle/libs.versions.toml` |
| UI | Jetpack Compose, Material 3 | Compose BOM 2026.04.01 | `gradle/libs.versions.toml`, `feature/*` |
| DI | Hilt | 2.58 | `gradle/libs.versions.toml`, module Gradle files |
| Persistence | Room, DataStore | Room 2.8.4, DataStore 1.1.1 | `core/data`, version catalog |
| Maps | MapLibre Android | 13.0.1 | `gradle/libs.versions.toml`, `feature/maps` |
| Local LLM | JNI bridge to llama.cpp | vendored source | `core/llm/src/main/cpp/CMakeLists.txt`, `third_party/llama.cpp-b8565` |
| Vision | TensorFlow Lite | 2.16.1 | `core/vision`, version catalog |
| Node services | Fastify, TypeScript | Fastify 5.6.0, TypeScript 5.9.3 | `backend/package.json`, `Insight Package Store/package.json` |
| CI | GitHub Actions | Ubuntu + Java 17 + Node 20 | `.github/workflows/ci.yml` |

## Key Concepts and Terminology

| Term | Definition |
|---|---|
| Pack | A local or remote content package for LLM, maps, or knowledge vault content. |
| Package Store | Fastify catalog/download service and Android UI for package discovery. |
| Embedded catalog | Android fallback package catalog used when `PACK_STORE_BASE_URL` is offline or unavailable. |
| Render-ready map pack | A map package whose descriptor is primary-map renderable. |
| Insight Mesh | Mesh messaging feature using BLE, debug local transport, and Nostr relay-aware transport. |
| Knowledge Vault | Local document/package context used by chat; ZIM article retrieval is not confirmed. |
| Setup readiness | App state requiring an active usable chat model and at least one render-ready map pack. |

## Repository Entry Point

| Operation | Command | Notes |
|---|---|---|
| Android build | `./gradlew :app:assembleDebug` | From `BUILD.md` and CI style |
| Android tests | `./gradlew test` | Root Gradle JVM test aggregation |
| Android lint/detekt | `./gradlew lint detekt` | CI and `BUILD.md` |
| Feature suite | `./gradlew testFeatureSuite` | Root Gradle task |
| Backend install | `cd backend && npm ci` | `backend/package.json` |
| Backend test | `cd backend && npm test` | `pretest` builds first |
| Package Store test | `cd "Insight Package Store" && npm test` | `pretest` builds first |
| Package source check | `cd "Insight Package Store" && npm run verify:sources` | Package Store script |

## Current First Task

Start with `../next_updates.md` TASK-001: reconcile the dirty working tree and record intent per dirty file.

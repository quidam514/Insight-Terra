# Roadmap

Last updated: 2026-04-22

## Priority Order

### 1. Validate Insight Mesh On Physical Devices

Goal:
- Prove the new BLE-first IM tab works between real Android devices under field-like conditions.

Success criteria:
- Discover two devices over BLE with the IM screens open.
- Exchange messages both directions and confirm ACK-driven delivery.
- Confirm queued messages flush after a peer returns to range.
- Confirm permission denial, Bluetooth disable, and foreground/background recovery states match the UI contract.

### 2. Validate Local LLM Runtime On Device

Goal:
- Confirm the vendored `llama.cpp` runtime produces successful GGUF generation on real Android hardware.

Success criteria:
- Load a known-good local model.
- Generate a real response from the shipped chat flow.
- Confirm runtime errors surface cleanly as explicit error states.

### 3. Validate Knowledge Vault Retrieval On Device

Goal:
- Confirm `.zim`-backed knowledge ingestion and retrieval work through the intended agent-only flow.

Success criteria:
- Import a knowledge-vault package on device.
- Verify it is processed into retrievable content.
- Ask the agent a grounded question and confirm retrieval-backed output.

### 4. Expand Regression Coverage Across The Shipped Shell

Goal:
- Move beyond assemble-only confidence for the active product surface.

Success criteria:
- Add chat lifecycle and send-failure regression coverage.
- Add maps lifecycle and chat-handoff regression coverage.
- Add settings state-aggregation coverage for agent, package, and vault management.

### 5. Harden Package Provisioning

Goal:
- Prove package ingestion and storage behavior beyond static integration.

Success criteria:
- Verify install, cleanup, and failure handling for shipped package flows.
- Re-run backend/package-store verification after Android-shell stabilization changes.

### 6. Dependency Upgrade Pass

Goal:
- Reduce tooling and library drift without destabilizing the app.

Success criteria:
- Review versions in `gradle/libs.versions.toml`.
- Upgrade in controlled batches.
- Re-run build verification after each batch.

## Deferred / Secondary

- Additional UX polish after behavior is fully backed and validated.
- Broader release-process documentation in `docs/release/`.
- Optional backend expansion beyond the minimum package/catalog responsibilities.

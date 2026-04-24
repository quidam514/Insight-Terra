# Risks And Gaps

Last updated: 2026-04-17

## High Priority

### Local LLM Device Validation Gap

Risk:
- The repo vendors `third_party/llama.cpp-b8565`, and the Android app assembles successfully, but no real-device GGUF generation pass is recorded from this workspace.

Impact:
- Compile success does not guarantee that JNI loading, ABI compatibility, model loading, or runtime generation work correctly on target devices.

Mitigation:
- Run a device-backed GGUF smoke pass with at least one known-good local model.
- Keep chat/model diagnostics explicit so runtime failures surface as `Error` rather than a false-ready state.

### Knowledge Vault Device Validation Gap

Risk:
- Knowledge Vault is now positioned as agent-fed retrieval infrastructure rather than a standalone UI, but a real-device validation pass for `.zim` ingestion and chat retrieval is not recorded here.

Impact:
- The intended agent-only vault contract can still fail on device due to storage, import, indexing, or retrieval handoff behavior.

Mitigation:
- Run a device-backed `.zim` import and retrieval pass through the chat flow.
- Validate both successful retrieval and missing-prerequisite error states.

### Limited Regression Coverage

Risk:
- Current confidence still leans heavily on assembly and a bounded set of targeted JVM tests.

Impact:
- Regressions in chat orchestration, map handoff, package flows, or settings aggregation can land undetected.

Mitigation:
- Expand coverage around the shipped shell first: chat, maps, settings, and package install state.

## Medium Priority

### Package Catalog Integrity Coverage Is Still Incomplete

Risk:
- SHA-256 verification support exists, but catalog quality still depends on the integrity metadata exposed by authored manifests and upstream sources.

Impact:
- Integrity enforcement is only as strong as the checksum coverage available for installable assets.

Mitigation:
- Continue enriching authored manifests and repo-served assets with checksum data.
- Prefer sources that publish stable hash metadata for installable packages.

### Limited Node-Side Integration Coverage

Risk:
- `backend/` and `Insight Package Store/` remain important to package and catalog flows, but this pass did not rerun end-to-end Node verification.

Impact:
- Service-side regressions can still exist even when the Android shell assembles successfully.

Mitigation:
- Re-run backend and package-store build/test verification after Android-shell stabilization changes settle.

### Dependency Drift

Risk:
- Gradle, plugin, and library versions will continue to age if they are not upgraded deliberately.

Impact:
- Security, tooling compatibility, and maintenance cost can worsen over time.

Mitigation:
- Plan a dedicated upgrade pass with build verification after each change set.

### Release Credential Provisioning

Risk:
- The repo can assemble debug artifacts locally, but production release verification still depends on external signing and endpoint configuration.

Impact:
- Distribution-ready release confidence remains below the bar for a real deployment.

Mitigation:
- Provide release signing inputs and live endpoint configuration in the release environment.

## Low Priority

### Generated Artifact Noise

Risk:
- Large generated outputs can still obscure source auditing and produce misleading incremental build failures after workspace moves.

Impact:
- Audits become slower and verification failures become harder to attribute.

Mitigation:
- Clean disposable outputs before broad verification passes and treat generated artifacts as non-source.

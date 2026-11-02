# Module Guide: Package Store

## Purpose

The package-store code serves pack catalog metadata, source options, download URLs, generated overlays, and device capability reporting for Android clients and local development.

## Current Status

Integrated for local Node tests. Release readiness is partial until a live HTTPS endpoint and device download smoke are verified.

## Important Files

| Path | Purpose |
|---|---|
| `shared/package-store/service.mts` | Shared Fastify route registration |
| `shared/package-store/catalog/packManifest.mts` | Pack manifest definitions |
| `backend/src/index.mts` | Versioned backend service entry |
| `Insight Package Store/src/index.mts` | Unversioned package-store service entry |
| `backend/test` | Backend route and contract tests |
| `Insight Package Store/test` | Package-store route and catalog tests |

## Public Interfaces

- `GET /packs`
- `GET /catalog/summary`
- `GET /map-sources/:packId/options`
- `GET /knowledge-vault-sources/:packId/options`
- `POST /packs/download-url`
- `GET /downloads/:packId`
- `GET /generated-map-overlays/:optionId`
- `POST /device/capability`

## Internal Flow

1. Service entry files configure Fastify.
2. Shared route registration exposes the catalog and download behavior.
3. Manifest helpers define pack metadata and source options.
4. Tests assert parity between backend and package-store behavior.

## Dependencies

### Internal Dependencies

`shared/package-store` is imported by both Node service entry points and by tests.

### External Dependencies

Fastify, TypeScript, Node 20, and npm lock files in each Node package.

## Data and State

Node services read static pack metadata and serve download paths. They do not own Android local install state.

## Known Failure Modes

- Backend and package-store routes can drift if shared registration is bypassed.
- Release Android builds can fail without a secure `RELEASE_PACK_STORE_BASE_URL`.
- Download URLs can be valid locally but unverified on real devices.

## Safe Change Rules

The weak model MAY safely:

- Add route tests that use the shared service.
- Update manifest metadata when the referenced asset exists.
- Tighten response validation without changing client-facing field names.

## Forbidden Changes

The weak model must NOT:

- Change route names without Android caller audit.
- Add catalog entries for missing pack files.
- Treat local Node tests as release endpoint verification.

## Verification Commands

```powershell
Set-Location backend; npm test
Set-Location "Insight Package Store"; npm test
```

## Related Documentation

- `07_DEPENDENCIES_AND_ENVIRONMENT.md`
- `15_INTEGRATION_READINESS.md`

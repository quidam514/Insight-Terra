# Backend Guide

Status date: 2026-05-14. This file describes the current Node service contract from `backend/package.json`, `Insight Package Store/package.json`, and `shared/package-store/service.mts`. For execution planning, also read `docs/next_updates.md` and `docs/Project Status/07_DEPENDENCIES_AND_ENVIRONMENT.md`.

## Services

Insight Terra uses two Node services:

1. `backend/` (`insight-terra-backend`)
2. `Insight Package Store/` (`insight-package-store`)

Both services share catalog and route behavior from `shared/package-store/`.

## Shared Package API Surface

The shared route contract (implemented in `shared/package-store/service.mts`) provides:

- `GET /packs`
- `GET /catalog/summary`
- `GET /map-sources/:packId/options`
- `GET /knowledge-vault-sources/:packId/options`
- `POST /packs/download-url`
- `GET /downloads/:packId`
- `GET /generated-map-overlays/:optionId`
- `POST /device/capability`

`POST /device/capability` validates the posted hardware profile and returns a
small compatibility assessment:

```json
{
  "accepted": true,
  "hardwareTier": "field",
  "abi": "arm64-v8a",
  "compatiblePackIds": ["agent-insight-survival-companion-q4"],
  "recommendedPackIds": ["agent-insight-survival-companion-q4"],
  "catalogPackCount": 6
}
```

Backend route prefixes:

- unversioned paths
- `/api/v1` prefixed paths

Package Store route prefixes:

- unversioned paths only

Health routes in `backend/`:

- `GET /health`
- `GET /api/v1/health`

## Error Contract

Both services normalize errors to JSON:

```json
{
  "error": {
    "code": "invalid_request",
    "message": "..."
  }
}
```

Expected status classes:

- `400` invalid request
- `404` not found
- `409` unsupported operation
- `429` mutation rate limit exceeded
- `502` upstream unavailable

## Runtime Configuration

Common env vars:

- `NODE_ENV` (`development`, `test`, `production`)
- `HOST` (default `0.0.0.0`)
- `PORT` (default `8080`)
- `PACKS_DIR` (optional local package root)
- `PACK_STORE_PUBLIC_BASE_URL` (required in production)
- `CORS_ALLOWED_ORIGINS` (optional comma-separated HTTP(S) origin allowlist)
- `OUTBOUND_HTTP_TIMEOUT_MS` (default `15000`)

`PACK_STORE_PUBLIC_BASE_URL` is normalized as a base URL without credentials,
query strings, or fragments. `CORS_ALLOWED_ORIGINS` entries must be bare
HTTP(S) origins.

## Runtime Hardening

- CORS is deny-by-default and allowlist-only.
- API responses include `X-Content-Type-Options`, `Referrer-Policy`, and
  `X-Frame-Options` security headers.
- Mutation-style package routes apply a lightweight per-process cooldown limit.
- External catalog fetches use bounded timeouts and retry transient upstream
  failures once before returning normalized `502` errors.
- Generated map overlays are written through per-file in-flight guards and
  unique temporary files to avoid duplicate concurrent writes.
- Path traversal for local package assets is rejected by shared path-safety helpers.

## Local Development

Backend:

```bash
cd backend
npm ci
npm run build
npm test
npm run dev
```

Package Store:

```bash
cd "Insight Package Store"
npm ci
npm run build
npm test
npm run verify:sources
npm run start:dev
```

## Data And Catalog Source Of Truth

- Manifest and catalog metadata: `shared/package-store/catalog/packManifest.mts`
- Knowledge vault catalog resolution: `shared/package-store/catalog/knowledgeVaultSourceCatalog.mts`
- Map source option resolution and overlays: `shared/package-store/catalog/mapSourceCatalog.mts` and `shared/package-store/catalog/mapOverlayCatalog.mts`

## Current Known Gaps

- Production deployment is not represented by a checked-in deployment manifest.
- `PACK_STORE_PUBLIC_BASE_URL` is required in production, but the final live URL is environment-scoped and not stored in the repo.
- The shared package manifest currently exposes the boundary-overlay map catalog but does not publish the planned `maps-basemap-ontario-*` direct basemap packages.

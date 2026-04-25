# Backend Guide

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
- `502` upstream unavailable

## Runtime Configuration

Common env vars:

- `NODE_ENV` (`development`, `test`, `production`)
- `HOST` (default `0.0.0.0`)
- `PORT` (default `8080`)
- `PACKS_DIR` (optional local package root)
- `PACK_STORE_PUBLIC_BASE_URL` (required in production)
- `CORS_ALLOWED_ORIGINS` (optional comma-separated allowlist)
- `OUTBOUND_HTTP_TIMEOUT_MS` (default `15000`)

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

# Backend

This directory now contains the minimal real backend surface for the project.

## Implemented API

- `GET /health`
- `GET /api/v1/health`
- `GET /api/v1/packs`
- `POST /api/v1/packs/download-url`
- `GET /api/v1/map-sources/:packId/options`
- `GET /api/v1/knowledge-vault-sources/:packId/options`
- `GET /api/v1/downloads/:packId`
- `POST /api/v1/device/capability`
- `GET /api/v1/catalog/summary`

## Development

```bash
cd backend
npm ci
npm run build
npm test
npm run dev
```

## Runtime Configuration

- `NODE_ENV`
  - set to `production` in deployed environments
- `PACK_STORE_PUBLIC_BASE_URL`
  - required when `NODE_ENV=production`
  - used to generate download and overlay URLs that clients can actually reach
- `CORS_ALLOWED_ORIGINS`
  - optional comma-separated browser origin allowlist
  - when unset, browser CORS is closed by default
- `OUTBOUND_HTTP_TIMEOUT_MS`
  - optional positive integer timeout for upstream catalog and overlay fetches
  - defaults to `15000`

## API Behavior

- Invalid request payloads now return `400` with a stable JSON error object.
- Unsupported direct-download requests now return `409` instead of a misleading empty success payload.
- Upstream catalog or overlay failures return `502` with a safe backend-controlled message.

## Notes

- The backend reuses the project package/catalog definitions rather than inventing a second manifest.
- The backend now exposes both versioned (`/api/v1/...`) and Android-compatible unversioned catalog routes (`/packs`, `/map-sources/...`, `/knowledge-vault-sources/...`, `/downloads/...`, `/device/capability`).
- Large binary package hosting is still expected to come from `packages/` in local development or from object storage in deployment.

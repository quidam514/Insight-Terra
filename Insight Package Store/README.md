# Insight Package Store

Fastify service for package catalog and download route handling.

## Quick Start

```bash
cd "Insight Package Store"
npm ci
npm run build
npm test
npm run verify:sources
npm run start:dev
```

## Directory Purpose

- `src/` - service runtime entrypoint
- `packages/` - optional local direct-download assets and generated overlays
- `../shared/package-store/` - shared catalog and HTTP contract (source of truth)

## Runtime Notes

- `PACK_STORE_PUBLIC_BASE_URL` is required in production.
- CORS is deny-by-default unless valid HTTP(S) origins are allowlisted.
- Error responses are normalized JSON.
- Package route mutations are rate-limited, API security headers are applied,
  and generated map-overlay writes are guarded against concurrent duplicate work.

See `BACKEND.md` at repository root for full API and runtime details.

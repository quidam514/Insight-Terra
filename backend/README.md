# Insight Terra Backend

Fastify backend service used for health, package, and catalog support APIs.

## Quick Start

```bash
cd backend
npm ci
npm run build
npm test
npm run dev
```

## API Surface

- `GET /health`
- `GET /api/v1/health`
- shared package routes from `shared/package-store/service.mts` on both:
  - unversioned paths
  - `/api/v1` prefixed paths

## Runtime Notes

- `PACK_STORE_PUBLIC_BASE_URL` is required in production.
- CORS is closed by default unless `CORS_ALLOWED_ORIGINS` is set.
- Request/response semantics use normalized JSON errors (`400`, `404`, `409`, `502`).

See `BACKEND.md` at repository root for the full contract.

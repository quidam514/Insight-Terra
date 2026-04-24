# Insight Terra Package Store

This folder is the repo root for the remote store, kept separate from the Android app so package catalog, hosting, and delivery workflows do not get mixed into the main client code.

## Structure

- `../shared/package-store/catalog/`
  Shared store manifest entries and metadata used by both Node services.
- `src/`
  Fastify service that publishes the manifest and resolves download URLs.
- `packages/`
  Optional local-development asset files for direct-download packages.
- `Dockerfile`, `docker-compose.yml`
  Local container runtime for the store service.

## Hosting model

Use two delivery patterns:

1. `direct_download`
   Real downloadable assets such as GGUF or ZIM files. These can be served either:
   - from `packages/` during local development
   - from free or low-cost object storage / static hosting via `sourceUrl`

2. `external_catalog`
   Official upstream sources that should open externally instead of pretending to be a local package file. This is how map sources like Geofabrik, BBBike, and the OSM planet dump are represented.

## Free cloud storage guidance

For actual downloadable store assets, prefer stable static hosting over Google Drive:

- Cloudflare R2 + public bucket/CDN
- Backblaze B2
- GitHub Releases for very small prototype distribution

Keep the manifest here in git, but host large binaries externally and point `sourceUrl` at the final file.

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

- Invalid request payloads return `400` with a stable JSON error object.
- Browser CORS is deny-by-default unless origins are explicitly allowlisted.
- Upstream catalog or overlay failures return `502` with a backend-controlled message.

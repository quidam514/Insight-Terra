# Backend Hardening Design

## Scope

This design covers the Node backend rooted in `backend/` and the shared route implementation in `shared/package-store/`. The Android-side repositories and local persistence flows are intentionally out of scope for this first wave unless the Node contract changes require a consumer update.

The active backend boundary is:

- `backend/src/app.ts` bootstrap and plugin registration
- `backend/src/config/env.ts` runtime configuration
- `backend/src/plugins/*` cross-cutting HTTP behavior
- `backend/src/routes/*` route registration
- `shared/package-store/service.mts` shared request handling and contract logic
- `shared/package-store/catalog/*` external catalog and overlay fetch helpers
- `backend/tests/*` regression coverage
- `backend/Dockerfile` production runtime packaging

## Problems Confirmed In Current Code

- Invalid request payloads throw generic `Error` objects, which Fastify surfaces as internal server failures instead of client-facing `4xx` responses.
- The backend enables `CORS origin: true`, which reflects arbitrary browser origins and is not acceptable as a production default for this service.
- Production URL generation can silently fall back to `http://localhost:<port>` when `PACK_STORE_PUBLIC_BASE_URL` is unset, which is unsafe for deployed environments.
- External upstream fetches for Wikipedia catalog and generated map overlays do not enforce a timeout policy, so requests can hang indefinitely.
- External-provider failures are not normalized into a stable API error contract.
- The runtime Docker image currently includes the build toolchain and runs as root.
- The `POST /packs/download-url` contract returns a synthetic success payload for packages that are not directly downloadable, which is misleading and should become an explicit error.

## Design

### 1. Runtime Policy

Add explicit backend runtime policy to env parsing:

- `NODE_ENV`
- `PACK_STORE_PUBLIC_BASE_URL`
- `CORS_ALLOWED_ORIGINS`
- `OUTBOUND_HTTP_TIMEOUT_MS`

Production mode will require an explicit public base URL. CORS will default closed unless an allowlist is configured. Outbound fetch timeout will default to a bounded value suitable for remote catalogs.

### 2. Error Contract

Introduce a backend error model with:

- explicit HTTP status
- stable machine-readable error code
- safe public message

All route validation errors, unsupported delivery-mode requests, missing resources, and upstream failures will resolve through one error handler so callers receive predictable JSON instead of framework-specific 500 payloads.

Target response shape:

```json
{
  "error": {
    "code": "invalid_request",
    "message": "Request field packId must be a non-empty string."
  }
}
```

### 3. Route Hardening

Keep the existing route surface, but tighten semantics:

- invalid request body or params -> `400`
- missing pack or option -> `404`
- unsupported delivery mode for `/packs/download-url` -> `409`
- upstream catalog or overlay failure -> `502`

This preserves endpoint names while making behavior truthful.

### 4. External Fetch Hardening

Route all external HTTP access through bounded fetch helpers that:

- apply timeout and abort
- send a stable `accept` header
- surface upstream failures as backend-controlled errors

The same policy will cover map overlay generation and knowledge-vault catalog hydration.

### 5. Deployment Hardening

Replace the single-stage Docker build with a multi-stage image that:

- compiles in a builder stage
- installs only production dependencies in the runtime stage
- runs as a non-root user

## Verification

The wave will be considered complete when:

- backend tests cover the new `4xx`/`5xx` behavior
- env parsing tests cover production guards and CORS parsing
- the backend test suite passes end-to-end
- the backend TypeScript build passes
- the Dockerfile still builds structurally under the updated file layout

## Non-Goals

- widening into Android-side persistence and installer logic in this wave
- redesigning the package manifest model beyond the route semantics needed for correctness
- adding new product endpoints

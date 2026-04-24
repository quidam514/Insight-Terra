# Backend Hardening Wave 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Harden the Node backend so invalid input, upstream failures, CORS, runtime config, and Docker packaging behave safely in production.

**Architecture:** Keep the current backend entrypoints and route surface, but add a strict runtime policy, a centralized API error contract, bounded outbound fetch helpers, and a hardened runtime container. The shared package-store route layer remains canonical.

**Tech Stack:** TypeScript, Fastify, Zod, Node 20 fetch, node:test, Docker

---

### Task 1: Lock Runtime Policy

**Files:**
- Modify: `backend/src/config/env.ts`
- Test: `backend/tests/env.test.ts`

- [ ] **Step 1: Write failing env tests**

```typescript
test("loadBackendEnv requires PACK_STORE_PUBLIC_BASE_URL in production", () => {
    assert.throws(
        () => loadBackendEnv({ NODE_ENV: "production" }, { cwd: "/workspace" }),
        /PACK_STORE_PUBLIC_BASE_URL/,
    );
});

test("loadBackendEnv parses comma-separated CORS origins", () => {
    const env = loadBackendEnv({
        CORS_ALLOWED_ORIGINS: "https://example.com, https://ops.example.com ",
    }, { cwd: "/workspace" });

    assert.deepEqual(env.corsAllowedOrigins, [
        "https://example.com",
        "https://ops.example.com",
    ]);
});
```

- [ ] **Step 2: Run the env test file and verify it fails**

Run: `node --test dist/backend/tests/env.test.js`
Expected: FAIL because the new runtime policy does not exist yet.

- [ ] **Step 3: Implement strict env parsing**

```typescript
const envSchema = z.object({
    NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
    CORS_ALLOWED_ORIGINS: z.string().trim().optional(),
    OUTBOUND_HTTP_TIMEOUT_MS: z.coerce.number().int().positive().default(15_000),
});
```

- [ ] **Step 4: Re-run backend tests**

Run: `npm test`
Expected: env tests pass and existing backend tests remain green.

### Task 2: Add Stable HTTP Error Handling

**Files:**
- Create: `backend/src/http/errors.ts`
- Create: `backend/src/plugins/errors.ts`
- Modify: `backend/src/app.ts`
- Modify: `shared/package-store/service.mts`
- Test: `backend/tests/server.test.ts`

- [ ] **Step 1: Write failing route-contract tests**

```typescript
test("POST /device/capability returns 400 for invalid payloads", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/device/capability",
        payload: { ramGb: 0, storageGb: 8, abi: "" },
    });

    assert.equal(response.statusCode, 400);
});

test("POST /packs/download-url returns 409 for external catalog packs", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/packs/download-url",
        payload: { packId: "vault-wikipedia-catalog" },
    });

    assert.equal(response.statusCode, 409);
});
```

- [ ] **Step 2: Run the focused server tests and verify they fail**

Run: `npm test`
Expected: FAIL because the service currently returns generic `500` or misleading `200` responses.

- [ ] **Step 3: Implement backend error classes and a Fastify error handler**

```typescript
export class BackendHttpError extends Error {
    constructor(
        readonly statusCode: number,
        readonly code: string,
        message: string,
    ) {
        super(message);
    }
}
```

- [ ] **Step 4: Replace generic thrown errors in shared route parsing with typed request errors**

```typescript
throw new BackendHttpError(400, "invalid_request", "Request field packId must be a non-empty string.");
```

- [ ] **Step 5: Re-run backend tests**

Run: `npm test`
Expected: error-shape and status-code tests pass with no regressions.

### Task 3: Bound External Fetches And Upstream Failure Mapping

**Files:**
- Create: `backend/src/http/fetch.ts`
- Modify: `backend/src/app.ts`
- Modify: `shared/package-store/service.mts`
- Modify: `shared/package-store/catalog/knowledgeVaultSourceCatalog.mts`
- Test: `backend/tests/server.test.ts`

- [ ] **Step 1: Write failing upstream-failure tests**

```typescript
test("GET /knowledge-vault-sources/vault-wikipedia-catalog/options returns 502 when the upstream catalog fails", async () => {
    const failingFetch: typeof fetch = async () => new Response("down", { status: 503 });
    const { app } = buildBackendApp(process.env, { fetchImpl: failingFetch });

    const response = await app.inject({
        method: "GET",
        url: "/knowledge-vault-sources/vault-wikipedia-catalog/options",
    });

    assert.equal(response.statusCode, 502);
});
```

- [ ] **Step 2: Run the test suite and verify the new test fails**

Run: `npm test`
Expected: FAIL because knowledge-vault fetches do not use the injectable fetch path or stable error mapping yet.

- [ ] **Step 3: Route external fetches through bounded helpers**

```typescript
const controller = AbortSignal.timeout(timeoutMs);
const response = await fetchImpl(url, {
    signal: controller,
    headers: { accept: "application/json, application/geo+json" },
});
```

- [ ] **Step 4: Re-run backend tests**

Run: `npm test`
Expected: upstream error tests pass and existing overlay tests remain green.

### Task 4: Harden CORS And Runtime Packaging

**Files:**
- Modify: `backend/src/plugins/cors.ts`
- Modify: `backend/Dockerfile`
- Modify: `backend/README.md`
- Test: `backend/tests/server.test.ts`

- [ ] **Step 1: Write failing CORS tests**

```typescript
test("CORS is closed by default", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "OPTIONS",
        url: "/packs",
        headers: {
            origin: "https://example.com",
            "access-control-request-method": "GET",
        },
    });

    assert.equal(response.headers["access-control-allow-origin"], undefined);
});
```

- [ ] **Step 2: Run the suite and confirm the test fails**

Run: `npm test`
Expected: FAIL because the backend currently reflects arbitrary origins.

- [ ] **Step 3: Implement allowlist-based CORS and a non-root multi-stage image**

```dockerfile
FROM node:20-alpine AS builder
...
FROM node:20-alpine AS runtime
USER node
CMD ["node", "dist/backend/src/server.js"]
```

- [ ] **Step 4: Run backend verification**

Run: `npm test`
Expected: all backend tests pass under the hardened CORS policy.

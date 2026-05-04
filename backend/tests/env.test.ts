import test from "node:test";
import assert from "node:assert/strict";
import path from "node:path";
import { loadBackendEnv } from "../src/config/env.js";

test("loadBackendEnv resolves packs directory from backend working directory", () => {
    const env = loadBackendEnv({}, {
        cwd: "/workspace/backend",
    });

    assert.equal(env.packsDirectory, path.resolve("/workspace/backend", "../Insight Package Store/packages"));
});

test("loadBackendEnv resolves packs directory from repository root working directory", () => {
    const env = loadBackendEnv({}, {
        cwd: "/workspace",
    });

    assert.equal(env.packsDirectory, path.resolve("/workspace", "Insight Package Store/packages"));
});

test("loadBackendEnv requires PACK_STORE_PUBLIC_BASE_URL in production", () => {
    assert.throws(
        () => loadBackendEnv({
            NODE_ENV: "production",
        }, {
            cwd: "/workspace",
        }),
        /PACK_STORE_PUBLIC_BASE_URL/,
    );
});

test("loadBackendEnv parses comma-separated CORS origins", () => {
    const env = loadBackendEnv({
        CORS_ALLOWED_ORIGINS: "https://example.com, https://ops.example.com ",
    }, {
        cwd: "/workspace",
    });

    assert.deepEqual(env.corsAllowedOrigins, [
        "https://example.com",
        "https://ops.example.com",
    ]);
});

test("loadBackendEnv rejects malformed CORS origins", () => {
    assert.throws(
        () => loadBackendEnv({
            CORS_ALLOWED_ORIGINS: "https://example.com/path",
        }, {
            cwd: "/workspace",
        }),
        /bare HTTP\(S\) origins/,
    );
});

test("loadBackendEnv normalizes public base URLs", () => {
    const env = loadBackendEnv({
        PACK_STORE_PUBLIC_BASE_URL: "https://packages.example.com/store/",
    }, {
        cwd: "/workspace",
    });

    assert.equal(env.publicBaseUrl, "https://packages.example.com/store");
});

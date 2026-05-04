import test from "node:test";
import assert from "node:assert/strict";
import path from "node:path";
import { loadPackageStoreEnv } from "../src/runtime.js";

test("loadPackageStoreEnv resolves packs directory from package-store working directory", () => {
    const env = loadPackageStoreEnv({}, process.cwd());

    assert.equal(env.packsDirectory, path.resolve(process.cwd(), "packages"));
});

test("loadPackageStoreEnv resolves packs directory from repository root working directory", () => {
    const repoRoot = path.resolve(process.cwd(), "..");
    const env = loadPackageStoreEnv({}, repoRoot);

    assert.equal(env.packsDirectory, path.resolve(repoRoot, "Insight Package Store", "packages"));
});

test("loadPackageStoreEnv requires PACK_STORE_PUBLIC_BASE_URL in production", () => {
    assert.throws(
        () => loadPackageStoreEnv({ NODE_ENV: "production" }, process.cwd()),
        /PACK_STORE_PUBLIC_BASE_URL is required when NODE_ENV=production\./,
    );
});

test("loadPackageStoreEnv parses comma-separated CORS origins", () => {
    const env = loadPackageStoreEnv({
        CORS_ALLOWED_ORIGINS: "https://example.com, https://ops.example.com ",
    }, process.cwd());

    assert.deepEqual(env.corsAllowedOrigins, [
        "https://example.com",
        "https://ops.example.com",
    ]);
});

test("loadPackageStoreEnv rejects malformed CORS origins", () => {
    assert.throws(
        () => loadPackageStoreEnv({
            CORS_ALLOWED_ORIGINS: "https://example.com/path",
        }, process.cwd()),
        /bare HTTP\(S\) origins/,
    );
});

test("loadPackageStoreEnv normalizes public base URLs", () => {
    const env = loadPackageStoreEnv({
        PACK_STORE_PUBLIC_BASE_URL: "https://packages.example.com/store/",
    }, process.cwd());

    assert.equal(env.publicBaseUrl, "https://packages.example.com/store");
});

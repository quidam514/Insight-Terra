import test from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, rm } from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { buildBackendApp } from "../src/app.js";
import { packManifest } from "../../shared/package-store/catalog/packManifest.mjs";

test("GET /health returns backend status", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "GET",
        url: "/health",
    });

    assert.equal(response.statusCode, 200);
    assert.equal(response.headers["x-content-type-options"], "nosniff");
    assert.equal(response.headers["referrer-policy"], "no-referrer");
    assert.deepEqual(response.json(), {
        status: "ok",
        service: "insight-terra-backend",
        apiVersion: "v1",
    });
    await app.close();
});

test("GET /api/v1/health matches the unversioned health payload", async () => {
    const { app } = buildBackendApp();
    const unversioned = await app.inject({
        method: "GET",
        url: "/health",
    });
    const versioned = await app.inject({
        method: "GET",
        url: "/api/v1/health",
    });

    assert.equal(versioned.statusCode, 200);
    assert.deepEqual(versioned.json(), unversioned.json());
    await app.close();
});

test("GET /api/v1/packs returns catalog entries", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "GET",
        url: "/api/v1/packs",
    });

    assert.equal(response.statusCode, 200);
    assert.ok(Array.isArray(response.json()));
    await app.close();
});

test("GET /packs returns catalog entries for Android-compatible routes", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "GET",
        url: "/packs",
    });

    assert.equal(response.statusCode, 200);
    assert.deepEqual(response.json(), packManifest);
    await app.close();
});

test("GET /api/v1/packs preserves upstream direct downloads without local checksum enrichment", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);

    const temporaryDirectory = await mkdtemp(path.join(os.tmpdir(), "backend-pack-manifest-"));

    const { app } = buildBackendApp({
        HOST: "127.0.0.1",
        PORT: "9090",
        PACKS_DIR: temporaryDirectory,
    });

    try {
        const response = await app.inject({
            method: "GET",
            url: "/api/v1/packs",
        });

        assert.equal(response.statusCode, 200);
        const manifest = response.json() as Array<{ id: string; sha256?: string }>;
        const enrichedPack = manifest.find((pack) => pack.id === directPack.id);
        assert.ok(enrichedPack);
        assert.equal(enrichedPack.sha256, directPack.sha256);
    } finally {
        await app.close();
        await rm(temporaryDirectory, { recursive: true, force: true });
    }
});

test("POST /packs/download-url returns 409 for external catalogs", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/packs/download-url",
        payload: { packId: "vault-wikipedia-catalog" },
    });

    assert.equal(response.statusCode, 409);
    assert.deepEqual(response.json(), {
        error: {
            code: "unsupported_operation",
            message: "Package does not expose a direct backend download URL.",
        },
    });
    await app.close();
});

test("POST /api/v1/packs/download-url returns the upstream URL for direct packages", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);

    const { app, env } = buildBackendApp({
        HOST: "127.0.0.1",
        PORT: "9091",
    });
    const response = await app.inject({
        method: "POST",
        url: "/api/v1/packs/download-url",
        payload: { packId: directPack.id },
    });

    assert.equal(response.statusCode, 200);
    assert.deepEqual(response.json(), {
        url: directPack.sourceUrl,
        expiresInSeconds: 3600,
    });
    await app.close();
});

test("GET /catalog/summary returns counts", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "GET",
        url: "/catalog/summary",
    });

    assert.equal(response.statusCode, 200);
    assert.equal(typeof response.json().packs, "number");
    assert.equal(typeof response.json().mapSourceOptions, "number");
    assert.equal(typeof response.json().knowledgeVaultCatalogs, "number");
    await app.close();
});

test("GET /generated-map-overlays/:optionId returns a cached renderable overlay", async () => {
    const temporaryDirectory = await mkdtemp(path.join(os.tmpdir(), "backend-map-overlay-"));
    const metadataUrl = "https://www.geoboundaries.org/api/current/gbOpen/CAN/ADM1/";
    const geoJsonUrl = "https://example.test/can-adm1.geojson";
    const fetchImpl: typeof fetch = async (input) => {
        const url = String(input);
        if (url === metadataUrl) {
            return new Response(JSON.stringify({
                simplifiedGeometryGeoJSON: geoJsonUrl,
                boundarySource: "Statistics Canada",
                boundaryLicense: "Open Government Canada 2.0",
                buildDate: "Jul 05, 2023",
            }), {
                status: 200,
                headers: { "content-type": "application/json" },
            });
        }
        if (url === geoJsonUrl) {
            return new Response(JSON.stringify({
                type: "FeatureCollection",
                features: [
                    {
                        type: "Feature",
                        properties: {
                            shapeName: "Quebec",
                            shapeISO: "CA-QC",
                            shapeGroup: "CAN",
                            shapeType: "ADM1",
                        },
                        geometry: {
                            type: "Polygon",
                            coordinates: [[
                                [-79, 45],
                                [-57, 45],
                                [-57, 63],
                                [-79, 63],
                                [-79, 45],
                            ]],
                        },
                    },
                ],
            }), {
                status: 200,
                headers: { "content-type": "application/geo+json" },
            });
        }
        return new Response("not found", { status: 404 });
    };

    const { app } = buildBackendApp(process.env, {
        generatedMapCacheDirectory: temporaryDirectory,
        fetchImpl,
    });
    try {
        const response = await app.inject({
            method: "GET",
            url: "/generated-map-overlays/geofabrik-quebec",
        });

        assert.equal(response.statusCode, 200);
        const overlay = response.json() as {
            type: string;
            features: Array<{ geometry: { type: string } }>;
        };
        assert.equal(overlay.type, "FeatureCollection");
        assert.equal(overlay.features.length, 2);
    } finally {
        await app.close();
        await rm(temporaryDirectory, { recursive: true, force: true });
    }
});

test("GET /api/v1/downloads/:packId returns 404 for upstream-served direct packages", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);

    const { app } = buildBackendApp({
        HOST: "127.0.0.1",
        PORT: "9092",
    });

    try {
        const response = await app.inject({
            method: "GET",
            url: `/api/v1/downloads/${directPack.id}`,
        });

        assert.equal(response.statusCode, 404);
        assert.match(response.body, /not configured for local asset serving/i);
    } finally {
        await app.close();
    }
});

test("POST /device/capability returns 400 for invalid payloads", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/device/capability",
        payload: {
            ramGb: 0,
            storageGb: 8,
            abi: "",
        },
    });

    assert.equal(response.statusCode, 400);
    assert.deepEqual(response.json(), {
        error: {
            code: "invalid_request",
            message: "Request field ramGb must be a positive integer.",
        },
    });
    await app.close();
});

test("POST /device/capability returns a real compatibility assessment", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/device/capability",
        payload: {
            ramGb: 8,
            storageGb: 64,
            abi: "arm64-v8a",
        },
    });

    assert.equal(response.statusCode, 200);
    const body = response.json() as {
        accepted: boolean;
        hardwareTier: string;
        compatiblePackIds: string[];
        recommendedPackIds: string[];
        catalogPackCount: number;
    };
    assert.equal(body.accepted, true);
    assert.equal(body.hardwareTier, "expedition");
    assert.ok(body.compatiblePackIds.includes("agent-insight-survival-companion-q4"));
    assert.ok(body.recommendedPackIds.includes("agent-insight-survival-companion-q4"));
    assert.equal(body.catalogPackCount, packManifest.length);
    await app.close();
});

test("POST /device/capability returns a stable 400 error for malformed JSON", async () => {
    const { app } = buildBackendApp();
    const response = await app.inject({
        method: "POST",
        url: "/device/capability",
        payload: "{\"ramGb\":1,",
        headers: {
            "content-type": "application/json",
        },
    });

    assert.equal(response.statusCode, 400);
    assert.deepEqual(response.json(), {
        error: {
            code: "invalid_request",
            message: "Request body must be valid JSON.",
        },
    });
    await app.close();
});

test("GET /knowledge-vault-sources/:packId/options returns 502 when the upstream catalog fails", async () => {
    const fetchImpl: typeof fetch = async () =>
        new Response("upstream unavailable", { status: 503 });

    const { app } = buildBackendApp(process.env, {
        fetchImpl,
    });
    const response = await app.inject({
        method: "GET",
        url: "/knowledge-vault-sources/vault-wikipedia-catalog/options",
    });

    assert.equal(response.statusCode, 502);
    assert.deepEqual(response.json(), {
        error: {
            code: "upstream_unavailable",
            message: "Knowledge vault catalog is temporarily unavailable.",
        },
    });
    await app.close();
});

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
    await app.close();
});

test("CORS allowlist reflects configured origins only", async () => {
    const { app } = buildBackendApp({
        CORS_ALLOWED_ORIGINS: "https://example.com,https://ops.example.com",
    });

    const allowedResponse = await app.inject({
        method: "OPTIONS",
        url: "/packs",
        headers: {
            origin: "https://ops.example.com",
            "access-control-request-method": "GET",
        },
    });
    const blockedResponse = await app.inject({
        method: "OPTIONS",
        url: "/packs",
        headers: {
            origin: "https://blocked.example.com",
            "access-control-request-method": "GET",
        },
    });

    assert.equal(allowedResponse.headers["access-control-allow-origin"], "https://ops.example.com");
    assert.equal(blockedResponse.headers["access-control-allow-origin"], undefined);
    await app.close();
});

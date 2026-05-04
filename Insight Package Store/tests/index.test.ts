import test from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, rm } from "node:fs/promises";
import os from "node:os";
import path from "node:path";
import { buildApp, resolveDefaultPackageDirectory } from "../src/index.js";
import { packManifest } from "../../shared/package-store/catalog/packManifest.mjs";
import { resolvePackageStoreChildPath } from "../../shared/package-store/pathSafety.mjs";

test("resolveDefaultPackageDirectory stays anchored to the package-store working directory", () => {
    assert.equal(
        resolveDefaultPackageDirectory("/workspace/Insight Package Store"),
        path.resolve("/workspace/Insight Package Store", "packages"),
    );
    assert.equal(
        resolveDefaultPackageDirectory("/workspace"),
        path.resolve("/workspace", "Insight Package Store/packages"),
    );
});

test("resolvePackageStoreChildPath rejects path traversal outside the package root", () => {
    const packageRoot = path.resolve("/workspace/Insight Package Store/packages");

    assert.equal(
        resolvePackageStoreChildPath(packageRoot, "models/model.gguf"),
        path.resolve(packageRoot, "models/model.gguf"),
    );
    assert.throws(
        () => resolvePackageStoreChildPath(packageRoot, "../outside.gguf"),
        /escaped its root directory/,
    );
    assert.throws(
        () => resolvePackageStoreChildPath(packageRoot, path.resolve("/tmp/outside.gguf")),
        /escaped its root directory/,
    );
});

test("GET /packs returns the package manifest", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "GET",
        url: "/packs",
    });

    assert.equal(response.statusCode, 200);
    assert.equal(response.headers["x-content-type-options"], "nosniff");
    assert.equal(response.headers["referrer-policy"], "no-referrer");
    assert.deepEqual(response.json(), packManifest);
    await app.close();
});

test("GET /packs preserves upstream direct downloads without local checksum enrichment", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);
    const temporaryDirectory = await mkdtemp(path.join(os.tmpdir(), "insight-pack-manifest-"));

    const { app } = buildApp({
        packageDirectory: temporaryDirectory,
    });

    try {
        const response = await app.inject({
            method: "GET",
            url: "/packs",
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

test("POST /packs/download-url rejects unknown packages", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "POST",
        url: "/packs/download-url",
        payload: { packId: "missing-pack" },
    });

    assert.equal(response.statusCode, 404);
    assert.match(response.body, /package not found/i);
    await app.close();
});

test("POST /packs/download-url returns a stable 400 error for malformed JSON", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "POST",
        url: "/packs/download-url",
        payload: "{\"packId\":",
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

test("POST /packs/download-url returns the upstream URL for direct packages", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);

    const { app } = buildApp({
        publicBaseUrl: "http://localhost:8080",
    });
    const response = await app.inject({
        method: "POST",
        url: "/packs/download-url",
        payload: { packId: directPack.id },
    });

    assert.equal(response.statusCode, 200);
    assert.deepEqual(response.json(), {
        url: directPack.sourceUrl,
        expiresInSeconds: 3600,
    });
    await app.close();
});

test("GET /knowledge-vault-sources/:packId/options rejects non-catalog pack IDs", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "GET",
        url: "/knowledge-vault-sources/vault-wikipedia-mini-2025-12/options",
    });

    assert.equal(response.statusCode, 200);
    assert.deepEqual(response.json(), []);
    await app.close();
});

test("GET /map-sources/:packId/options exposes North America country-first choices and world country packs", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "GET",
        url: "/map-sources/maps-geofabrik-regional-extracts/options",
    });

    assert.equal(response.statusCode, 200);
    const entries = response.json() as Array<{
        id: string;
        groupLabel: string;
        regionLabel: string;
        providerLabel: string;
        sourcePackId: string;
        downloadUrl: string;
    }>;

    assert.ok(entries.some((entry) =>
        entry.id === "geofabrik-canada" &&
        entry.groupLabel === "Canada" &&
        entry.regionLabel === "Full Country",
    ));
    assert.ok(entries.some((entry) =>
        entry.id === "geofabrik-quebec" &&
        entry.groupLabel === "Canada" &&
        entry.regionLabel === "Province",
    ));
    assert.ok(entries.some((entry) =>
        entry.id === "geofabrik-us" &&
        entry.groupLabel === "United States" &&
        entry.regionLabel === "Full Country",
    ));
    assert.ok(entries.some((entry) =>
        entry.id === "geofabrik-texas" &&
        entry.groupLabel === "United States" &&
        entry.regionLabel === "State",
    ));
    assert.ok(entries.some((entry) =>
        entry.id === "geofabrik-germany" &&
        entry.groupLabel === "Germany" &&
        entry.regionLabel === "Full Country",
    ));
    assert.ok(entries.every((entry) =>
        entry.providerLabel === "geoBoundaries" &&
        entry.sourcePackId === "maps-geofabrik-regional-extracts" &&
        entry.downloadUrl.includes("/generated-map-overlays/"),
    ));
    await app.close();
});

test("GET /generated-map-overlays/:optionId returns a renderable GeoJSON overlay", async () => {
    const temporaryDirectory = await mkdtemp(path.join(os.tmpdir(), "insight-map-overlay-"));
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

    const { app } = buildApp({
        cacheDirectory: temporaryDirectory,
        fetchImpl,
        publicBaseUrl: "http://localhost:8080",
    });
    try {
        const response = await app.inject({
            method: "GET",
            url: "/generated-map-overlays/geofabrik-quebec",
        });

        assert.equal(response.statusCode, 200);
        assert.match(
            response.headers["content-disposition"] ?? "",
            /quebec-boundary-overlay\.geojson/,
        );

        const overlay = response.json() as {
            type: string;
            features: Array<{ geometry: { type: string } }>;
        };
        assert.equal(overlay.type, "FeatureCollection");
        assert.equal(overlay.features.length, 2);
        assert.ok(overlay.features.some((feature) => feature.geometry.type === "Polygon"));
        assert.ok(overlay.features.some((feature) => feature.geometry.type === "Point"));
    } finally {
        await app.close();
        await rm(temporaryDirectory, { recursive: true, force: true });
    }
});

test("GET /downloads/:packId returns 404 for upstream-served direct packages", async () => {
    const directPack = packManifest.find((pack) =>
        pack.deliveryMode === "direct_download" &&
        pack.sourceUrl.startsWith("https://")
    );
    assert.ok(directPack);

    const { app } = buildApp({
        publicBaseUrl: "http://localhost:8080",
    });

    try {
        const response = await app.inject({
            method: "GET",
            url: `/downloads/${directPack.id}`,
        });

        assert.equal(response.statusCode, 404);
        assert.match(response.body, /not configured for local asset serving/i);
    } finally {
        await app.close();
    }
});

test("POST /device/capability returns a compatibility assessment", async () => {
    const { app } = buildApp();
    const response = await app.inject({
        method: "POST",
        url: "/device/capability",
        payload: {
            ramGb: 4,
            storageGb: 16,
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
    assert.equal(body.hardwareTier, "field");
    assert.ok(body.compatiblePackIds.includes("agent-insight-survival-companion-q4"));
    assert.ok(body.recommendedPackIds.includes("agent-insight-survival-companion-q4"));
    assert.equal(body.catalogPackCount, packManifest.length);
    await app.close();
});

test("CORS is closed by default", async () => {
    const { app } = buildApp();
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
    const { app } = buildApp({
        environment: {
            ...process.env,
            CORS_ALLOWED_ORIGINS: "https://example.com,https://ops.example.com",
        },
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

test("packManifest keeps direct and external catalog download contracts consistent", () => {
    const ids = new Set<string>();

    for (const pack of packManifest) {
        assert.ok(!ids.has(pack.id), `duplicate manifest id ${pack.id}`);
        ids.add(pack.id);
        assert.ok(pack.tags.length > 0, `pack ${pack.id} must include at least one tag`);

        if (pack.deliveryMode === "direct_download") {
            assert.ok(
                pack.sourceUrl.startsWith("https://") || (pack.localAssetFileName?.length ?? 0) > 0,
                `direct download pack ${pack.id} must expose an HTTPS source URL or local asset file`,
            );
            for (const part of pack.downloadParts ?? []) {
                assert.ok(
                    part.downloadUrl.startsWith("https://"),
                    `multipart direct pack ${pack.id} must expose HTTPS part URLs`,
                );
            }
        } else {
            assert.equal(
                pack.localAssetFileName,
                undefined,
                `${pack.id} should not declare a local asset file when it is not directly downloadable`,
            );
        }
    }
});

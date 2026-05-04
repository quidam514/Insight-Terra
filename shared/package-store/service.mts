import { createReadStream, existsSync } from "node:fs";
import path from "node:path";
import {
    invalidRequest,
    notFound,
    unsupportedOperation,
    upstreamUnavailable,
    type PackageStoreHttpError,
} from "./http.mjs";
import { getKnowledgeVaultSourceOptions } from "./catalog/knowledgeVaultSourceCatalog.mjs";
import {
    ensureRenderableMapOverlay,
    getRenderableMapSourceOptions,
} from "./catalog/mapOverlayCatalog.mjs";
import { getMapSourceOptionById } from "./catalog/mapSourceCatalog.mjs";
import {
    packManifest,
    resolvePackManifest,
} from "./catalog/packManifest.mjs";
import { resolvePackageStoreChildPath } from "./pathSafety.mjs";

type PackageCatalogRouteOptions = {
    packsDirectory: string;
    publicBaseUrl: string;
    generatedMapCacheDirectory?: string;
    fetchImpl?: typeof fetch;
    outboundHttpTimeoutMs?: number;
    routePrefixes?: readonly string[];
};

type AppLike = {
    get: (...args: any[]) => any;
    post: (...args: any[]) => any;
};

type ReplyLike = {
    code: (statusCode: number) => void;
    header: (name: string, value: string) => void;
    type: (mimeType: string) => void;
    send: (payload: unknown) => unknown;
};

function normalizeRoutePrefixes(routePrefixes: readonly string[] | undefined): readonly string[] {
    const candidates = routePrefixes?.length ? routePrefixes : [""];
    return Array.from(new Set(
        candidates.map((prefix) => {
            const trimmed = prefix.trim();
            if (trimmed == "" || trimmed == "/") return "";
            return trimmed.endsWith("/") ? trimmed.slice(0, -1) : trimmed;
        }),
    ));
}

function registerRoute(
    app: AppLike,
    method: "get" | "post",
    routePrefixes: readonly string[],
    routePath: string,
    handler: unknown,
) {
    for (const prefix of routePrefixes) {
        const fullPath = `${prefix}${routePath}`;
        (app[method] as (path: string, routeHandler: unknown) => void)(fullPath, handler);
    }
}

export async function registerPackageCatalogRoutes(
    app: AppLike,
    options: PackageCatalogRouteOptions,
) {
    const generatedMapCacheDirectory = options.generatedMapCacheDirectory
        ?? path.join(options.packsDirectory, "_generated_map_overlays");
    const fetchImpl = options.fetchImpl ?? fetch;
    const outboundHttpTimeoutMs = options.outboundHttpTimeoutMs ?? 15_000;
    const routePrefixes = normalizeRoutePrefixes(options.routePrefixes);

    const listPacks = async () => resolvePackManifest(options.packsDirectory);
    const getCatalogSummary = async () => ({
        packs: packManifest.length,
        mapSourceOptions: packManifest
            .filter((item) => item.category === "maps")
            .reduce((total, item) => total + getRenderableMapSourceOptions(item.id, options.publicBaseUrl).length, 0),
        knowledgeVaultCatalogs: packManifest.filter((item) => item.category === "knowledge_vault").length,
    });
    const getMapSourceOptionsRoute = async (request: { params: unknown }) => {
        const params = parseStringParams(request.params, ["packId"]);
        return getRenderableMapSourceOptions(params.packId, options.publicBaseUrl);
    };
    const getKnowledgeVaultSourceOptionsRoute = async (request: { params: unknown }) => {
        const params = parseStringParams(request.params, ["packId"]);
        return getKnowledgeVaultSourceOptions(params.packId, {
            fetchImpl,
            timeoutMs: outboundHttpTimeoutMs,
        });
    };
    const getDownloadUrl = async (request: { body: unknown }) => {
        const body = parseStringParams(request.body, ["packId"]);
        const pack = packManifest.find((item) => item.id === body.packId);
        if (!pack) {
            throw notFound("Package not found.");
        }
        if (pack.deliveryMode !== "direct_download") {
            throw unsupportedOperation("Package does not expose a direct backend download URL.");
        }

        if (pack.sourceUrl) {
            return {
                url: pack.sourceUrl,
                expiresInSeconds: 3600,
            };
        }

        return {
            url: `${options.publicBaseUrl}/downloads/${body.packId}`,
            expiresInSeconds: 3600,
        };
    };
    const downloadPackage = async (request: { params: unknown }, reply: ReplyLike) => {
        const params = parseStringParams(request.params, ["packId"]);
        const pack = packManifest.find((item) => item.id === params.packId);
        if (!pack || pack.deliveryMode !== "direct_download") {
            throw notFound("Package not found.");
        }

        if (!pack.localAssetFileName) {
            throw notFound("Package is not configured for local asset serving.");
        }

        const filePath = resolveSafePackageAssetPath(options.packsDirectory, pack.localAssetFileName);
        if (!existsSync(filePath)) {
            throw notFound(
                `Package asset ${pack.localAssetFileName} is not present in ${options.packsDirectory}.`,
            );
        }

        reply.header("Content-Disposition", `attachment; filename="${pack.fileName}"`);
        reply.type("application/octet-stream");
        return reply.send(createReadStream(filePath));
    };
    const downloadGeneratedMapOverlay = async (
        request: { params: unknown },
        reply: ReplyLike,
    ) => {
        const params = parseStringParams(request.params, ["optionId"]);
        if (!getMapSourceOptionById(params.optionId)) {
            throw notFound("Map source option not found.");
        }

        try {
            const overlay = await ensureRenderableMapOverlay(
                params.optionId,
                generatedMapCacheDirectory,
                {
                    fetchImpl,
                    timeoutMs: outboundHttpTimeoutMs,
                },
            );
            reply.header("Content-Disposition", `attachment; filename="${overlay.fileName}"`);
            reply.type("application/geo+json");
            return reply.send(createReadStream(overlay.filePath));
        } catch (error) {
            if (isPackageStoreHttpError(error)) {
                throw error;
            }
            throw upstreamUnavailable("Map overlay generation is temporarily unavailable.", error);
        }
    };
    const submitDeviceCapability = async (request: { body: unknown }, reply: { code: (statusCode: number) => void }) => {
        parseDeviceCapability(request.body);

        reply.code(204);
        return null;
    };

    registerRoute(app, "get", routePrefixes, "/packs", listPacks);
    registerRoute(app, "get", routePrefixes, "/catalog/summary", getCatalogSummary);
    registerRoute(app, "get", routePrefixes, "/map-sources/:packId/options", getMapSourceOptionsRoute);
    registerRoute(app, "get", routePrefixes, "/knowledge-vault-sources/:packId/options", getKnowledgeVaultSourceOptionsRoute);
    registerRoute(app, "post", routePrefixes, "/packs/download-url", getDownloadUrl);
    registerRoute(app, "get", routePrefixes, "/downloads/:packId", downloadPackage);
    registerRoute(app, "get", routePrefixes, "/generated-map-overlays/:optionId", downloadGeneratedMapOverlay);
    registerRoute(app, "post", routePrefixes, "/device/capability", submitDeviceCapability);
}

function resolveSafePackageAssetPath(
    packagesDirectory: string,
    localAssetFileName: string,
): string {
    try {
        return resolvePackageStoreChildPath(packagesDirectory, localAssetFileName);
    } catch {
        throw notFound("Package asset is not available.");
    }
}

function parseStringParams<TKeys extends string>(
    value: unknown,
    keys: readonly TKeys[],
): Record<TKeys, string> {
    if (value == null || typeof value != "object") {
        throw invalidRequest("Request payload must be an object.");
    }

    const result = {} as Record<TKeys, string>;
    for (const key of keys) {
        const raw = (value as Record<string, unknown>)[key];
        if (typeof raw != "string" || raw.trim() == "") {
            throw invalidRequest(`Request field ${key} must be a non-empty string.`);
        }
        result[key] = raw;
    }
    return result;
}

function parsePositiveIntegerField(
    value: Record<string, unknown>,
    key: string,
): number {
    const raw = value[key];
    if (typeof raw != "number" || !Number.isInteger(raw) || raw <= 0) {
        throw invalidRequest(`Request field ${key} must be a positive integer.`);
    }
    return raw;
}

function parseDeviceCapability(value: unknown) {
    if (value == null || typeof value != "object") {
        throw invalidRequest("Request payload must be an object.");
    }

    const fields = value as Record<string, unknown>;
    parsePositiveIntegerField(fields, "ramGb");
    parsePositiveIntegerField(fields, "storageGb");
    const abi = fields.abi;
    if (typeof abi != "string" || abi.trim() == "") {
        throw invalidRequest("Request field abi must be a non-empty string.");
    }
}

function isPackageStoreHttpError(error: unknown): error is PackageStoreHttpError {
    return error instanceof Error && "statusCode" in error && "errorCode" in error;
}

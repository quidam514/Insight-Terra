import { createReadStream, existsSync } from "node:fs";
import path from "node:path";
import {
    invalidRequest,
    notFound,
    unsupportedOperation,
    tooManyRequests,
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

type RequestLike = {
    body?: unknown;
    headers?: Record<string, unknown>;
    ip?: string;
    params?: unknown;
};

type DeviceCapability = {
    ramGb: number;
    storageGb: number;
    abi: string;
};

const downloadUrlTtlSeconds = 3600;
const identifierPattern = /^[A-Za-z0-9._-]+$/;
const maxIdentifierLength = 160;
const maxDeviceRamGb = 2_048;
const maxDeviceStorageGb = 1_000_000;
const maxDeviceAbiLength = 64;
const mutationRateLimitWindowMs = 60_000;
const mutationRateLimitMaxRequests = 120;
const mutationRateLimitBuckets = new Map<string, { count: number; resetAt: number }>();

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

export function registerPackageCatalogRoutes(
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
    const getMapSourceOptionsRoute = async (request: RequestLike) => {
        const params = parseStringParams(request.params, ["packId"]);
        return getRenderableMapSourceOptions(params.packId, options.publicBaseUrl);
    };
    const getKnowledgeVaultSourceOptionsRoute = async (request: RequestLike) => {
        const params = parseStringParams(request.params, ["packId"]);
        return getKnowledgeVaultSourceOptions(params.packId, {
            fetchImpl,
            timeoutMs: outboundHttpTimeoutMs,
        });
    };
    const getDownloadUrl = async (request: RequestLike) => {
        enforceMutationRateLimit(request, "packs-download-url");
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
                expiresInSeconds: downloadUrlTtlSeconds,
            };
        }

        return {
            url: buildServiceUrl(options.publicBaseUrl, `/downloads/${encodeURIComponent(body.packId)}`),
            expiresInSeconds: downloadUrlTtlSeconds,
        };
    };
    const downloadPackage = async (request: RequestLike, reply: ReplyLike) => {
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

        reply.header("Content-Disposition", attachmentDisposition(pack.fileName));
        reply.type("application/octet-stream");
        return reply.send(createReadStream(filePath));
    };
    const downloadGeneratedMapOverlay = async (
        request: RequestLike,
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
            reply.header("Content-Disposition", attachmentDisposition(overlay.fileName));
            reply.type("application/geo+json");
            return reply.send(createReadStream(overlay.filePath));
        } catch (error) {
            if (isPackageStoreHttpError(error)) {
                throw error;
            }
            throw upstreamUnavailable("Map overlay generation is temporarily unavailable.", error);
        }
    };
    const submitDeviceCapability = async (request: RequestLike) => {
        enforceMutationRateLimit(request, "device-capability");
        const capability = parseDeviceCapability(request.body);

        return buildDeviceCapabilityResponse(capability);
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
        const normalized = typeof raw == "string" ? raw.trim() : "";
        if (normalized == "") {
            throw invalidRequest(`Request field ${key} must be a non-empty string.`);
        }
        if (normalized.length > maxIdentifierLength || !identifierPattern.test(normalized)) {
            throw invalidRequest(`Request field ${key} contains unsupported characters.`);
        }
        result[key] = normalized;
    }
    return result;
}

function parsePositiveIntegerField(
    value: Record<string, unknown>,
    key: string,
    maxValue: number,
): number {
    const raw = value[key];
    if (typeof raw != "number" || !Number.isInteger(raw) || raw <= 0) {
        throw invalidRequest(`Request field ${key} must be a positive integer.`);
    }
    if (raw > maxValue) {
        throw invalidRequest(`Request field ${key} is outside the supported range.`);
    }
    return raw;
}

function parseDeviceCapability(value: unknown): DeviceCapability {
    if (value == null || typeof value != "object") {
        throw invalidRequest("Request payload must be an object.");
    }

    const fields = value as Record<string, unknown>;
    const ramGb = parsePositiveIntegerField(fields, "ramGb", maxDeviceRamGb);
    const storageGb = parsePositiveIntegerField(fields, "storageGb", maxDeviceStorageGb);
    const abi = fields.abi;
    const normalizedAbi = typeof abi == "string" ? abi.trim() : "";
    if (normalizedAbi == "") {
        throw invalidRequest("Request field abi must be a non-empty string.");
    }
    if (normalizedAbi.length > maxDeviceAbiLength || !identifierPattern.test(normalizedAbi)) {
        throw invalidRequest("Request field abi contains unsupported characters.");
    }

    return {
        ramGb,
        storageGb,
        abi: normalizedAbi,
    };
}

function buildDeviceCapabilityResponse(capability: DeviceCapability) {
    const compatiblePacks = packManifest.filter((pack) => isCompatibleWithDevice(pack, capability));
    const recommendedPackIds = recommendedPackageIds(compatiblePacks);

    return {
        accepted: true,
        hardwareTier: deviceHardwareTier(capability.ramGb),
        abi: capability.abi,
        compatiblePackIds: compatiblePacks.map((pack) => pack.id),
        recommendedPackIds,
        catalogPackCount: packManifest.length,
    };
}

function isCompatibleWithDevice(
    pack: (typeof packManifest)[number],
    capability: DeviceCapability,
): boolean {
    const requiredRamGb = requiredRamGbForPack(pack);
    if (requiredRamGb != null && capability.ramGb < requiredRamGb) {
        return false;
    }

    const requiredStorageBytes = totalDownloadSizeBytes(pack);
    if (requiredStorageBytes <= 0) {
        return true;
    }

    return requiredStorageBytes <= capability.storageGb * 1024 * 1024 * 1024;
}

function requiredRamGbForPack(pack: (typeof packManifest)[number]): number | null {
    const match = pack.hardwareFit.match(/(\d+(?:\.\d+)?)\s*GB\+\s*RAM/i);
    if (!match) {
        return null;
    }

    const value = Number(match[1]);
    return Number.isFinite(value) ? value : null;
}

function totalDownloadSizeBytes(pack: (typeof packManifest)[number]): number {
    const partSize = pack.downloadParts?.reduce((total, part) => total + Math.max(0, part.sizeBytes), 0) ?? 0;
    return partSize > 0 ? partSize : Math.max(0, pack.sizeBytes);
}

function recommendedPackageIds(compatiblePacks: readonly (typeof packManifest)[number][]): string[] {
    const byCategory = new Set<string>();
    const recommendations: string[] = [];
    for (const pack of compatiblePacks) {
        if (byCategory.has(pack.category)) {
            continue;
        }
        recommendations.push(pack.id);
        byCategory.add(pack.category);
    }
    return recommendations;
}

function deviceHardwareTier(ramGb: number): "field" | "expedition" | "command" {
    if (ramGb >= 16) {
        return "command";
    }
    if (ramGb >= 8) {
        return "expedition";
    }
    return "field";
}

function enforceMutationRateLimit(request: RequestLike, routeId: string) {
    const now = Date.now();
    const clientKey = request.ip?.trim() || "unknown";
    const bucketKey = `${routeId}:${clientKey}`;
    const bucket = mutationRateLimitBuckets.get(bucketKey);
    if (!bucket || bucket.resetAt <= now) {
        mutationRateLimitBuckets.set(bucketKey, {
            count: 1,
            resetAt: now + mutationRateLimitWindowMs,
        });
        pruneExpiredRateLimitBuckets(now);
        return;
    }

    bucket.count += 1;
    if (bucket.count > mutationRateLimitMaxRequests) {
        throw tooManyRequests("Too many requests. Retry after a short cooldown.");
    }
}

function pruneExpiredRateLimitBuckets(now: number) {
    if (mutationRateLimitBuckets.size < 1_000) {
        return;
    }

    for (const [key, bucket] of mutationRateLimitBuckets) {
        if (bucket.resetAt <= now) {
            mutationRateLimitBuckets.delete(key);
        }
    }
}

function buildServiceUrl(publicBaseUrl: string, routePath: string): string {
    return `${publicBaseUrl.replace(/\/+$/, "")}${routePath}`;
}

function attachmentDisposition(fileName: string): string {
    const fallbackName = fileName
        .replace(/[\r\n"\\]/g, "_")
        .replace(/[^\x20-\x7E]/g, "_")
        .replace(/[^A-Za-z0-9.!#$&+^_`|~-]/g, "_")
        .slice(0, 180) || "download";
    return `attachment; filename="${fallbackName}"; filename*=UTF-8''${encodeURIComponent(fileName)}`;
}

function isPackageStoreHttpError(error: unknown): error is PackageStoreHttpError {
    return error instanceof Error && "statusCode" in error && "errorCode" in error;
}

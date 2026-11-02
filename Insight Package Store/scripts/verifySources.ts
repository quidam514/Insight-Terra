import { packManifest } from "../../shared/package-store/catalog/packManifest.mjs";
import {
    getKnowledgeVaultSourceOptions,
    type KnowledgeVaultSourceOptionManifestEntry,
} from "../../shared/package-store/catalog/knowledgeVaultSourceCatalog.mjs";
import {
    getMapSourceOptions,
    type MapSourceOptionManifestEntry,
} from "../../shared/package-store/catalog/mapSourceCatalog.mjs";
import { parseContentRangeTotal, validateSourceSample } from "../../shared/package-store/sourceVerification.mjs";

type VerificationResult = {
    label: string;
    url: string;
    detail: string;
};

type DownloadExpectation = {
    sizeBytes?: number;
    formatSpec?: string;
};

type GeoBoundaryCacheEntry = {
    geometryUrl: string;
    boundaryNames: Set<string>;
    featureCount: number;
};

const defaultRequestTimeoutMs = 120_000;
const defaultRequestAttempts = 3;
const defaultRetryDelayMs = 750;
const requestTimeoutMs = parseRequestTimeoutMs(process.env.SOURCE_VERIFY_TIMEOUT_MS);
const requestAttempts = parsePositiveInteger(process.env.SOURCE_VERIFY_ATTEMPTS, defaultRequestAttempts);
const retryDelayMs = parsePositiveInteger(process.env.SOURCE_VERIFY_RETRY_DELAY_MS, defaultRetryDelayMs);
const byteRangeStatuses = new Set([200, 206]);
const requestHeaders = {
    "user-agent": "InsightTerraSourceVerifier/1.0",
};

async function main() {
    const results: VerificationResult[] = [];
    const failures: string[] = [];
    for (const verify of [verifyDirectManifestDownloads, verifyKnowledgeVaultCatalog, verifyMapCatalogSources]) {
        try {
            results.push(...await verify());
        } catch (error) {
            failures.push(error instanceof Error ? error.message : String(error));
        }
    }

    for (const result of results) {
        console.log(`[ok] ${result.label}`);
        console.log(`     ${result.url}`);
        console.log(`     ${result.detail}`);
    }

    console.log(`Validated ${results.length} package-store source checks.`);
    if (failures.length > 0) {
        console.error(`Source verification failed (${failures.length} check group(s)):`);
        for (const failure of failures) console.error(` - ${failure}`);
        process.exitCode = 1;
    }
}

async function verifyDirectManifestDownloads(): Promise<VerificationResult[]> {
    const results: VerificationResult[] = [];
    const seen = new Set<string>();
    const failures: string[] = [];

    for (const pack of packManifest) {
        if (pack.deliveryMode !== "direct_download") {
            continue;
        }

        const partUrls = pack.downloadParts?.map((part) => ({
            label: `${pack.id}:${part.fileName}`,
            url: part.downloadUrl,
        })) ?? [];
        const urls = [
            { label: pack.id, url: pack.sourceUrl },
            ...partUrls,
        ].filter((entry) => entry.url);

        for (const entry of urls) {
            if (seen.has(entry.url)) {
                continue;
            }
            seen.add(entry.url);
            const manifestPart = pack.downloadParts?.find((part) => part.downloadUrl === entry.url);
            try {
                await verifyByteRangeDownload(entry.url, entry.label, {
                    sizeBytes: manifestPart?.sizeBytes ?? pack.sizeBytes,
                    formatSpec: pack.formatSpec,
                });
                results.push({
                    label: `Direct package ${entry.label}`,
                    url: entry.url,
                    detail: "Accepted ranged download request.",
                });
            } catch (error) {
                failures.push(error instanceof Error ? error.message : String(error));
            }
        }
    }
    if (failures.length > 0) throw new Error(`Direct package failures: ${failures.join(" | ")}`);
    return results;
}

async function verifyKnowledgeVaultCatalog(): Promise<VerificationResult[]> {
    const results: VerificationResult[] = [];
    const catalogUrl = packManifest.find((pack) => pack.id === "vault-wikipedia-catalog")?.sourceUrl;
    if (!catalogUrl) {
        throw new Error("Wikipedia catalog source URL is missing from the manifest.");
    }

    const catalogResponse = await fetchForVerification(catalogUrl, "Wikipedia catalog", {
        headers: requestHeaders,
    });
    if (!catalogResponse.ok) {
        throw new Error(`Wikipedia catalog request failed with HTTP ${catalogResponse.status}.`);
    }
    const catalogHtml = await catalogResponse.text();
    if (!catalogHtml.includes("wikipedia_en_")) {
        throw new Error("Wikipedia catalog HTML did not include expected ZIM entries.");
    }
    results.push({
        label: "Knowledge vault catalog page",
        url: catalogUrl,
        detail: "Catalog HTML fetched and included Wikipedia ZIM entries.",
    });

    const options = await getKnowledgeVaultSourceOptions("vault-wikipedia-catalog", {
        timeoutMs: requestTimeoutMs,
    });
    if (options.length === 0) {
        throw new Error("Wikipedia knowledge-vault catalog resolved zero downloadable options.");
    }

    const seen = new Set<string>();
    const failures: string[] = [];
    for (const option of options) {
        for (const entry of collectKnowledgeVaultDownloads(option)) {
            if (seen.has(entry.url)) {
                continue;
            }
            seen.add(entry.url);
            const part = option.downloadParts.find((candidate) => candidate.downloadUrl === entry.url);
            try {
            await verifyByteRangeDownload(entry.url, entry.label, {
                    sizeBytes: part?.sizeBytes ?? option.sizeBytes,
                formatSpec: entry.label.endsWith(".zim") || entry.label.endsWith(".zimaa") ? option.formatSpec : undefined,
                });
                results.push({
                    label: `Knowledge vault ${entry.label}`,
                    url: entry.url,
                    detail: "Accepted ranged download request.",
                });
            } catch (error) {
                failures.push(error instanceof Error ? error.message : String(error));
            }
        }
    }
    if (failures.length > 0) throw new Error(`Knowledge-vault download failures: ${failures.join(" | ")}`);
    return results;
}

async function verifyMapCatalogSources(): Promise<VerificationResult[]> {
    const results: VerificationResult[] = [];
    const mapPack = packManifest.find((pack) => pack.id === "maps-geofabrik-regional-extracts");
    if (!mapPack) {
        throw new Error("Map source catalog pack is missing from the manifest.");
    }

    const sourceOptions = getMapSourceOptions(mapPack.id);
    if (sourceOptions.length === 0) {
        throw new Error("Map source catalog resolved zero downloadable options.");
    }

    const metadataCache = new Map<string, GeoBoundaryCacheEntry>();
    const failures: string[] = [];
    for (const option of sourceOptions) {
        try {
            const cached = metadataCache.get(option.sourceUrl) ?? await fetchGeoBoundaryCacheEntry(option);
            metadataCache.set(option.sourceUrl, cached);
            results.push({
                label: `Map metadata ${option.groupLabel}:${option.regionLabel}`,
                url: option.sourceUrl,
                detail: `Geometry source ${cached.geometryUrl} resolved with ${cached.featureCount} features.`,
            });

            if (option.boundaryLevel === "ADM1" && option.boundaryName) {
                const normalizedBoundaryName = option.boundaryName.trim().toLowerCase();
                if (!cached.boundaryNames.has(normalizedBoundaryName)) {
                    throw new Error(
                        `Map boundary ${option.boundaryName} was not present in upstream geometry for ${option.id}.`,
                    );
                }
            }
        } catch (error) {
            failures.push(error instanceof Error ? error.message : String(error));
        }
    }
    if (failures.length > 0) throw new Error(`Map source failures: ${failures.join(" | ")}`);
    return dedupeResults(results);
}

function collectKnowledgeVaultDownloads(
    option: KnowledgeVaultSourceOptionManifestEntry,
): Array<{ label: string; url: string }> {
    if (option.downloadParts.length > 0) {
        return option.downloadParts.map((part) => ({
            label: `${option.generatedPackId}:${part.fileName}`,
            url: part.downloadUrl,
        }));
    }

    return [{
        label: option.generatedPackId,
        url: option.downloadUrl,
    }];
}

async function fetchGeoBoundaryCacheEntry(
    option: MapSourceOptionManifestEntry,
): Promise<GeoBoundaryCacheEntry> {
    const metadataResponse = await fetchForVerification(option.sourceUrl, `geoBoundaries metadata for ${option.id}`, {
        headers: {
            ...requestHeaders,
            accept: "application/json, application/geo+json",
        },
    });
    if (!metadataResponse.ok) {
        throw new Error(`geoBoundaries metadata request failed with HTTP ${metadataResponse.status} for ${option.id}.`);
    }

    const metadata = await metadataResponse.json() as {
        simplifiedGeometryGeoJSON?: string;
        gjDownloadURL?: string;
    };
    const geometryUrl = metadata.simplifiedGeometryGeoJSON ?? metadata.gjDownloadURL;
    if (!geometryUrl) {
        throw new Error(`geoBoundaries metadata for ${option.id} did not publish a GeoJSON URL.`);
    }

    const geometryResponse = await fetchForVerification(geometryUrl, `geoBoundaries geometry for ${option.id}`, {
        headers: {
            ...requestHeaders,
            accept: "application/geo+json, application/json",
        },
    });
    if (!geometryResponse.ok) {
        throw new Error(`geoBoundaries geometry request failed with HTTP ${geometryResponse.status} for ${option.id}.`);
    }

    const geometry = await geometryResponse.json() as {
        features?: Array<{ properties?: Record<string, unknown> | null }>;
    };
    const features = geometry.features ?? [];
    if (features.length === 0) {
        throw new Error(`geoBoundaries geometry for ${option.id} did not contain any features.`);
    }

    return {
        geometryUrl,
        featureCount: features.length,
        boundaryNames: new Set(
            features
                .map((feature) =>
                    String(feature.properties?.shapeName ?? feature.properties?.name ?? "")
                        .trim()
                        .toLowerCase(),
                )
                .filter(Boolean),
        ),
    };
}

async function verifyByteRangeDownload(url: string, label: string, expectation: DownloadExpectation = {}) {
    const response = await fetchForVerification(url, label, {
        headers: {
            ...requestHeaders,
            range: "bytes=0-7",
        },
        redirect: "follow",
    });
    try {
        if (!byteRangeStatuses.has(response.status)) {
            throw new Error(`${label} rejected ranged download with HTTP ${response.status}.`);
        }
        const totalBytes = parseContentRangeTotal(response.headers.get("content-range"));
        const contentLength = Number(response.headers.get("content-length"));
        const reportedSize = response.status === 206 ? totalBytes : (Number.isFinite(contentLength) ? contentLength : undefined);
        if (expectation.sizeBytes && reportedSize !== expectation.sizeBytes) {
            throw new Error(`${label} reported size ${reportedSize ?? "unknown"}, expected ${expectation.sizeBytes}.`);
        }
        const sample = await readResponseSample(response);
        validateSourceSample(sample, expectation.formatSpec, label);
    } finally {
        await response.body?.cancel().catch(() => undefined);
    }
}

async function readResponseSample(response: Response): Promise<Uint8Array> {
    if (!response.body) return new Uint8Array();
    const reader = response.body.getReader();
    try {
        const sample = new Uint8Array(8);
        let offset = 0;
        while (offset < sample.length) {
            const next = await reader.read();
            if (next.done) break;
            const chunk = next.value ?? new Uint8Array();
            const count = Math.min(chunk.length, sample.length - offset);
            sample.set(chunk.slice(0, count), offset);
            offset += count;
        }
        return sample.slice(0, offset);
    } finally {
        await reader.cancel();
    }
}

function dedupeResults(results: VerificationResult[]): VerificationResult[] {
    const seen = new Set<string>();
    return results.filter((result) => {
        const key = `${result.label}::${result.url}`;
        if (seen.has(key)) {
            return false;
        }
        seen.add(key);
        return true;
    });
}

function parseRequestTimeoutMs(value: string | undefined): number {
    return parsePositiveInteger(value, defaultRequestTimeoutMs);
}

function parsePositiveInteger(value: string | undefined, fallback: number): number {
    const parsed = Number(value);
    if (!value || !Number.isFinite(parsed) || parsed <= 0) {
        return fallback;
    }
    return Math.floor(parsed);
}

async function fetchForVerification(
    url: string,
    label: string,
    init: RequestInit,
): Promise<Response> {
    let lastError: unknown;

    for (let attempt = 1; attempt <= requestAttempts; attempt += 1) {
        try {
            const response = await fetch(url, {
                ...init,
                signal: AbortSignal.timeout(requestTimeoutMs),
            });

            if (attempt < requestAttempts && isRetryableStatus(response.status)) {
                await response.body?.cancel();
                await delay(retryDelayMs * attempt);
                continue;
            }

            return response;
        } catch (error) {
            lastError = error;
            if (attempt === requestAttempts || !isRetryableFetchError(error)) {
                break;
            }
            await delay(retryDelayMs * attempt);
        }
    }

    const detail = lastError instanceof Error ? lastError.message : String(lastError);
    throw new Error(
        `${label} request failed after ${requestAttempts} attempt(s) of ${requestTimeoutMs}ms for ${url}: ${detail}`,
    );
}

function isRetryableStatus(status: number): boolean {
    return status === 408 || status === 429 || status >= 500;
}

function isRetryableFetchError(error: unknown): boolean {
    if (error instanceof Error && (error.name === "AbortError" || error.name === "TimeoutError")) {
        return true;
    }
    return true;
}

function delay(milliseconds: number): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, milliseconds));
}

main().catch((error) => {
    console.error(error instanceof Error ? error.message : error);
    process.exitCode = 1;
});

import {
    notFound,
    upstreamUnavailable,
} from "../http.mjs";
import { fetchJsonWithPolicy } from "./fetchWithPolicy.mjs";
import { existsSync } from "node:fs";
import { randomUUID } from "node:crypto";
import { mkdir, rename, rm, writeFile } from "node:fs/promises";
import { resolvePackageStoreChildPath } from "../pathSafety.mjs";
import {
    getMapSourceOptionById,
    getMapSourceOptions,
    type MapSourceOptionManifestEntry,
} from "./mapSourceCatalog.mjs";

type GeoBoundariesMetadata = {
    simplifiedGeometryGeoJSON?: string;
    gjDownloadURL?: string;
    boundaryName?: string;
    boundaryLicense?: string;
    boundarySource?: string;
    buildDate?: string;
};

type GeoJsonGeometry =
    | {
        type: string;
        coordinates: unknown;
    }
    | null;

type GeoJsonFeature = {
    type: "Feature";
    properties?: Record<string, unknown>;
    geometry: GeoJsonGeometry;
};

type GeoJsonFeatureCollection = {
    type: "FeatureCollection";
    features: GeoJsonFeature[];
};

export type GeneratedMapOverlay = {
    entry: MapSourceOptionManifestEntry;
    fileName: string;
    filePath: string;
};

const inFlightOverlayWrites = new Map<string, Promise<void>>();
const inFlightOverlaySourceFetches = new Map<string, Promise<unknown>>();

function fetchOverlaySourceJson<T>(
    url: string,
    options: {
        fetchImpl?: typeof fetch;
        timeoutMs?: number;
    },
): Promise<T> {
    const existing = inFlightOverlaySourceFetches.get(url);
    if (existing) {
        return existing as Promise<T>;
    }
    const fetchPromise = fetchJsonWithPolicy<T>(url, {
        accept: "application/geo+json, application/json",
        failureMessage: "Map overlay generation is temporarily unavailable.",
        fetchImpl: options.fetchImpl,
        timeoutMs: options.timeoutMs,
    }).finally(() => {
        inFlightOverlaySourceFetches.delete(url);
    });
    inFlightOverlaySourceFetches.set(url, fetchPromise);
    return fetchPromise;
}

export function buildGeneratedMapOverlayDownloadUrl(publicBaseUrl: string, optionId: string): string {
    const normalizedBaseUrl = publicBaseUrl.replace(/\/+$/, "");
    return `${normalizedBaseUrl}/generated-map-overlays/${encodeURIComponent(optionId)}`;
}

export function getRenderableMapSourceOptions(
    packId: string,
    publicBaseUrl: string,
): readonly MapSourceOptionManifestEntry[] {
    return getMapSourceOptions(packId).map((entry) => ({
        ...entry,
        downloadUrl: buildGeneratedMapOverlayDownloadUrl(publicBaseUrl, entry.id),
    }));
}

export async function ensureRenderableMapOverlay(
    optionId: string,
    cacheDirectory: string,
    options: {
        fetchImpl?: typeof fetch;
        timeoutMs?: number;
    } = {},
): Promise<GeneratedMapOverlay> {
    const entry = getMapSourceOptionById(optionId);
    if (!entry) {
        throw notFound("Map source option not found.");
    }

    await mkdir(cacheDirectory, { recursive: true });
    const filePath = resolvePackageStoreChildPath(cacheDirectory, sanitizeFileSegment(entry.fileName));
    if (!existsSync(filePath)) {
        await generateOverlayOnce(filePath, entry, options);
    }

    return {
        entry,
        fileName: entry.fileName,
        filePath,
    };
}

async function generateOverlayOnce(
    filePath: string,
    entry: MapSourceOptionManifestEntry,
    options: {
        fetchImpl?: typeof fetch;
        timeoutMs?: number;
    },
) {
    const existing = inFlightOverlayWrites.get(filePath);
    if (existing) {
        await existing;
        return;
    }

    const generation = generateOverlayFile(filePath, entry, options)
        .finally(() => {
            inFlightOverlayWrites.delete(filePath);
        });
    inFlightOverlayWrites.set(filePath, generation);
    await generation;
}

async function generateOverlayFile(
    filePath: string,
    entry: MapSourceOptionManifestEntry,
    options: {
        fetchImpl?: typeof fetch;
        timeoutMs?: number;
    },
) {
    if (existsSync(filePath)) {
        return;
    }

    const metadata = await fetchOverlaySourceJson<GeoBoundariesMetadata>(entry.sourceUrl, {
        fetchImpl: options.fetchImpl,
        timeoutMs: options.timeoutMs,
    });
    const geometryUrl = metadata.simplifiedGeometryGeoJSON ?? metadata.gjDownloadURL;
    if (!geometryUrl) {
        throw upstreamUnavailable("Map overlay generation is temporarily unavailable.");
    }

    const sourceOverlay = await fetchOverlaySourceJson<GeoJsonFeatureCollection>(geometryUrl, {
        fetchImpl: options.fetchImpl,
        timeoutMs: options.timeoutMs,
    });
    const sourceFeatures = Array.isArray(sourceOverlay.features) ? sourceOverlay.features : [];
    const filteredFeatures = selectBoundaryFeatures(entry, sourceFeatures);
    if (filteredFeatures.length == 0) {
        throw upstreamUnavailable("Map overlay generation is temporarily unavailable.");
    }

    const overlayFeatures = filteredFeatures.map((feature) => ({
        ...feature,
        properties: {
            ...(feature.properties ?? {}),
            overlayTitle: entry.title,
            overlayRegion: entry.regionLabel,
            overlayGroup: entry.groupLabel,
            overlayProvider: entry.providerLabel,
            overlayLicense: metadata.boundaryLicense ?? "",
            overlaySource: metadata.boundarySource ?? "",
            overlayBuildDate: metadata.buildDate ?? "",
        },
    }));
    maybePushCenterMarker(overlayFeatures, entry.title);

    const renderedOverlay: GeoJsonFeatureCollection = {
        type: "FeatureCollection",
        features: overlayFeatures,
    };

    const temporaryPath = `${filePath}.${process.pid}.${randomUUID()}.tmp`;
    try {
        await writeFile(temporaryPath, JSON.stringify(renderedOverlay));
        if (existsSync(filePath)) {
            await rm(temporaryPath, { force: true });
            return;
        }
        await rename(temporaryPath, filePath);
    } catch (error) {
        await rm(temporaryPath, { force: true });
        throw error;
    }
}

function selectBoundaryFeatures(
    entry: MapSourceOptionManifestEntry,
    features: readonly GeoJsonFeature[],
): GeoJsonFeature[] {
    if (entry.boundaryLevel !== "ADM1" || !entry.boundaryName) {
        return features.filter((feature) => feature.geometry != null);
    }

    const normalizedBoundaryName = entry.boundaryName.trim().toLowerCase();
    return features.filter((feature) => {
        const shapeName = String(feature.properties?.shapeName ?? feature.properties?.name ?? "")
            .trim()
            .toLowerCase();
        return shapeName == normalizedBoundaryName;
    })
        .filter((feature) => feature.geometry != null);
}

function maybePushCenterMarker(features: GeoJsonFeature[], title: string) {
    const bounds = calculateFeatureBounds(features);
    if (bounds == null) {
        return;
    }

    features.push({
        type: "Feature",
        properties: {
            markerTitle: title,
            markerType: "boundary-center",
        },
        geometry: {
            type: "Point",
            coordinates: [
                centerLongitude(bounds),
                centerLatitude(bounds),
            ],
        },
    });
}

function calculateFeatureBounds(features: readonly GeoJsonFeature[]) {
    let minLongitude = Number.POSITIVE_INFINITY;
    let maxLongitude = Number.NEGATIVE_INFINITY;
    let minLatitude = Number.POSITIVE_INFINITY;
    let maxLatitude = Number.NEGATIVE_INFINITY;

    features.forEach((feature) => {
        extendBounds(feature.geometry, (longitude, latitude) => {
            minLongitude = Math.min(minLongitude, longitude);
            maxLongitude = Math.max(maxLongitude, longitude);
            minLatitude = Math.min(minLatitude, latitude);
            maxLatitude = Math.max(maxLatitude, latitude);
        });
    });

    if (
        !Number.isFinite(minLongitude) ||
        !Number.isFinite(maxLongitude) ||
        !Number.isFinite(minLatitude) ||
        !Number.isFinite(maxLatitude)
    ) {
        return null;
    }

    return {
        minLongitude,
        maxLongitude,
        minLatitude,
        maxLatitude,
    };
}

function centerLatitude(bounds: {
    minLatitude: number;
    maxLatitude: number;
}): number {
    return (bounds.minLatitude + bounds.maxLatitude) / 2;
}

function centerLongitude(bounds: {
    minLongitude: number;
    maxLongitude: number;
}): number {
    const west = normalizeLongitude(bounds.minLongitude);
    const east = normalizeLongitude(bounds.maxLongitude);
    const span = east - west;
    if (span <= 180) {
        return (west + east) / 2;
    }
    return normalizeLongitude(((west + 360) + east) / 2);
}

function normalizeLongitude(longitude: number): number {
    let normalized = longitude % 360;
    if (normalized <= -180) {
        normalized += 360;
    }
    if (normalized > 180) {
        normalized -= 360;
    }
    return normalized;
}

function extendBounds(
    geometry: GeoJsonGeometry,
    onCoordinate: (longitude: number, latitude: number) => void,
) {
    if (geometry == null) {
        return;
    }
    visitCoordinates(geometry.coordinates, onCoordinate);
}

function visitCoordinates(
    value: unknown,
    onCoordinate: (longitude: number, latitude: number) => void,
) {
    if (!Array.isArray(value)) {
        return;
    }
    if (
        value.length >= 2 &&
        typeof value[0] == "number" &&
        typeof value[1] == "number"
    ) {
        onCoordinate(value[0], value[1]);
        return;
    }

    value.forEach((nested) => visitCoordinates(nested, onCoordinate));
}

function sanitizeFileSegment(value: string): string {
    return value.replace(/[^A-Za-z0-9._-]/g, "_");
}

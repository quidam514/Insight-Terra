export type MapSourceOptionManifestEntry = {
    id: string;
    generatedPackId: string;
    sourcePackId: string;
    title: string;
    regionLabel: string;
    groupLabel: string;
    fileName: string;
    sizeBytes: number;
    description: string;
    formatSpec: string;
    providerLabel: string;
    downloadUrl: string;
    sourceUrl: string;
    tags: string[];
    warning: string;
    boundaryIsoA3: string;
    boundaryLevel: "ADM0" | "ADM1";
    boundaryName?: string;
};

const boundaryOverlayWarning =
    "Renderable offline boundary overlay derived from geoBoundaries. It shows administrative boundaries on the tactical grid, not a full road-by-road basemap.";

const legacyMapSourcePackId = "maps-geofabrik-regional-extracts";
const boundaryOverlayProviderLabel = "geoBoundaries";

type RegionSpec = {
    id: string;
    generatedPackId: string;
    title: string;
    regionLabel: string;
    groupLabel: string;
    fileName: string;
    description: string;
    downloadUrl: string;
    sourceUrl: string;
    tags: string[];
    boundaryIsoA3: string;
    boundaryLevel: "ADM0" | "ADM1";
    boundaryName?: string;
};

type SubdivisionSpec = {
    slug: string;
    title: string;
};

function buildGeoBoundariesMetadataUrl(isoA3: string, level: "ADM0" | "ADM1"): string {
    return `https://www.geoboundaries.org/api/current/gbOpen/${isoA3}/${level}/`;
}

function buildMapSourceEntry(spec: RegionSpec): MapSourceOptionManifestEntry {
    return {
        id: spec.id,
        generatedPackId: spec.generatedPackId,
        sourcePackId: legacyMapSourcePackId,
        title: spec.title,
        regionLabel: spec.regionLabel,
        groupLabel: spec.groupLabel,
        fileName: spec.fileName,
        sizeBytes: 0,
        description: spec.description,
        formatSpec: "GeoJSON boundary overlay",
        providerLabel: boundaryOverlayProviderLabel,
        downloadUrl: spec.downloadUrl,
        sourceUrl: spec.sourceUrl,
        tags: spec.tags,
        warning: boundaryOverlayWarning,
        boundaryIsoA3: spec.boundaryIsoA3,
        boundaryLevel: spec.boundaryLevel,
        boundaryName: spec.boundaryName,
    };
}

function buildCountryEntry(spec: {
    id: string;
    generatedPackId: string;
    title: string;
    groupLabel: string;
    continentLabel: string;
    slug: string;
    boundaryIsoA3: string;
}): MapSourceOptionManifestEntry {
    return buildMapSourceEntry({
        id: spec.id,
        generatedPackId: spec.generatedPackId,
        title: spec.title,
        regionLabel: "Full Country",
        groupLabel: spec.groupLabel,
        fileName: `${spec.slug}-boundary-overlay.geojson`,
        description: `Renderable offline GeoJSON boundary overlay for ${spec.title}.`,
        downloadUrl: "",
        sourceUrl: buildGeoBoundariesMetadataUrl(spec.boundaryIsoA3, "ADM0"),
        tags: ["Maps", "GeoJSON", "Boundary", "Overlay", spec.continentLabel, "Country"],
        boundaryIsoA3: spec.boundaryIsoA3,
        boundaryLevel: "ADM0",
    });
}

function buildNorthAmericaSubdivisionEntry(spec: {
    countryLabel: string;
    countryIsoA3: string;
    subdivisionType: "Province" | "State";
    subdivision: SubdivisionSpec;
}): MapSourceOptionManifestEntry {
    const normalizedTitle = spec.subdivision.title;
    return buildMapSourceEntry({
        id: `geofabrik-${spec.subdivision.slug}`,
        generatedPackId: `maps-boundary-overlay-${spec.subdivision.slug}`,
        title: normalizedTitle,
        regionLabel: spec.subdivisionType,
        groupLabel: spec.countryLabel,
        fileName: `${spec.subdivision.slug}-boundary-overlay.geojson`,
        description: `Renderable offline GeoJSON boundary overlay for ${normalizedTitle}, ${spec.countryLabel}.`,
        downloadUrl: "",
        sourceUrl: buildGeoBoundariesMetadataUrl(spec.countryIsoA3, "ADM1"),
        tags: ["Maps", "GeoJSON", "Boundary", "Overlay", "North America", spec.subdivisionType],
        boundaryIsoA3: spec.countryIsoA3,
        boundaryLevel: "ADM1",
        boundaryName: normalizedTitle,
    });
}

const canadianProvincesAndTerritories: readonly SubdivisionSpec[] = [
    { slug: "alberta", title: "Alberta" },
    { slug: "british-columbia", title: "British Columbia" },
    { slug: "manitoba", title: "Manitoba" },
    { slug: "new-brunswick", title: "New Brunswick" },
    { slug: "newfoundland-and-labrador", title: "Newfoundland and Labrador" },
    { slug: "northwest-territories", title: "Northwest Territories" },
    { slug: "nova-scotia", title: "Nova Scotia" },
    { slug: "nunavut", title: "Nunavut" },
    { slug: "ontario", title: "Ontario" },
    { slug: "prince-edward-island", title: "Prince Edward Island" },
    { slug: "quebec", title: "Quebec" },
    { slug: "saskatchewan", title: "Saskatchewan" },
    { slug: "yukon", title: "Yukon" },
];

const unitedStates: readonly SubdivisionSpec[] = [
    { slug: "alabama", title: "Alabama" },
    { slug: "alaska", title: "Alaska" },
    { slug: "arizona", title: "Arizona" },
    { slug: "arkansas", title: "Arkansas" },
    { slug: "california", title: "California" },
    { slug: "colorado", title: "Colorado" },
    { slug: "connecticut", title: "Connecticut" },
    { slug: "delaware", title: "Delaware" },
    { slug: "florida", title: "Florida" },
    { slug: "georgia", title: "Georgia" },
    { slug: "hawaii", title: "Hawaii" },
    { slug: "idaho", title: "Idaho" },
    { slug: "illinois", title: "Illinois" },
    { slug: "indiana", title: "Indiana" },
    { slug: "iowa", title: "Iowa" },
    { slug: "kansas", title: "Kansas" },
    { slug: "kentucky", title: "Kentucky" },
    { slug: "louisiana", title: "Louisiana" },
    { slug: "maine", title: "Maine" },
    { slug: "maryland", title: "Maryland" },
    { slug: "massachusetts", title: "Massachusetts" },
    { slug: "michigan", title: "Michigan" },
    { slug: "minnesota", title: "Minnesota" },
    { slug: "mississippi", title: "Mississippi" },
    { slug: "missouri", title: "Missouri" },
    { slug: "montana", title: "Montana" },
    { slug: "nebraska", title: "Nebraska" },
    { slug: "nevada", title: "Nevada" },
    { slug: "new-hampshire", title: "New Hampshire" },
    { slug: "new-jersey", title: "New Jersey" },
    { slug: "new-mexico", title: "New Mexico" },
    { slug: "new-york", title: "New York" },
    { slug: "north-carolina", title: "North Carolina" },
    { slug: "north-dakota", title: "North Dakota" },
    { slug: "ohio", title: "Ohio" },
    { slug: "oklahoma", title: "Oklahoma" },
    { slug: "oregon", title: "Oregon" },
    { slug: "pennsylvania", title: "Pennsylvania" },
    { slug: "rhode-island", title: "Rhode Island" },
    { slug: "south-carolina", title: "South Carolina" },
    { slug: "south-dakota", title: "South Dakota" },
    { slug: "tennessee", title: "Tennessee" },
    { slug: "texas", title: "Texas" },
    { slug: "utah", title: "Utah" },
    { slug: "vermont", title: "Vermont" },
    { slug: "virginia", title: "Virginia" },
    { slug: "washington", title: "Washington" },
    { slug: "west-virginia", title: "West Virginia" },
    { slug: "wisconsin", title: "Wisconsin" },
    { slug: "wyoming", title: "Wyoming" },
];

const northAmericaEntries: readonly MapSourceOptionManifestEntry[] = [
    buildCountryEntry({
        id: "geofabrik-canada",
        generatedPackId: "maps-boundary-overlay-canada",
        title: "Canada",
        groupLabel: "Canada",
        continentLabel: "North America",
        slug: "canada",
        boundaryIsoA3: "CAN",
    }),
    ...canadianProvincesAndTerritories.map((subdivision) =>
        buildNorthAmericaSubdivisionEntry({
            countryLabel: "Canada",
            countryIsoA3: "CAN",
            subdivisionType: "Province",
            subdivision,
        })),
    buildCountryEntry({
        id: "geofabrik-us",
        generatedPackId: "maps-boundary-overlay-united-states",
        title: "United States",
        groupLabel: "United States",
        continentLabel: "North America",
        slug: "united-states",
        boundaryIsoA3: "USA",
    }),
    ...unitedStates.map((subdivision) =>
        buildNorthAmericaSubdivisionEntry({
            countryLabel: "United States",
            countryIsoA3: "USA",
            subdivisionType: "State",
            subdivision,
        })),
];

const worldCountryEntries: readonly MapSourceOptionManifestEntry[] = [
    buildCountryEntry({
        id: "geofabrik-germany",
        generatedPackId: "maps-boundary-overlay-germany",
        title: "Germany",
        groupLabel: "Germany",
        continentLabel: "Europe",
        slug: "germany",
        boundaryIsoA3: "DEU",
    }),
    buildCountryEntry({
        id: "geofabrik-france",
        generatedPackId: "maps-boundary-overlay-france",
        title: "France",
        groupLabel: "France",
        continentLabel: "Europe",
        slug: "france",
        boundaryIsoA3: "FRA",
    }),
    buildCountryEntry({
        id: "geofabrik-ukraine",
        generatedPackId: "maps-boundary-overlay-ukraine",
        title: "Ukraine",
        groupLabel: "Ukraine",
        continentLabel: "Europe",
        slug: "ukraine",
        boundaryIsoA3: "UKR",
    }),
    buildCountryEntry({
        id: "geofabrik-japan",
        generatedPackId: "maps-boundary-overlay-japan",
        title: "Japan",
        groupLabel: "Japan",
        continentLabel: "Asia",
        slug: "japan",
        boundaryIsoA3: "JPN",
    }),
];

export const mapSourceCatalog: readonly MapSourceOptionManifestEntry[] = [
    ...northAmericaEntries,
    ...worldCountryEntries,
] as const;

export function getMapSourceOptions(packId: string): readonly MapSourceOptionManifestEntry[] {
    return mapSourceCatalog.filter((entry) => entry.sourcePackId === packId);
}

export function getMapSourceOptionById(optionId: string): MapSourceOptionManifestEntry | undefined {
    return mapSourceCatalog.find((entry) => entry.id === optionId);
}

import { fetchTextWithPolicy } from "./fetchWithPolicy.mjs";

const wikipediaCatalogPageUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/";

export type KnowledgeVaultSourceOptionManifestEntry = {
    id: string;
    generatedPackId: string;
    sourcePackId: string;
    title: string;
    languageLabel: string;
    groupLabel: string;
    variantLabel: string;
    fileName: string;
    sizeBytes: number;
    description: string;
    formatSpec: string;
    providerLabel: string;
    downloadUrl: string;
    sourceUrl: string;
    tags: string[];
    warning: string;
    sha256: string;
    downloadParts: readonly KnowledgeVaultSourceOptionDownloadPart[];
};

export type KnowledgeVaultSourceOptionDownloadPart = {
    fileName: string;
    downloadUrl: string;
    sizeBytes: number;
    sha256: string;
};

type ParsedWikipediaCatalogEntry = {
    snapshot: string;
    baseKey: string;
    primaryFileName: string;
    sizeBytes: number;
    downloadParts: readonly KnowledgeVaultSourceOptionDownloadPart[];
};

const wikipediaCatalogLinePattern =
    /href="(wikipedia_en_[^"]+?\.zim(?:[a-z]{2})?)">[^<]+<\/a>\s+\d{2}-[A-Za-z]{3}-\d{4}\s+\d{2}:\d{2}\s+(\d+)/g;

const wikipediaFileNamePattern =
    /^(wikipedia_en_.+)_((?:19|20)\d{2}-\d{2})\.(zim(?:[a-z]{2})?)$/;

const wikipediaArchiveWarning =
    "ZIM knowledge-vault archive from Wikimedia dumps. The current Android client installs it into local vault storage and treats it as a packaged knowledge source; article-level ZIM browsing is not implemented yet.";

export async function getKnowledgeVaultSourceOptions(
    packId: string,
    options: {
        fetchImpl?: typeof fetch;
        timeoutMs?: number;
    } = {},
): Promise<readonly KnowledgeVaultSourceOptionManifestEntry[]> {
    if (packId !== "vault-wikipedia-catalog") {
        return [];
    }

    const html = await fetchTextWithPolicy(wikipediaCatalogPageUrl, {
        accept: "text/html, */*;q=0.1",
        failureMessage: "Knowledge vault catalog is temporarily unavailable.",
        fetchImpl: options.fetchImpl,
        timeoutMs: options.timeoutMs,
    });
    const latestEntries = collectLatestWikipediaEntries(html);
    return latestEntries
        .map(toKnowledgeVaultSourceOption)
        .sort((left, right) => {
            const byGroup = left.groupLabel.localeCompare(right.groupLabel);
            if (byGroup != 0) return byGroup;
            return left.title.localeCompare(right.title);
        });
}

export function collectLatestWikipediaEntries(html: string): ParsedWikipediaCatalogEntry[] {
    const entriesBySnapshotKey = new Map<
        string,
        {
            baseKey: string;
            snapshot: string;
            parts: KnowledgeVaultSourceOptionDownloadPart[];
        }
    >();

    for (const match of html.matchAll(wikipediaCatalogLinePattern)) {
        const fileName = match[1];
        const sizeBytes = Number(match[2]);
        const fileNameMatch = fileName.match(wikipediaFileNamePattern);
        if (!fileNameMatch || !Number.isFinite(sizeBytes) || sizeBytes <= 0) {
            continue;
        }

        const [, baseKey, snapshot] = fileNameMatch;
        const snapshotKey = `${baseKey}::${snapshot}`;
        const snapshotEntry = entriesBySnapshotKey.get(snapshotKey) ?? {
            baseKey,
            snapshot,
            parts: [],
        };
        snapshotEntry.parts.push({
            fileName,
            downloadUrl: `${wikipediaCatalogPageUrl}${fileName}`,
            sizeBytes,
            sha256: "",
        });
        entriesBySnapshotKey.set(snapshotKey, snapshotEntry);
    }

    const latestByBaseKey = new Map<string, ParsedWikipediaCatalogEntry>();
    for (const snapshotEntry of entriesBySnapshotKey.values()) {
        const sortedParts = snapshotEntry.parts
            .slice()
            .sort((left, right) => left.fileName.localeCompare(right.fileName));
        const primaryPart = sortedParts[0];
        if (!primaryPart) {
            continue;
        }
        const normalizedEntry: ParsedWikipediaCatalogEntry = {
            baseKey: snapshotEntry.baseKey,
            snapshot: snapshotEntry.snapshot,
            primaryFileName: primaryPart.fileName,
            sizeBytes: sortedParts.reduce((total, part) => total + part.sizeBytes, 0),
            downloadParts: sortedParts.length > 1 ? sortedParts : [],
        };
        const previous = latestByBaseKey.get(snapshotEntry.baseKey);
        if (!previous || normalizedEntry.snapshot > previous.snapshot) {
            latestByBaseKey.set(snapshotEntry.baseKey, normalizedEntry);
        }
    }

    return Array.from(latestByBaseKey.values());
}

function toKnowledgeVaultSourceOption(
    entry: ParsedWikipediaCatalogEntry,
): KnowledgeVaultSourceOptionManifestEntry {
    const metadata = describeWikipediaArchive(entry.baseKey, entry.snapshot);
    return {
        id: entry.baseKey.replace(/^wikipedia_en_/, "").replaceAll("_", "-"),
        generatedPackId: `vault-${entry.baseKey.replaceAll("_", "-")}-${entry.snapshot}`,
        sourcePackId: "vault-wikipedia-catalog",
        title: metadata.title,
        languageLabel: "English",
        groupLabel: metadata.groupLabel,
        variantLabel: metadata.variantLabel,
        fileName: entry.primaryFileName,
        sizeBytes: entry.sizeBytes,
        description: metadata.description,
        formatSpec: "ZIM",
        providerLabel: "Wikimedia / Kiwix",
        downloadUrl: `${wikipediaCatalogPageUrl}${entry.primaryFileName}`,
        sourceUrl: wikipediaCatalogPageUrl,
        tags: metadata.tags,
        warning: wikipediaArchiveWarning,
        sha256: "",
        downloadParts: entry.downloadParts,
    };
}

function describeWikipediaArchive(
    baseKey: string,
    snapshot: string,
): {
    title: string;
    groupLabel: string;
    variantLabel: string;
    description: string;
    tags: string[];
} {
    const rawTopic = baseKey.replace(/^wikipedia_en_/, "");
    const parts = rawTopic.split("_");
    const variantToken = parts.at(-1) ?? "standard";
    const variantLabel = variantLabelFromToken(variantToken);
    const topicParts = variantLabel == "Standard" ? parts : parts.slice(0, -1);
    const topicSlug = topicParts.join(" ").replaceAll("-", " ").trim();

    let groupLabel = "Topic Packs";
    let subjectLabel = toTitleCase(topicSlug || "Wikipedia");

    if (topicSlug == "all") {
        groupLabel = "Full Encyclopedias";
        subjectLabel = "English Wikipedia All Articles";
    } else if (topicSlug == "100") {
        groupLabel = "Highlights";
        subjectLabel = "English Wikipedia 100 Articles";
    } else if (topicSlug.startsWith("top ")) {
        groupLabel = "Top Collections";
        subjectLabel = `English Wikipedia ${toTitleCase(topicSlug)}`;
    } else if (topicSlug == "for schools") {
        groupLabel = "Education";
        subjectLabel = "English Wikipedia For Schools";
    } else {
        subjectLabel = `English Wikipedia ${toTitleCase(topicSlug)}`;
    }

    const title = variantLabel == "Standard"
        ? subjectLabel
        : `${subjectLabel} (${variantLabel})`;

    return {
        title,
        groupLabel,
        variantLabel,
        description: `${title} packaged as a Kiwix ZIM archive from the ${snapshot} Wikimedia dump.`,
        tags: [
            "Knowledge Vault",
            "Wikipedia",
            "English",
            "Kiwix",
            "ZIM",
            variantLabel,
        ],
    };
}

function variantLabelFromToken(token: string): string {
    switch (token) {
        case "maxi":
            return "Maxi";
        case "mini":
            return "Mini";
        case "nopic":
            return "No Pictures";
        default:
            return "Standard";
    }
}

function toTitleCase(value: string): string {
    return value
        .split(/\s+/)
        .filter(Boolean)
        .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
        .join(" ");
}

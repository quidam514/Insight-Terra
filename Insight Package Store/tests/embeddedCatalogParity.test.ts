import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { packManifest } from "../../shared/package-store/catalog/packManifest.mjs";

type EmbeddedPackEntry = {
    id: string;
    title: string;
    fileName: string;
    category: string;
    sizeBytes: number;
    deliveryMode: string;
    providerLabel: string;
    sourceUrl: string;
    sha256: string;
};

const embeddedWikipediaCatalogUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/";

test("Android embedded package catalog stays aligned with shared package manifest", async () => {
    const embeddedCatalogPath = path.resolve(
        process.cwd(),
        "..",
        "core/network/src/main/java/com/vasyl/survivalai/core/network/repository/EmbeddedPackageStoreCatalog.kt",
    );
    const source = await readFile(embeddedCatalogPath, "utf8");
    const embeddedEntries = parseEmbeddedPackEntries(source);

    assert.deepEqual(
        embeddedEntries.map((entry) => entry.id),
        packManifest.map((entry) => entry.id),
    );

    for (const sharedEntry of packManifest) {
        const embeddedEntry = embeddedEntries.find((entry) => entry.id === sharedEntry.id);
        assert.ok(embeddedEntry, `Missing embedded catalog entry ${sharedEntry.id}`);
        assert.equal(embeddedEntry.title, sharedEntry.title, sharedEntry.id);
        assert.equal(embeddedEntry.fileName, sharedEntry.fileName, sharedEntry.id);
        assert.equal(embeddedEntry.category, sharedEntry.category, sharedEntry.id);
        assert.equal(embeddedEntry.sizeBytes, sharedEntry.sizeBytes, sharedEntry.id);
        assert.equal(embeddedEntry.deliveryMode, sharedEntry.deliveryMode, sharedEntry.id);
        assert.equal(embeddedEntry.providerLabel, sharedEntry.providerLabel, sharedEntry.id);
        assert.equal(embeddedEntry.sourceUrl, sharedEntry.sourceUrl, sharedEntry.id);
        assert.equal(embeddedEntry.sha256, sharedEntry.sha256 ?? "", sharedEntry.id);
    }
});

function parseEmbeddedPackEntries(source: string): EmbeddedPackEntry[] {
    const manifestBody = source.match(
        /embeddedPackManifestDtos\(\): List<PackManifestDto> = listOf\(([\s\S]+?)\n\)\n\nprivate data class EmbeddedRegionSpec/,
    )?.[1];
    assert.ok(manifestBody, "Could not locate embeddedPackManifestDtos body");
    const embeddedMapsSourcePackId = requiredSourceConstant(source, "embeddedMapsSourcePackId");

    return manifestBody
        .split(/\n    PackManifestDto\(/)
        .map((block) => block.trim())
        .filter((block) => block.startsWith("id = "))
        .map((block) => ({
            id: requiredPackIdField(block, embeddedMapsSourcePackId),
            title: requiredStringField(block, "title"),
            fileName: requiredStringField(block, "fileName"),
            category: requiredStringField(block, "category"),
            sizeBytes: Number(requiredNumberField(block, "sizeBytes").replaceAll("_", "")),
            deliveryMode: requiredStringField(block, "deliveryMode"),
            providerLabel: requiredStringField(block, "providerLabel"),
            sourceUrl: requiredSourceUrlField(block),
            sha256: requiredStringField(block, "sha256"),
        }));
}

function requiredStringField(block: string, fieldName: string): string {
    const value = block.match(new RegExp(`${fieldName} = "([^"]*)"`))?.[1];
    assert.ok(value != null, `Missing ${fieldName} in embedded catalog block:\n${block}`);
    return value;
}

function requiredPackIdField(block: string, embeddedMapsSourcePackId: string): string {
    if (block.match(/id = embeddedMapsSourcePackId/)) {
        return embeddedMapsSourcePackId;
    }
    return requiredStringField(block, "id");
}

function requiredNumberField(block: string, fieldName: string): string {
    const value = block.match(new RegExp(`${fieldName} = ([0-9_]+)`))?.[1];
    assert.ok(value != null, `Missing ${fieldName} in embedded catalog block:\n${block}`);
    return value;
}

function requiredSourceUrlField(block: string): string {
    if (block.match(/sourceUrl = embeddedWikipediaCatalogUrl/)) {
        return embeddedWikipediaCatalogUrl;
    }
    return requiredStringField(block, "sourceUrl");
}

function requiredSourceConstant(source: string, constantName: string): string {
    const value = source.match(new RegExp(`${constantName} = "([^"]+)"`))?.[1];
    assert.ok(value != null, `Missing ${constantName} constant`);
    return value;
}

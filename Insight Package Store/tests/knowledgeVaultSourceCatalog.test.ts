import test from "node:test";
import assert from "node:assert/strict";
import {
    collectLatestWikipediaEntries,
    getKnowledgeVaultSourceOptions,
} from "../../shared/package-store/catalog/knowledgeVaultSourceCatalog.mjs";

const sampleWikipediaCatalogHtml = `
<html><body>
<a href="wikipedia_en_all_maxi_2025-01.zimaa">wikipedia_en_all_maxi_2025-01.zimaa</a> 01-Jan-2025 00:00 100
<a href="wikipedia_en_all_maxi_2025-01.zimab">wikipedia_en_all_maxi_2025-01.zimab</a> 01-Jan-2025 00:00 200
<a href="wikipedia_en_all_maxi_2024-12.zim">wikipedia_en_all_maxi_2024-12.zim</a> 01-Dec-2024 00:00 50
<a href="wikipedia_en_medicine_maxi_2025-02.zim">wikipedia_en_medicine_maxi_2025-02.zim</a> 01-Feb-2025 00:00 75
</body></html>
`;

test("collectLatestWikipediaEntries groups multipart archives and keeps the latest snapshot", () => {
    const entries = collectLatestWikipediaEntries(sampleWikipediaCatalogHtml);

    assert.equal(entries.length, 2);

    const allArticles = entries.find((entry) => entry.baseKey === "wikipedia_en_all_maxi");
    assert.ok(allArticles);
    assert.equal(allArticles.snapshot, "2025-01");
    assert.equal(allArticles.primaryFileName, "wikipedia_en_all_maxi_2025-01.zimaa");
    assert.equal(allArticles.sizeBytes, 300);
    assert.deepEqual(
        allArticles.downloadParts.map((part) => part.fileName),
        [
            "wikipedia_en_all_maxi_2025-01.zimaa",
            "wikipedia_en_all_maxi_2025-01.zimab",
        ],
    );

    const medicine = entries.find((entry) => entry.baseKey === "wikipedia_en_medicine_maxi");
    assert.ok(medicine);
    assert.equal(medicine.snapshot, "2025-02");
    assert.equal(medicine.downloadParts.length, 0);
});

test("getKnowledgeVaultSourceOptions exposes multipart downloads as a single source option", async () => {
    const originalFetch = globalThis.fetch;
    globalThis.fetch = async () =>
        new Response(sampleWikipediaCatalogHtml, {
            status: 200,
            headers: { "Content-Type": "text/html" },
        });

    try {
        const entries = await getKnowledgeVaultSourceOptions("vault-wikipedia-catalog");
        const allArticles = entries.find((entry) => entry.id === "all-maxi");
        assert.ok(allArticles);
        assert.equal(allArticles.fileName, "wikipedia_en_all_maxi_2025-01.zimaa");
        assert.equal(allArticles.sizeBytes, 300);
        assert.equal(allArticles.downloadUrl, "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_all_maxi_2025-01.zimaa");
        assert.deepEqual(
            allArticles.downloadParts.map((part) => part.fileName),
            [
                "wikipedia_en_all_maxi_2025-01.zimaa",
                "wikipedia_en_all_maxi_2025-01.zimab",
            ],
        );

        const medicine = entries.find((entry) => entry.id === "medicine-maxi");
        assert.ok(medicine);
        assert.equal(medicine.downloadParts.length, 0);
    } finally {
        globalThis.fetch = originalFetch;
    }
});

test("collectLatestWikipediaEntries ignores invalid or empty entries", () => {
    const entries = collectLatestWikipediaEntries(`
<html><body>
<a href="wikipedia_en_all_maxi_2025-01.zim">wikipedia_en_all_maxi_2025-01.zim</a> 01-Jan-2025 00:00 100
<a href="wikipedia_en_all_maxi_2025-02.zim">wikipedia_en_all_maxi_2025-02.zim</a> 01-Feb-2025 00:00 0
<a href="wikipedia_en_all_maxi_bad.zim">wikipedia_en_all_maxi_bad.zim</a> 01-Feb-2025 00:00 200
<a href="wikipedia_fr_all_maxi_2025-03.zim">wikipedia_fr_all_maxi_2025-03.zim</a> 01-Mar-2025 00:00 300
</body></html>
    `);

    assert.equal(entries.length, 1);
    assert.equal(entries[0]?.snapshot, "2025-01");
    assert.equal(entries[0]?.primaryFileName, "wikipedia_en_all_maxi_2025-01.zim");
});

test("getKnowledgeVaultSourceOptions emits stable metadata for titles groups and tags", async () => {
    const originalFetch = globalThis.fetch;
    globalThis.fetch = async () =>
        new Response(`
<html><body>
<a href="wikipedia_en_all_maxi_2025-01.zim">wikipedia_en_all_maxi_2025-01.zim</a> 01-Jan-2025 00:00 100
<a href="wikipedia_en_for_schools_2025-02.zim">wikipedia_en_for_schools_2025-02.zim</a> 01-Feb-2025 00:00 80
<a href="wikipedia_en_top_100_mini_2025-03.zim">wikipedia_en_top_100_mini_2025-03.zim</a> 01-Mar-2025 00:00 60
</body></html>
        `, {
            status: 200,
            headers: { "Content-Type": "text/html" },
        });

    try {
        const entries = await getKnowledgeVaultSourceOptions("vault-wikipedia-catalog");

        assert.deepEqual(
            entries.map((entry) => entry.groupLabel),
            ["Education", "Full Encyclopedias", "Top Collections"],
        );

        const encyclopedia = entries.find((entry) => entry.id === "all-maxi");
        assert.ok(encyclopedia);
        assert.equal(encyclopedia.title, "English Wikipedia All Articles (Maxi)");
        assert.ok(encyclopedia.tags.includes("Wikipedia"));
        assert.ok(encyclopedia.tags.includes("Maxi"));

        const schools = entries.find((entry) => entry.id === "for-schools");
        assert.ok(schools);
        assert.equal(schools.title, "English Wikipedia For Schools");
        assert.equal(schools.groupLabel, "Education");
        assert.equal(schools.variantLabel, "Standard");

        const topCollection = entries.find((entry) => entry.id === "top-100-mini");
        assert.ok(topCollection);
        assert.equal(topCollection.title, "English Wikipedia Top 100 (Mini)");
        assert.equal(topCollection.variantLabel, "Mini");
    } finally {
        globalThis.fetch = originalFetch;
    }
});

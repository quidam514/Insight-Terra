import { createHash } from "node:crypto";
import { createReadStream } from "node:fs";
import { stat } from "node:fs/promises";
import { resolvePackageStoreChildPath } from "../pathSafety.mjs";

export type PackageStoreDeliveryMode = "direct_download" | "external_catalog";

export type PackageStoreManifestDownloadPart = {
    fileName: string;
    downloadUrl: string;
    sizeBytes: number;
    sha256?: string;
};

export type PackageStoreManifestEntry = {
    id: string;
    title: string;
    fileName: string;
    category: "llm" | "maps" | "knowledge_vault";
    sizeBytes: number;
    description: string;
    formatSpec: string;
    hardwareFit: string;
    tags: string[];
    deliveryMode: PackageStoreDeliveryMode;
    providerLabel: string;
    sourceUrl: string;
    sha256?: string;
    downloadParts?: readonly PackageStoreManifestDownloadPart[];
    localAssetFileName?: string;
};

export const packManifest: readonly PackageStoreManifestEntry[] = [
    {
        id: "agent-insight-survival-companion-q4",
        title: "INSIGHT TERRA Companion Q4",
        fileName: "Qwen2.5-0.5B-Instruct.Q4_K_M.gguf",
        category: "llm",
        sizeBytes: 397_808_160,
        description: "Primary lightweight offline instruct model for everyday guidance, planning, and answers grounded in your knowledge packs.",
        formatSpec: "GGUF Q4",
        hardwareFit: "4 GB+ RAM",
        tags: ["Agent", "Chat", "Default"],
        deliveryMode: "direct_download",
        providerLabel: "Hugging Face",
        sourceUrl:
            "https://huggingface.co/MaziyarPanahi/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct.Q4_K_M.gguf?download=true",
        sha256: "990c47dc42044eaf1fe28a1e97074de9fcad67bdc4ee37b82544c706e71b208e",
    },
    {
        id: "agent-smolvlm-vision-support",
        title: "SmolVLM-500M Vision Support",
        fileName: "SmolVLM-500M-Instruct-Q8_0.gguf",
        category: "llm",
        sizeBytes: 636_275_712,
        description: "Shared vision support model used behind the active instruct agent for image grounding.",
        formatSpec: "GGUF + mmproj",
        hardwareFit: "6 GB+ RAM",
        tags: ["Vision", "Support", "Shared"],
        deliveryMode: "direct_download",
        providerLabel: "Hugging Face",
        sourceUrl:
            "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/SmolVLM-500M-Instruct-Q8_0.gguf?download=true",
        sha256: "",
        downloadParts: [
            {
                fileName: "SmolVLM-500M-Instruct-Q8_0.gguf",
                downloadUrl:
                    "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/SmolVLM-500M-Instruct-Q8_0.gguf?download=true",
                sizeBytes: 436_806_912,
                sha256: "9d4612de6a42214499e301494a3ecc2be0abdd9de44e663bda63f1152fad1bf4",
            },
            {
                fileName: "mmproj-SmolVLM-500M-Instruct-f16.gguf",
                downloadUrl:
                    "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/mmproj-SmolVLM-500M-Instruct-f16.gguf?download=true",
                sizeBytes: 199_468_800,
                sha256: "4b2fca922e549e9b9608f4ba56f93565dd5220e935ba5570a2a864a0fcc988a6",
            },
        ],
    },
    {
        id: "maps-geofabrik-regional-extracts",
        title: "Country / Province / State Boundary Overlays",
        fileName: "geofabrik-country-index",
        category: "maps",
        sizeBytes: 0,
        description: "Renderable GeoJSON boundary overlay catalog for Canada and United States full-country plus province/state downloads, with the rest of the world published as country-level overlays.",
        formatSpec: "GeoJSON overlay catalog",
        hardwareFit: "Storage bound",
        tags: ["Maps", "GeoJSON", "Boundary", "Overlay", "North America"],
        deliveryMode: "external_catalog",
        providerLabel: "geoBoundaries",
        sourceUrl: "https://www.geoboundaries.org/",
        sha256: "",
    },
    {
        id: "vault-wikipedia-mini-2026-09",
        title: "Wikipedia Mini 2026-09",
        fileName: "wikipedia_en_all_mini_2026-09.zim",
        category: "knowledge_vault",
        sizeBytes: 14_386_799_064,
        description: "ZIM archive storage and metadata only; article browsing/search needs a separate ZIM reader.",
        formatSpec: "ZIM",
        hardwareFit: "Storage bound",
        tags: ["Knowledge Vault", "Wikipedia"],
        deliveryMode: "direct_download",
        providerLabel: "Wikimedia / Kiwix",
        sourceUrl:
            "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_all_mini_2026-09.zim",
        sha256: "",
    },
    {
        id: "vault-wikipedia-catalog",
        title: "Wikipedia Catalog",
        fileName: "wikipedia-kiwix-catalog",
        category: "knowledge_vault",
        sizeBytes: 0,
        description: "Browse current English Wikipedia Kiwix `.zim` archives published via Wikimedia dumps, then download the selected package directly into the local Knowledge Vault.",
        formatSpec: "ZIM catalog",
        hardwareFit: "Storage bound",
        tags: ["Knowledge Vault", "Wikipedia", "Catalog"],
        deliveryMode: "external_catalog",
        providerLabel: "Wikimedia / Kiwix",
        sourceUrl: "https://dumps.wikimedia.org/kiwix/zim/wikipedia/",
        sha256: "",
    },
    {
        id: "vault-wikipedia-medicine-mini-2026-10",
        title: "Wikipedia Medicine Mini 2026-10",
        fileName: "wikipedia_en_medicine_mini_2026-10.zim",
        category: "knowledge_vault",
        sizeBytes: 174_350_854,
        description: "ZIM archive storage and metadata only; article browsing/search needs a separate ZIM reader.",
        formatSpec: "ZIM",
        hardwareFit: "Storage bound",
        tags: ["Knowledge Vault", "Wikipedia", "Medicine"],
        deliveryMode: "direct_download",
        providerLabel: "Wikimedia / Kiwix",
        sourceUrl:
            "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_medicine_mini_2026-10.zim",
        sha256: "",
    },
] as const;

type ManifestChecksumCacheEntry = {
    sha256: string;
    sizeBytes: number;
    mtimeMs: number;
};

const localAssetChecksumCache = new Map<string, ManifestChecksumCacheEntry>();

export async function resolvePackManifest(
    packageDirectory: string,
): Promise<readonly PackageStoreManifestEntry[]> {
    return Promise.all(
        packManifest.map(async (pack) => {
            if (pack.sha256 || !pack.localAssetFileName) {
                return pack;
            }

            const filePath = resolveLocalAssetPath(packageDirectory, pack.localAssetFileName);
            if (filePath == null) {
                return pack;
            }
            const metadata = await stat(filePath).catch(() => null);
            if (!metadata?.isFile()) {
                return pack;
            }

            const cached = localAssetChecksumCache.get(filePath);
            if (
                cached &&
                cached.sizeBytes === metadata.size &&
                cached.mtimeMs === metadata.mtimeMs
            ) {
                return {
                    ...pack,
                    sha256: cached.sha256,
                };
            }

            const sha256 = await hashFileSha256(filePath);
            localAssetChecksumCache.set(filePath, {
                sha256,
                sizeBytes: metadata.size,
                mtimeMs: metadata.mtimeMs,
            });
            return {
                ...pack,
                sha256,
            };
        }),
    );
}

function resolveLocalAssetPath(
    packageDirectory: string,
    localAssetFileName: string,
): string | null {
    try {
        return resolvePackageStoreChildPath(packageDirectory, localAssetFileName);
    } catch {
        return null;
    }
}

function hashFileSha256(filePath: string): Promise<string> {
    return new Promise((resolve, reject) => {
        const hash = createHash("sha256");
        const input = createReadStream(filePath);
        input.on("data", (chunk) => hash.update(chunk));
        input.on("error", reject);
        input.on("end", () => resolve(hash.digest("hex")));
    });
}

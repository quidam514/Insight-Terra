export function buildPublicBaseUrl(host: string, port: number): string {
    const publicHost = host === "0.0.0.0" ? "localhost" : host;
    return normalizePublicBaseUrl(`http://${publicHost}:${port}`);
}

export function normalizePublicBaseUrl(value: string): string {
    const parsed = parseHttpUrl(value, "PACK_STORE_PUBLIC_BASE_URL");
    if (parsed.username || parsed.password) {
        throw new Error("PACK_STORE_PUBLIC_BASE_URL must not include credentials.");
    }
    if (parsed.search || parsed.hash) {
        throw new Error("PACK_STORE_PUBLIC_BASE_URL must not include query strings or fragments.");
    }

    return parsed.toString().replace(/\/+$/, "");
}

export function parseCorsAllowedOrigins(value: string | undefined): readonly string[] {
    if (!value) {
        return [];
    }

    const origins = value
        .split(",")
        .map((origin) => origin.trim())
        .filter((origin) => origin.length > 0)
        .map(normalizeCorsOrigin);

    return Array.from(new Set(origins));
}

function normalizeCorsOrigin(value: string): string {
    const parsed = parseHttpUrl(value, "CORS_ALLOWED_ORIGINS");
    if (parsed.username || parsed.password || parsed.pathname !== "/" || parsed.search || parsed.hash) {
        throw new Error("CORS_ALLOWED_ORIGINS entries must be bare HTTP(S) origins.");
    }

    return parsed.origin;
}

function parseHttpUrl(value: string, label: string): URL {
    let parsed: URL;
    try {
        parsed = new URL(value);
    } catch {
        throw new Error(`${label} must contain valid HTTP(S) URLs.`);
    }

    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
        throw new Error(`${label} must contain HTTP(S) URLs.`);
    }

    return parsed;
}

import path from "node:path";
import { z } from "zod";

export type BackendEnv = ReturnType<typeof loadBackendEnv>;

type BackendRuntimeContext = {
    cwd?: string;
};

export function loadBackendEnv(
    environment: NodeJS.ProcessEnv = process.env,
    runtimeContext: BackendRuntimeContext = {},
) {
    const parsed = envSchema.parse(environment);
    const runtimeCwd = runtimeContext.cwd ?? process.cwd();
    const defaultPacksDirectory = path.resolve(
        runtimeCwd,
        path.basename(runtimeCwd) == "backend"
            ? "../Insight Package Store/packages"
            : "Insight Package Store/packages",
    );

    const publicBaseUrl = parsed.PACK_STORE_PUBLIC_BASE_URL
        ?? `http://${parsed.HOST === "0.0.0.0" ? "localhost" : parsed.HOST}:${parsed.PORT}`;
    if (parsed.NODE_ENV === "production" && !parsed.PACK_STORE_PUBLIC_BASE_URL) {
        throw new Error("PACK_STORE_PUBLIC_BASE_URL is required when NODE_ENV=production.");
    }

    return {
        nodeEnv: parsed.NODE_ENV,
        host: parsed.HOST,
        port: parsed.PORT,
        packsDirectory: parsed.PACKS_DIR
            ? path.resolve(parsed.PACKS_DIR)
            : defaultPacksDirectory,
        publicBaseUrl,
        corsAllowedOrigins: parseCorsAllowedOrigins(parsed.CORS_ALLOWED_ORIGINS),
        outboundHttpTimeoutMs: parsed.OUTBOUND_HTTP_TIMEOUT_MS,
    };
}

const envSchema = z.object({
    NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
    HOST: z.string().trim().min(1).default("0.0.0.0"),
    PORT: z.coerce.number().int().positive().default(8080),
    PACKS_DIR: z.string().trim().min(1).optional(),
    PACK_STORE_PUBLIC_BASE_URL: z.string().trim().url().optional(),
    CORS_ALLOWED_ORIGINS: z.string().trim().optional(),
    OUTBOUND_HTTP_TIMEOUT_MS: z.coerce.number().int().positive().default(15_000),
});

function parseCorsAllowedOrigins(value: string | undefined): readonly string[] {
    if (!value) {
        return [];
    }

    return value
        .split(",")
        .map((origin) => origin.trim())
        .filter((origin) => origin.length > 0);
}

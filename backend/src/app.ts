import "dotenv/config";
import path from "node:path";
import Fastify from "fastify";
import { loadBackendEnv } from "./config/env.js";
import { registerBackendCors } from "./plugins/cors.js";
import { registerBackendErrorHandling } from "./plugins/errors.js";
import { registerCatalogRoutes } from "./routes/catalog.js";
import { registerHealthRoutes } from "./routes/health.js";

type BuildBackendAppOverrides = {
    fetchImpl?: typeof fetch;
    generatedMapCacheDirectory?: string;
};

export function buildBackendApp(
    environment: NodeJS.ProcessEnv = process.env,
    overrides: BuildBackendAppOverrides = {},
) {
    const env = loadBackendEnv(environment);
    const app = Fastify({ logger: true });

    void registerBackendCors(app, {
        allowedOrigins: env.corsAllowedOrigins,
    });
    void registerBackendErrorHandling(app);
    void registerHealthRoutes(app);
    void registerCatalogRoutes(app, {
        packsDirectory: env.packsDirectory,
        publicBaseUrl: env.publicBaseUrl,
        fetchImpl: overrides.fetchImpl,
        outboundHttpTimeoutMs: env.outboundHttpTimeoutMs,
        generatedMapCacheDirectory: overrides.generatedMapCacheDirectory
            ?? path.join(env.packsDirectory, "_generated_map_overlays"),
    });

    return {
        app,
        env,
    };
}

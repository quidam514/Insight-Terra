import "dotenv/config";
import path from "node:path";
import Fastify from "fastify";
import { loadBackendEnv } from "./config/env.js";
import { registerBackendCors } from "./plugins/cors.js";
import { registerBackendErrorHandling } from "./plugins/errors.js";
import { registerCatalogRoutes } from "./routes/catalog.js";
import { registerHealthRoutes } from "./routes/health.js";
import { registerApiSecurityHeaders } from "../../shared/package-store/securityHeaders.mjs";

type BuildBackendAppOverrides = {
    fetchImpl?: typeof fetch;
    generatedMapCacheDirectory?: string;
};

export function buildBackendApp(
    environment: NodeJS.ProcessEnv = process.env,
    overrides: BuildBackendAppOverrides = {},
) {
    const env = loadBackendEnv(environment);
    const app = Fastify({ logger: true, trustProxy: true });

    registerBackendCors(app, {
        allowedOrigins: env.corsAllowedOrigins,
    });
    registerApiSecurityHeaders(app);
    registerBackendErrorHandling(app);
    registerHealthRoutes(app);
    registerCatalogRoutes(app, {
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

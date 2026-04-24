import type { FastifyInstance } from "fastify";
import { registerPackageCatalogRoutes } from "../../../shared/package-store/service.mjs";

type CatalogRouteOptions = {
    packsDirectory: string;
    publicBaseUrl: string;
    generatedMapCacheDirectory?: string;
    fetchImpl?: typeof fetch;
    outboundHttpTimeoutMs?: number;
};

export async function registerCatalogRoutes(
    app: FastifyInstance,
    options: CatalogRouteOptions,
) {
    await registerPackageCatalogRoutes(app, {
        ...options,
        routePrefixes: ["", "/api/v1"],
    });
}

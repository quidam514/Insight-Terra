import type { FastifyInstance } from "fastify";
import { registerPackageCatalogRoutes } from "../../../shared/package-store/service.mjs";

type CatalogRouteOptions = {
    packsDirectory: string;
    publicBaseUrl: string;
    generatedMapCacheDirectory?: string;
    fetchImpl?: typeof fetch;
    outboundHttpTimeoutMs?: number;
};

export function registerCatalogRoutes(
    app: FastifyInstance,
    options: CatalogRouteOptions,
) {
    registerPackageCatalogRoutes(app, {
        ...options,
        routePrefixes: ["", "/api/v1"],
    });
}

import "dotenv/config";
import Fastify from "fastify";
import { fileURLToPath } from "node:url";
import path from "node:path";
import { registerPackageCatalogRoutes } from "../../shared/package-store/service.mjs";
import { registerApiSecurityHeaders } from "../../shared/package-store/securityHeaders.mjs";
import {
  loadPackageStoreEnv,
  registerPackageStoreCors,
  registerPackageStoreErrorHandling,
} from "./runtime.js";

type BuildAppOverrides = {
  cacheDirectory?: string;
  environment?: NodeJS.ProcessEnv;
  fetchImpl?: typeof fetch;
  packageDirectory?: string;
  publicBaseUrl?: string;
};

export function resolveDefaultPackageDirectory(runtimeCwd: string = process.cwd()): string {
  return path.resolve(
    runtimeCwd,
    path.basename(runtimeCwd) == "Insight Package Store"
      ? "packages"
      : "Insight Package Store/packages",
  );
}

export function buildApp(overrides: BuildAppOverrides = {}) {
  const env = loadPackageStoreEnv(overrides.environment ?? process.env);
  const app = Fastify({ logger: true, trustProxy: true });
  const packageDirectory = overrides.packageDirectory
    ?? env.packsDirectory;
  const publicBaseUrl = overrides.publicBaseUrl
    ?? env.publicBaseUrl;
  const cacheDirectory = overrides.cacheDirectory
    ?? path.resolve(packageDirectory, "_generated_map_overlays");
  const fetchImpl = overrides.fetchImpl ?? fetch;

  registerPackageStoreCors(app, env.corsAllowedOrigins);
  registerApiSecurityHeaders(app);
  registerPackageStoreErrorHandling(app);
  registerPackageCatalogRoutes(app, {
    packsDirectory: packageDirectory,
    publicBaseUrl,
    generatedMapCacheDirectory: cacheDirectory,
    fetchImpl,
    outboundHttpTimeoutMs: env.outboundHttpTimeoutMs,
  });

  return { app, host: env.host, port: env.port, env };
}

const currentFilePath = fileURLToPath(import.meta.url);
const invokedFilePath = process.argv[1] ? path.resolve(process.argv[1]) : "";

if (invokedFilePath === currentFilePath) {
  const { app, host, port } = buildApp();
  await app.listen({ port, host });
}

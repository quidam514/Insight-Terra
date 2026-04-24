import path from "node:path";
import cors from "@fastify/cors";
import type { FastifyInstance } from "fastify";
import { z } from "zod";
import { PackageStoreHttpError } from "../../shared/package-store/http.mjs";

const envSchema = z.object({
  NODE_ENV: z.enum(["development", "test", "production"]).default("development"),
  HOST: z.string().trim().min(1).default("0.0.0.0"),
  PORT: z.coerce.number().int().positive().default(8080),
  PACKS_DIR: z.string().trim().min(1).optional(),
  PACK_STORE_PUBLIC_BASE_URL: z.string().trim().url().optional(),
  CORS_ALLOWED_ORIGINS: z.string().trim().optional(),
  OUTBOUND_HTTP_TIMEOUT_MS: z.coerce.number().int().positive().default(15_000),
});

export function loadPackageStoreEnv(
  environment: NodeJS.ProcessEnv = process.env,
  runtimeCwd: string = process.cwd(),
) {
  const parsed = envSchema.parse(environment);
  const defaultPacksDirectory = path.resolve(
    runtimeCwd,
    path.basename(runtimeCwd) == "Insight Package Store"
      ? "packages"
      : "Insight Package Store/packages",
  );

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
    publicBaseUrl: parsed.PACK_STORE_PUBLIC_BASE_URL
      ?? `http://${parsed.HOST === "0.0.0.0" ? "localhost" : parsed.HOST}:${parsed.PORT}`,
    corsAllowedOrigins: parseCorsAllowedOrigins(parsed.CORS_ALLOWED_ORIGINS),
    outboundHttpTimeoutMs: parsed.OUTBOUND_HTTP_TIMEOUT_MS,
  };
}

export async function registerPackageStoreCors(
  app: FastifyInstance,
  allowedOrigins: readonly string[],
) {
  if (allowedOrigins.length == 0) {
    return;
  }

  const allowedOriginSet = new Set(allowedOrigins);
  await app.register(cors, {
    origin(origin, callback) {
      if (!origin) {
        callback(null, false);
        return;
      }

      callback(null, allowedOriginSet.has(origin));
    },
  });
}

export async function registerPackageStoreErrorHandling(app: FastifyInstance) {
  app.setErrorHandler((error, request, reply) => {
    const normalized = normalizeError(error);
    if (normalized.statusCode >= 500) {
      request.log.error({ err: error }, normalized.message);
    }

    void reply.status(normalized.statusCode).send({
      error: {
        code: normalized.code,
        message: normalized.message,
      },
    });
  });

  app.setNotFoundHandler((_request, reply) => {
    void reply.status(404).send({
      error: {
        code: "not_found",
        message: "Route not found.",
      },
    });
  });
}

function parseCorsAllowedOrigins(value: string | undefined): readonly string[] {
  if (!value) {
    return [];
  }

  return value
    .split(",")
    .map((origin) => origin.trim())
    .filter((origin) => origin.length > 0);
}

function normalizeError(error: unknown): {
  statusCode: number;
  code: string;
  message: string;
} {
  if (error instanceof PackageStoreHttpError) {
    return {
      statusCode: error.statusCode,
      code: error.errorCode,
      message: error.message,
    };
  }

  const statusCode = typeof (error as { statusCode?: unknown })?.statusCode == "number"
    ? (error as { statusCode: number }).statusCode
    : 500;
  if (statusCode >= 400 && statusCode < 500) {
    return {
      statusCode,
      code: statusCode === 404 ? "not_found" : "invalid_request",
      message: normalizeClientErrorMessage(error),
    };
  }

  return {
    statusCode: 500,
    code: "internal_error",
    message: "Internal server error.",
  };
}

function normalizeClientErrorMessage(error: unknown): string {
  const code = typeof (error as { code?: unknown })?.code == "string"
    ? (error as { code: string }).code
    : "";
  if (code === "FST_ERR_CTP_INVALID_JSON_BODY") {
    return "Request body must be valid JSON.";
  }

  const message = typeof (error as { message?: unknown })?.message == "string"
    ? (error as { message: string }).message.trim()
    : "";
  return message.length > 0
    ? message.replace(/'application\/json'/g, "application/json")
    : "Request payload is invalid.";
}

import type { FastifyInstance } from "fastify";
import { PackageStoreHttpError } from "../../../shared/package-store/http.mjs";

export async function registerBackendErrorHandling(app: FastifyInstance) {
    app.setErrorHandler((error, request, reply) => {
        const normalized = normalizeBackendError(error);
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

function normalizeBackendError(error: unknown): {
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

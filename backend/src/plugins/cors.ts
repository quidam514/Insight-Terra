import cors from "@fastify/cors";
import type { FastifyInstance } from "fastify";

type BackendCorsOptions = {
    allowedOrigins: readonly string[];
};

export async function registerBackendCors(
    app: FastifyInstance,
    options: BackendCorsOptions,
) {
    if (options.allowedOrigins.length == 0) {
        return;
    }

    const allowedOrigins = new Set(options.allowedOrigins);
    await app.register(cors, {
        origin(origin, callback) {
            if (!origin) {
                callback(null, false);
                return;
            }
            callback(null, allowedOrigins.has(origin));
        },
    });
}

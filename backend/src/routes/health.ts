import type { FastifyInstance } from "fastify";

export async function registerHealthRoutes(app: FastifyInstance) {
    const healthPayload = {
        status: "ok",
        service: "insight-terra-backend",
        apiVersion: "v1",
    };

    app.get("/health", async () => healthPayload);

    app.get("/api/v1/health", async () => healthPayload);
}

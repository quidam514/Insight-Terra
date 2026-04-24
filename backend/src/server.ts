import path from "node:path";
import { fileURLToPath } from "node:url";
import { buildBackendApp } from "./app.js";

const currentFilePath = fileURLToPath(import.meta.url);
const invokedFilePath = process.argv[1] ? path.resolve(process.argv[1]) : "";

if (invokedFilePath === currentFilePath) {
    const { app, env } = buildBackendApp();
    await app.listen({
        host: env.host,
        port: env.port,
    });
}

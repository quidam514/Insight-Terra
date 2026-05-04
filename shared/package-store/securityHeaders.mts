type ReplyWithHeaders = {
    header: (name: string, value: string) => unknown;
};

type AppWithOnRequestHook = {
    addHook: (
        name: "onRequest",
        handler: (request: unknown, reply: ReplyWithHeaders, done: () => void) => void,
    ) => unknown;
};

export function registerApiSecurityHeaders(app: AppWithOnRequestHook) {
    app.addHook("onRequest", (_request, reply, done) => {
        reply.header("X-Content-Type-Options", "nosniff");
        reply.header("Referrer-Policy", "no-referrer");
        reply.header("X-Frame-Options", "DENY");
        done();
    });
}

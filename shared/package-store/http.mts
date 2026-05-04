export class PackageStoreHttpError extends Error {
    readonly statusCode: number;
    readonly errorCode: string;

    constructor(
        statusCode: number,
        errorCode: string,
        message: string,
        options?: { cause?: unknown },
    ) {
        super(message, options);
        this.name = "PackageStoreHttpError";
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }
}

export function invalidRequest(message: string): PackageStoreHttpError {
    return new PackageStoreHttpError(400, "invalid_request", message);
}

export function notFound(message: string): PackageStoreHttpError {
    return new PackageStoreHttpError(404, "not_found", message);
}

export function unsupportedOperation(message: string): PackageStoreHttpError {
    return new PackageStoreHttpError(409, "unsupported_operation", message);
}

export function tooManyRequests(message: string): PackageStoreHttpError {
    return new PackageStoreHttpError(429, "rate_limited", message);
}

export function upstreamUnavailable(
    message: string,
    cause?: unknown,
): PackageStoreHttpError {
    return new PackageStoreHttpError(502, "upstream_unavailable", message, { cause });
}

import {
    PackageStoreHttpError,
    upstreamUnavailable,
} from "../http.mjs";

type FetchLike = (input: string, init?: RequestInit) => Promise<Response>;

type FetchPolicyOptions = {
    accept: string;
    failureMessage: string;
    fetchImpl?: FetchLike;
    timeoutMs?: number;
};

const defaultTimeoutMs = 15_000;
const defaultMaxAttempts = 2;
const retryDelayMs = 150;

class FetchAttemptError extends Error {
    readonly retryable: boolean;

    constructor(message: string, retryable: boolean, options?: { cause?: unknown }) {
        super(message, options);
        this.name = "FetchAttemptError";
        this.retryable = retryable;
    }
}

export async function fetchJsonWithPolicy<T>(
    url: string,
    options: FetchPolicyOptions,
): Promise<T> {
    const response = await fetchWithPolicy(url, options);

    try {
        return await response.json() as T;
    } catch (error) {
        throw upstreamUnavailable(options.failureMessage, error);
    }
}

export async function fetchTextWithPolicy(
    url: string,
    options: FetchPolicyOptions,
): Promise<string> {
    const response = await fetchWithPolicy(url, options);

    try {
        return await response.text();
    } catch (error) {
        throw upstreamUnavailable(options.failureMessage, error);
    }
}

async function fetchWithPolicy(
    url: string,
    options: FetchPolicyOptions,
): Promise<Response> {
    const fetchImpl = options.fetchImpl ?? fetch;
    const timeoutMs = options.timeoutMs ?? defaultTimeoutMs;
    let lastError: unknown;

    for (let attempt = 1; attempt <= defaultMaxAttempts; attempt += 1) {
        try {
            const response = await fetchImpl(url, {
                headers: {
                    accept: options.accept,
                },
                signal: AbortSignal.timeout(timeoutMs),
            });
            if (!response.ok) {
                await response.body?.cancel();
                throw new FetchAttemptError(
                    `Upstream request failed with HTTP ${response.status}.`,
                    response.status === 429 || response.status >= 500,
                );
            }
            return response;
        } catch (error) {
            if (error instanceof PackageStoreHttpError) {
                throw error;
            }

            lastError = error;
            const retryable = isRetryableFetchError(error);
            if (!retryable || attempt === defaultMaxAttempts) {
                break;
            }
            await delay(retryDelayMs * attempt);
        }
    }

    throw upstreamUnavailable(options.failureMessage, lastError);
}

function isRetryableFetchError(error: unknown): boolean {
    if (error instanceof FetchAttemptError) {
        return error.retryable;
    }
    if (error instanceof Error && (error.name === "TimeoutError" || error.name === "AbortError")) {
        return true;
    }
    return true;
}

function delay(milliseconds: number): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, milliseconds));
}

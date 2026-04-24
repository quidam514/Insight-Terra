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

    try {
        const response = await fetchImpl(url, {
            headers: {
                accept: options.accept,
            },
            signal: AbortSignal.timeout(timeoutMs),
        });
        if (!response.ok) {
            throw upstreamUnavailable(options.failureMessage);
        }
        return response;
    } catch (error) {
        if (error instanceof PackageStoreHttpError) {
            throw error;
        }
        if (error instanceof Error && (error.name === "TimeoutError" || error.name === "AbortError")) {
            throw upstreamUnavailable(options.failureMessage, error);
        }
        throw upstreamUnavailable(options.failureMessage, error);
    }
}

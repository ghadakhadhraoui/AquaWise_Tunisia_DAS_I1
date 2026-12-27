import { token } from '../core/login';
import type { EndpointState, FetchOutcome, FetchResult, Freshness } from './monitoring.models';

/**
 * Matches application/json and vendor types such as
 * application/vnd.spring-boot.actuator.v3+json (what Actuator really sends).
 */
const JSON_CONTENT_TYPE = /^application\/(?:[\w.-]+\+)?json(?:\s*;|$)/i;

export const ACTUATOR_ACCEPT = 'application/vnd.spring-boot.actuator.v3+json, application/json';

export function isJsonContentType(contentType: string | null): boolean {
  return contentType !== null && JSON_CONTENT_TYPE.test(contentType.trim());
}

export interface RequestOptions {
  readonly accept: string;
  readonly timeoutMs: number;
  /** Cancels the request when the owning component is destroyed. */
  readonly signal?: AbortSignal;
}

export interface JsonRequestOptions extends RequestOptions {
  /**
   * Accept a JSON body even with an error status. Actuator health answers 503 with
   * {"status":"DOWN"}: that is valid health data, not a transport failure.
   */
  readonly acceptErrorStatusBody?: boolean;
}

interface RawResponse {
  readonly url: string;
  readonly status: number | null;
  readonly contentType: string | null;
  readonly body: string;
  readonly durationMs: number;
  readonly failure: { outcome: FetchOutcome; message: string } | null;
}

async function send(url: string, options: RequestOptions): Promise<RawResponse> {
  const started = performance.now();
  const timeout = AbortSignal.timeout(options.timeoutMs);
  const signal = options.signal ? AbortSignal.any([timeout, options.signal]) : timeout;
  try {
    const response = await fetch(url, {
      cache: 'no-store',
      headers: { Accept: options.accept, ...(url.startsWith('/api/') && token() ? {Authorization: 'Bearer ' + token()} : {}) },
      signal,
    });
    const body = await response.text();
    return {
      url,
      status: response.status,
      contentType: response.headers.get('content-type'),
      body,
      durationMs: performance.now() - started,
      failure: null,
    };
  } catch (error) {
    const name = error instanceof DOMException ? error.name : '';
    const failure =
      name === 'TimeoutError'
        ? {
            outcome: 'timeout' as const,
            message: `No response within ${options.timeoutMs / 1000} s`,
          }
        : name === 'AbortError'
          ? { outcome: 'aborted' as const, message: 'Request cancelled' }
          : { outcome: 'network' as const, message: 'The development server could not be reached' };
    return {
      url,
      status: null,
      contentType: null,
      body: '',
      durationMs: performance.now() - started,
      failure,
    };
  }
}

function result<T>(
  raw: RawResponse,
  outcome: FetchOutcome,
  data: T | null,
  error: string | null,
): FetchResult<T> {
  return {
    url: raw.url,
    ok: outcome === 'ok',
    outcome,
    data,
    rawBody: raw.body,
    status: raw.status,
    contentType: raw.contentType,
    durationMs: Math.round(raw.durationMs),
    fetchedAt: Date.now(),
    error,
  };
}

/** Explains a non-successful status. The dev proxy answers 5xx with an empty body when nothing is listening. */
function classifyStatus(raw: RawResponse): { outcome: FetchOutcome; message: string } {
  const status = raw.status ?? 0;
  if (status >= 500 && raw.body.trim() === '' && !isJsonContentType(raw.contentType)) {
    return {
      outcome: 'proxy-unavailable',
      message: `Service not reachable (dev proxy returned HTTP ${status})`,
    };
  }
  return { outcome: 'http-error', message: `HTTP ${status}` };
}

/** Reads a plain-text endpoint such as /hello. Same success rule as the original page. */
export async function requestText(
  url: string,
  options: RequestOptions,
  expectedMediaType = 'text/plain',
): Promise<FetchResult<string>> {
  const raw = await send(url, options);
  if (raw.failure) {
    return result<string>(raw, raw.failure.outcome, null, raw.failure.message);
  }
  if (raw.status === null || raw.status < 200 || raw.status > 299) {
    const failure = classifyStatus(raw);
    return result<string>(raw, failure.outcome, null, failure.message);
  }
  if (!raw.contentType?.startsWith(expectedMediaType)) {
    return result<string>(
      raw,
      'unexpected-content',
      null,
      `Expected ${expectedMediaType}, received ${raw.contentType ?? 'no content type'}`,
    );
  }
  return result(raw, 'ok', raw.body, null);
}

/** Reads a JSON endpoint, accepting vendor JSON content types. */
export async function requestJson<T>(
  url: string,
  options: JsonRequestOptions,
): Promise<FetchResult<T>> {
  const raw = await send(url, options);
  if (raw.failure) {
    return result<T>(raw, raw.failure.outcome, null, raw.failure.message);
  }
  const success = raw.status !== null && raw.status >= 200 && raw.status <= 299;
  const json = isJsonContentType(raw.contentType);

  if (!success && !(json && options.acceptErrorStatusBody)) {
    const failure = classifyStatus(raw);
    return result<T>(raw, failure.outcome, null, failure.message);
  }
  if (!json) {
    const hint = raw.contentType?.startsWith('text/html')
      ? ' — probably no proxy route; restart ng serve after editing proxy.conf.json'
      : '';
    return result<T>(
      raw,
      'unexpected-content',
      null,
      `Expected JSON, received ${raw.contentType ?? 'no content type'}${hint}`,
    );
  }
  try {
    return result(raw, 'ok', JSON.parse(raw.body) as T, null);
  } catch {
    return result<T>(raw, 'invalid-json', null, 'The response body is not valid JSON');
  }
}

// ---------------------------------------------------------------------------
// Endpoint state helpers
// ---------------------------------------------------------------------------

export function emptyEndpoint<T>(): EndpointState<T> {
  return { latest: null, lastSuccess: null, loading: false };
}

export function markLoading<T>(state: EndpointState<T>): EndpointState<T> {
  return { ...state, loading: true };
}

/** Records a new attempt. A failure never erases the last success; it makes it stale. */
export function applyResult<T>(state: EndpointState<T>, latest: FetchResult<T>): EndpointState<T> {
  if (latest.outcome === 'aborted') {
    return { ...state, loading: false };
  }
  return { latest, lastSuccess: latest.ok ? latest : state.lastSuccess, loading: false };
}

export function freshness(state: EndpointState<unknown>): Freshness {
  if (!state.latest) return 'pending';
  if (state.latest.ok) return 'current';
  return state.lastSuccess ? 'stale' : 'failed';
}

/** Data that may be displayed: current if available, otherwise the explicitly stale last success. */
export function displayData<T>(state: EndpointState<T>): T | null {
  return state.lastSuccess?.data ?? null;
}

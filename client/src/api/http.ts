// One way to call our own server and read its errors (ADR-0002: no React here, tested with `node --test` and a
// fake `fetch`). Every endpoint helper goes through `request`, so every screen sees the same `ApiError`.

export type FetchFn = (url: string, init?: RequestInit) => Promise<Response>;

/** A failed call: the HTTP status (0 when the server was not reached), a code to branch on, and a message. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  /** The fields the server named as wrong; empty unless it sent `fields`. */
  readonly fields: string[];

  constructor(status: number, code: string, message: string, fields: string[] = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

/** `baseUrl` + `path` with exactly one slash between them. */
function joinUrl(baseUrl: string, path: string): string {
  return `${baseUrl.replace(/\/+$/, '')}/${path.replace(/^\/+/, '')}`;
}

function isStringArray(v: unknown): v is string[] {
  return Array.isArray(v) && v.every((s) => typeof s === 'string');
}

/** The contract's `Error` (`code` and `message` strings) as an `ApiError`, else a plain `HTTP_<status>` one. */
async function toApiError(r: Response): Promise<ApiError> {
  let body: unknown;
  try {
    body = JSON.parse(await r.text());
  } catch {
    body = undefined;
  }
  const o = body as Record<string, unknown> | null | undefined;
  if (typeof o === 'object' && o !== null && !Array.isArray(o) && typeof o.code === 'string' && typeof o.message === 'string') {
    return new ApiError(r.status, o.code, o.message, isStringArray(o.fields) ? o.fields : []);
  }
  return new ApiError(r.status, `HTTP_${r.status}`, `The server answered HTTP ${r.status}`);
}

/**
 * Calls `method path` on the server. Sends `body` as JSON when given. Returns the parsed JSON of a 2xx answer, or
 * `undefined` for 204 or an empty body; throws `ApiError` otherwise (status 0, code `NETWORK` when `fetchFn`
 * rejects or a 2xx body cannot be read in full). No retries, no timers.
 */
export async function request(
  baseUrl: string,
  method: string,
  path: string,
  body?: unknown,
  fetchFn: FetchFn = fetch,
): Promise<unknown> {
  const init: RequestInit = { method };
  if (body !== undefined) {
    init.headers = { 'content-type': 'application/json' };
    init.body = JSON.stringify(body);
  }
  let r: Response;
  try {
    r = await fetchFn(joinUrl(baseUrl, path), init);
  } catch (e) {
    throw new ApiError(0, 'NETWORK', `The server could not be reached: ${e instanceof Error ? e.message : String(e)}`);
  }
  if (!r.ok) throw await toApiError(r);
  if (r.status === 204) return undefined;
  let text: string;
  try {
    text = await r.text();
  } catch (e) {
    // The answer started but was not fully received: as unreachable as a rejected fetch.
    throw new ApiError(0, 'NETWORK', `The server's answer was cut off: ${e instanceof Error ? e.message : String(e)}`);
  }
  if (text.trim() === '') return undefined;
  try {
    return JSON.parse(text);
  } catch {
    throw new ApiError(r.status, 'BAD_JSON', `The server answered HTTP ${r.status} with a body that is not JSON`);
  }
}

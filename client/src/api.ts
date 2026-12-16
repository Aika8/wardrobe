// Calls to our own server (ADR-0002: no React here, tested with `node --test` and a fake `fetch`).
// The server decides which status changes are allowed; this file only asks and reads the answer.
import { ApiError, type FetchFn, request } from './api/http.ts';
import { type Item, type ItemStatus, parseItem } from './items.ts';

/** The server's `Error.message` when the body is the contract's `Error`, else a short HTTP line. */
export async function errorMessage(r: Response): Promise<string> {
  try {
    const body = (await r.json()) as Record<string, unknown> | null;
    if (typeof body?.message === 'string' && body.message.length > 0) return body.message;
  } catch {
    // not JSON: fall through to the status line
  }
  return `HTTP ${r.status}`;
}

/**
 * `request` from `api/http.ts`, but an answer without the contract's `Error` keeps the short `HTTP <n>` message these
 * calls always had (the code stays `HTTP_<n>`), so a screen that shows the message shows the same text as before.
 */
export async function requestKeepingHttpLine(
  baseUrl: string,
  method: string,
  path: string,
  body?: unknown,
  fetchFn: FetchFn = fetch,
): Promise<unknown> {
  try {
    return await request(baseUrl, method, path, body, fetchFn);
  } catch (e) {
    if (e instanceof ApiError && e.code === `HTTP_${e.status}`) {
      throw new ApiError(e.status, e.code, `HTTP ${e.status}`, e.fields);
    }
    throw e;
  }
}

/**
 * `PUT /items/{id}/status`: moves one item to `status`. Returns the item as the server now has it, or throws an
 * `ApiError` whose message is the server's `Error.message` as is (a refused change leaves the item as it was).
 */
export async function changeStatus(
  baseUrl: string,
  id: string,
  status: ItemStatus,
  fetchFn: FetchFn = fetch,
): Promise<Item> {
  return parseItem(await requestKeepingHttpLine(baseUrl, 'PUT', `/items/${encodeURIComponent(id)}/status`, { status }, fetchFn));
}

// Item endpoints of our own server, on top of the one HTTP helper (`http.ts`). Parsing is `items.ts`'s.
import { type Item, parseItems } from '../items.ts';
import { type FetchFn, request } from './http.ts';

/**
 * What to ask `GET /items` for. Every field is optional; the server's `ItemQuery` decides what each one means
 * (WR-113), so the client neither checks the enum words nor trims or splits `q`.
 */
export type ItemFilter = {
  status?: string;
  types?: string[];
  colours?: string[];
  seasons?: string[];
  q?: string;
};

/** The query string of `filter`: one parameter per value (never comma-joined), empty values left out. */
function itemsQuery(filter: ItemFilter | undefined): string {
  const params = new URLSearchParams();
  if (filter) {
    if (filter.status !== undefined && filter.status.trim() !== '') params.append('status', filter.status);
    for (const t of filter.types ?? []) params.append('type', t);
    for (const c of filter.colours ?? []) params.append('colour', c);
    for (const s of filter.seasons ?? []) params.append('season', s);
    if (filter.q !== undefined && filter.q.trim() !== '') params.append('q', filter.q);
  }
  const query = params.toString();
  return query === '' ? '' : `?${query}`;
}

/** `GET /items`: every item, or those `filter` asks for, read by `parseItems` (throws on a shape the contract does not allow). */
export async function listItems(baseUrl: string, fetchFn: FetchFn = fetch, filter?: ItemFilter): Promise<Item[]> {
  return parseItems(await request(baseUrl, 'GET', `/items${itemsQuery(filter)}`, undefined, fetchFn));
}

/** `GET /items/{id}`: one item, read by `parseItems` (throws on a shape the contract does not allow). */
export async function getItem(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Item> {
  const body = await request(baseUrl, 'GET', `/items/${encodeURIComponent(id)}`, undefined, fetchFn);
  return parseItems([body])[0]!;
}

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
  return oneItem(await request(baseUrl, 'GET', `/items/${encodeURIComponent(id)}`, undefined, fetchFn));
}

/**
 * `NewItem` of the contract: a card to add. Every field is optional and may be `null`; what is missing is the
 * server's to decide (`INCOMPLETE_CARD`), never pre-checked here.
 */
export type NewItem = {
  name?: string | null;
  type?: string | null;
  colour?: string | null;
  pattern?: string | null;
  fabric?: string | null;
  seasons?: string[] | null;
  formality?: string | null;
};

/**
 * `CardFields` of the contract: the whole card, for `PUT /items/{id}/card`. Every field is required; whether the card
 * is complete is the server's to decide (`INCOMPLETE_CARD`).
 */
export type CardFields = {
  name: string;
  type: string;
  colour: string;
  pattern: string;
  fabric: string;
  seasons: string[];
  formality: string;
};

/** One item of an answer, read by `parseItems` (throws on a shape the contract does not allow). */
function oneItem(body: unknown): Item {
  return parseItems([body])[0]!;
}

/** `POST /items`: adds `card` as a new item and returns it. An incomplete card is an `ApiError` `INCOMPLETE_CARD` with `fields`. */
export async function addItem(baseUrl: string, card: NewItem, fetchFn: FetchFn = fetch): Promise<Item> {
  return oneItem(await request(baseUrl, 'POST', '/items', card, fetchFn));
}

/** `PUT /items/{id}/card`: replaces the item's card; same id and status. An incomplete card is an `ApiError` `INCOMPLETE_CARD`. */
export async function editCard(baseUrl: string, id: string, card: CardFields, fetchFn: FetchFn = fetch): Promise<Item> {
  return oneItem(await request(baseUrl, 'PUT', `/items/${encodeURIComponent(id)}/card`, card, fetchFn));
}

/** `POST /items/{id}/archive`: moves the item to the archive; it keeps its status. No request body. */
export async function archiveItem(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Item> {
  return oneItem(await request(baseUrl, 'POST', `/items/${encodeURIComponent(id)}/archive`, undefined, fetchFn));
}

/** `GET /archive`: the archived items, oldest archiving first. */
export async function listArchive(baseUrl: string, fetchFn: FetchFn = fetch): Promise<Item[]> {
  return parseItems(await request(baseUrl, 'GET', '/archive', undefined, fetchFn));
}

/** `POST /archive/{id}/restore`: brings an archived item back with the status it had. No request body. */
export async function restoreItem(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Item> {
  return oneItem(await request(baseUrl, 'POST', `/archive/${encodeURIComponent(id)}/restore`, undefined, fetchFn));
}

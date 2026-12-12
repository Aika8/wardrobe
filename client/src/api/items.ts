// Item endpoints of our own server, on top of the one HTTP helper (`http.ts`). Parsing is `items.ts`'s.
import { type Item, parseItems } from '../items.ts';
import { type FetchFn, request } from './http.ts';

/** `GET /items`: every item, read by `parseItems` (throws on a shape the contract does not allow). */
export async function listItems(baseUrl: string, fetchFn: FetchFn = fetch): Promise<Item[]> {
  return parseItems(await request(baseUrl, 'GET', '/items', undefined, fetchFn));
}

/** `GET /items/{id}`: one item, read by `parseItems` (throws on a shape the contract does not allow). */
export async function getItem(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Item> {
  const body = await request(baseUrl, 'GET', `/items/${encodeURIComponent(id)}`, undefined, fetchFn);
  return parseItems([body])[0]!;
}

// Collection endpoints of our own server, on top of the one HTTP helper (`http.ts`). Parsing is `collections.ts`'s
// (items inside it are read by `parseItems` of `items.ts`).
import { type Collection, type CollectionSummary, parseCollection, parseCollectionSummaries } from '../collections.ts';
import { type FetchFn, request } from './http.ts';

/** `GET /collections`: every collection with its count and up to 4 preview items. */
export async function listCollections(baseUrl: string, fetchFn: FetchFn = fetch): Promise<CollectionSummary[]> {
  return parseCollectionSummaries(await request(baseUrl, 'GET', '/collections', undefined, fetchFn));
}

/** `GET /collections/{id}`: one collection with its items; an unknown id throws `ApiError` code `UNKNOWN_COLLECTION`. */
export async function getCollection(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Collection> {
  return parseCollection(await request(baseUrl, 'GET', `/collections/${encodeURIComponent(id)}`, undefined, fetchFn));
}

/**
 * `POST /collections` with `{name}`: the new, empty collection. The server trims and checks the name; a name another
 * collection has throws `ApiError` code `DUPLICATE_NAME` (409), a name it refuses throws code `BAD_REQUEST` (400).
 */
export async function createCollection(baseUrl: string, name: string, fetchFn: FetchFn = fetch): Promise<Collection> {
  return parseCollection(await request(baseUrl, 'POST', '/collections', { name }, fetchFn));
}

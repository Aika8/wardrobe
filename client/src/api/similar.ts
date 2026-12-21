// `GET /items/{id}/similar` of our own server (WR-158; the rule is the server's, WR-157 / WR-068's `Similar.to`), on
// top of the one HTTP helper (`http.ts`). The client only words the server's number: it never decides what is
// similar. Items are read by `parseItems` (no second item parser).
import { type Item, parseItems } from '../items.ts';
import { plural } from '../plural.ts';
import { type FetchFn, request } from './http.ts';

/** `OwnedLike` of the contract. */
export type OwnedLike = { known: boolean; count: number; items: Item[] };

/** Reads an `OwnedLike`. Throws on a shape the contract does not allow. */
export function parseOwnedLike(body: unknown): OwnedLike {
  const where = 'ownedLike';
  if (typeof body !== 'object' || body === null || Array.isArray(body)) throw new Error(`${where}: not an object`);
  const o = body as Record<string, unknown>;
  for (const k of Object.keys(o)) {
    if (!['known', 'count', 'items'].includes(k)) throw new Error(`${where}: unexpected field '${k}'`);
  }
  if (typeof o.known !== 'boolean') throw new Error(`${where}: 'known' is not a boolean`);
  const count = o.count;
  if (typeof count !== 'number' || !Number.isSafeInteger(count) || count < 0) {
    throw new Error(`${where}: 'count' is not a whole number from 0 up`);
  }
  return { known: o.known, count, items: parseItems(o.items) };
}

/** `GET /items/{id}/similar`: the other owned items the server finds like this one. */
export async function getSimilar(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<OwnedLike> {
  return parseOwnedLike(await request(baseUrl, 'GET', `/items/${encodeURIComponent(id)}/similar`, undefined, fetchFn));
}

/**
 * The sentence for the server's answer: `null` when the server cannot vouch (`known` false) or found none, else
 * «У тебя уже есть 1 похожая вещь» / «… 2 похожие вещи» / «… 5 похожих вещей». Words only.
 */
export function similarText(answer: Pick<OwnedLike, 'known' | 'count'>): string | null {
  if (!answer.known || answer.count === 0) return null;
  const n = answer.count;
  return `У тебя уже есть ${n} ${plural(n, 'похожая вещь', 'похожие вещи', 'похожих вещей')}`;
}

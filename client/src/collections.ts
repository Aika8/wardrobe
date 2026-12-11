// Collections («подборки») as the server sends them, and what `CollectionCard` shows of one (ADR-0002: no React
// here, tested with `node --test`). The server decides what a collection holds and how many; this file only reads
// its answer and lays it out for the 2×2 collage of the mockup «Шкаф».
import { type Item, parseItems } from './items.ts';
import { itemsCount } from './plural.ts';

/** One element of `GET /collections` (`CollectionSummary` in `api/openapi.yaml`). */
export type CollectionSummary = {
  id: string;
  name: string;
  /** How many items the collection holds, counted by the server. */
  count: number;
  /** The first (at most) 4 items, in collection order. */
  preview: Item[];
};

/** A collection with its items (`Collection` in `api/openapi.yaml`). */
export type Collection = {
  id: string;
  name: string;
  items: Item[];
};

/** What `CollectionCard` draws: up to 4 thumbs, or 3 thumbs and «+N» in the fourth cell. */
export type CollectionCardView = {
  id: string;
  name: string;
  /** «17 вещей». */
  countText: string;
  thumbs: Item[];
  /** «+14» in the fourth cell when the collection holds more than 4 items; otherwise null. */
  more: string | null;
};

/** The collage has 4 cells. */
const CELLS = 4;
/** A cell that `more` takes is not a thumb. */
const THUMBS_WITH_MORE = CELLS - 1;
/** The contract's `maxItems` of `preview`. */
const MAX_PREVIEW = 4;

function asObject(raw: unknown, where: string): Record<string, unknown> {
  if (typeof raw !== 'object' || raw === null || Array.isArray(raw)) throw new Error(`${where}: expected an object`);
  return raw as Record<string, unknown>;
}

function nonEmptyString(o: Record<string, unknown>, key: string, where: string): string {
  const v = o[key];
  if (typeof v !== 'string' || v === '') throw new Error(`${where}: '${key}' is not a non-empty string`);
  return v;
}

/** Reads one `CollectionSummary`. Throws on a shape the contract does not allow. */
export function parseCollectionSummary(raw: unknown, where = 'collection'): CollectionSummary {
  const o = asObject(raw, where);
  const id = nonEmptyString(o, 'id', where);
  const name = nonEmptyString(o, 'name', where);
  const count = o.count;
  if (typeof count !== 'number' || !Number.isSafeInteger(count) || count < 0) {
    throw new Error(`${where}: 'count' is not a whole number from 0 up`);
  }
  if (!Array.isArray(o.preview)) throw new Error(`${where}: 'preview' is not a list`);
  if (o.preview.length > MAX_PREVIEW) throw new Error(`${where}: 'preview' has more than ${MAX_PREVIEW} items`);
  if (o.preview.length > count) throw new Error(`${where}: 'preview' has more items than 'count'`);
  return { id, name, count, preview: parseItems(o.preview) };
}

/** Reads `GET /collections`. Throws on a shape the contract does not allow. */
export function parseCollectionSummaries(body: unknown): CollectionSummary[] {
  if (!Array.isArray(body)) throw new Error('collections: expected an array');
  return body.map((c, i) => parseCollectionSummary(c, `collection ${i}`));
}

/** Reads one `Collection` (`GET /collections/{id}`, `POST /collections`). Throws on a shape the contract does not allow. */
export function parseCollection(body: unknown, where = 'collection'): Collection {
  const o = asObject(body, where);
  const id = nonEmptyString(o, 'id', where);
  const name = nonEmptyString(o, 'name', where);
  if (!Array.isArray(o.items)) throw new Error(`${where}: 'items' is not a list`);
  return { id, name, items: parseItems(o.items) };
}

/**
 * The card of a collection. `count` is the server's, never the length of `preview`: up to 4 items, every preview item
 * is a thumb and `more` is null; above 4, the first 3 are thumbs and the fourth cell says `+(count − 3)`.
 */
export function collectionCard(c: CollectionSummary): CollectionCardView {
  const overflow = c.count > CELLS;
  return {
    id: c.id,
    name: c.name,
    countText: itemsCount(c.count),
    thumbs: overflow ? c.preview.slice(0, THUMBS_WITH_MORE) : c.preview.slice(),
    more: overflow ? `+${c.count - THUMBS_WITH_MORE}` : null,
  };
}

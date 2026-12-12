// The wear log and the wear statistics of our own server (WR-082, WR-083, WR-084, WR-086), on top of the one HTTP
// helper (`http.ts`). The server counts every number; this file only asks and reads the answer. Items are read by
// `parseItem` of `items.ts` (no second item parser); every other part of a body the contract does not allow throws.
// `lastWorn`, `daysSinceLastWorn`, `tenge` and `perWear` stay `null` when the server sends `null`: unknown is never 0
// (intent 01, invariant 5). Dates are ISO `YYYY-MM-DD` strings, passed to the server unchanged.
import { type Item, parseItem } from '../items.ts';
import { type ItemType, TYPE_LABEL } from '../labels.ts';
import { type FetchFn, request } from './http.ts';

export type WearEvent = { on: string; items: string[] };

export type ItemWear = {
  item: Item;
  timesWorn: number;
  /** The last day worn in the period; `null` when never worn in it. */
  lastWorn: string | null;
  /** Days from `lastWorn` to the period's end; `null` when never worn in it. */
  daysSinceLastWorn: number | null;
};

export type WearStats = { from: string | null; to: string; items: ItemWear[] };
export type ForgottenItems = { to: string; days: number; items: ItemWear[] };

export type TypeMostWorn = { type: ItemType; item: ItemWear };
export type MostWorn = { to: string; types: TypeMostWorn[] };

export type ItemCostPerWear = {
  itemId: string;
  /** The price in whole tenge; `null` when no price was ever set. */
  tenge: number | null;
  timesWorn: number;
  /** `tenge / timesWorn`, rounded by the server; `null` when the price is unknown or the item was never worn. */
  perWear: number | null;
};
export type CostPerWear = { to: string; items: ItemCostPerWear[] };

/** The period of `/wear`, `/stats/wear` and `/stats/most-worn`; each end is sent only when given. */
export type Period = { from?: string; to?: string };

const MAX_TENGE = 100_000_000;

// ---- reading the body -------------------------------------------------------------------------------------------

type Obj = Record<string, unknown>;

function obj(v: unknown, where: string): Obj {
  if (typeof v !== 'object' || v === null || Array.isArray(v)) throw new Error(`${where}: not an object`);
  return v as Obj;
}

function arr(v: unknown, where: string): unknown[] {
  if (!Array.isArray(v)) throw new Error(`${where}: not an array`);
  return v;
}

const DAY = /^\d{4}-\d{2}-\d{2}$/;

function day(o: Obj, k: string, where: string): string {
  const v = o[k];
  if (typeof v !== 'string' || !DAY.test(v)) throw new Error(`${where}: '${k}' is not a YYYY-MM-DD day`);
  return v;
}

function dayOrNull(o: Obj, k: string, where: string): string | null {
  return o[k] === null ? null : day(o, k, where);
}

function int(o: Obj, k: string, where: string, max = Number.MAX_SAFE_INTEGER): number {
  const v = o[k];
  if (typeof v !== 'number' || !Number.isSafeInteger(v) || v < 0 || v > max) {
    throw new Error(`${where}: '${k}' is not a whole number from 0 up to ${max}`);
  }
  return v;
}

function intOrNull(o: Obj, k: string, where: string, max?: number): number | null {
  return o[k] === null ? null : int(o, k, where, max);
}

const list = <T>(o: Obj, k: string, where: string, each: (raw: unknown, where: string) => T): T[] =>
  arr(o[k], `${where}.${k}`).map((v, i) => each(v, `${where}.${k}[${i}]`));

/** Reads a `WearEvent`: a day and at least one item id, none twice. Throws on a shape the contract does not allow. */
export function parseWearEvent(raw: unknown, where = 'wearEvent'): WearEvent {
  const o = obj(raw, where);
  const items = arr(o.items, `${where}.items`).map((v, i) => {
    if (typeof v !== 'string' || v.length === 0) throw new Error(`${where}.items[${i}]: not a non-empty string`);
    return v;
  });
  if (items.length === 0) throw new Error(`${where}.items: an event has at least one item`);
  if (new Set(items).size !== items.length) throw new Error(`${where}.items: an id is listed twice`);
  return { on: day(o, 'on', where), items };
}

function parseItemWear(raw: unknown, where: string): ItemWear {
  const o = obj(raw, where);
  return {
    item: parseItem(o.item, `${where}.item`),
    timesWorn: int(o, 'timesWorn', where),
    lastWorn: dayOrNull(o, 'lastWorn', where),
    daysSinceLastWorn: intOrNull(o, 'daysSinceLastWorn', where),
  };
}

/** Reads the answer of `GET /wear`. */
export function parseWearLog(body: unknown): WearEvent[] {
  return arr(body, 'wearLog').map((v, i) => parseWearEvent(v, `wearLog[${i}]`));
}

/** Reads a `WearStats`. */
export function parseWearStats(body: unknown): WearStats {
  const where = 'wearStats';
  const o = obj(body, where);
  return { from: dayOrNull(o, 'from', where), to: day(o, 'to', where), items: list(o, 'items', where, parseItemWear) };
}

/** Reads a `ForgottenItems`. */
export function parseForgotten(body: unknown): ForgottenItems {
  const where = 'forgotten';
  const o = obj(body, where);
  return { to: day(o, 'to', where), days: int(o, 'days', where), items: list(o, 'items', where, parseItemWear) };
}

/** Reads a `MostWorn`. */
export function parseMostWorn(body: unknown): MostWorn {
  const where = 'mostWorn';
  const o = obj(body, where);
  return {
    to: day(o, 'to', where),
    types: list(o, 'types', where, (raw, w) => {
      const t = obj(raw, w);
      if (typeof t.type !== 'string' || !Object.keys(TYPE_LABEL).includes(t.type)) {
        throw new Error(`${w}: unknown type '${String(t.type)}'`);
      }
      return { type: t.type as ItemType, item: parseItemWear(t.item, `${w}.item`) };
    }),
  };
}

/** Reads a `CostPerWear`. */
export function parseCostPerWear(body: unknown): CostPerWear {
  const where = 'costPerWear';
  const o = obj(body, where);
  return {
    to: day(o, 'to', where),
    items: list(o, 'items', where, (raw, w) => {
      const r = obj(raw, w);
      if (typeof r.itemId !== 'string' || r.itemId.length === 0) throw new Error(`${w}: 'itemId' is not a non-empty string`);
      return {
        itemId: r.itemId,
        tenge: intOrNull(r, 'tenge', w, MAX_TENGE),
        timesWorn: int(r, 'timesWorn', w),
        perWear: intOrNull(r, 'perWear', w, MAX_TENGE),
      };
    }),
  };
}

// ---- the calls --------------------------------------------------------------------------------------------------

/** `?k=v&…` with only the given values, in the order given; '' when none. */
function query(q: Record<string, string | number | undefined>): string {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(q)) if (v !== undefined) p.set(k, String(v));
  const s = p.toString();
  return s === '' ? '' : `?${s}`;
}

/** `POST /wear`: these items were worn together on `on` (absent: the server's today). */
export async function logWear(baseUrl: string, items: string[], on?: string, fetchFn: FetchFn = fetch): Promise<WearEvent> {
  const body: { on?: string; items: string[] } = on === undefined ? { items } : { on, items };
  return parseWearEvent(await request(baseUrl, 'POST', '/wear', body, fetchFn));
}

/** `GET /wear`: the logged events between `from` and `to` (both inclusive, both optional), in the order logged. */
export async function listWear(baseUrl: string, p: Period = {}, fetchFn: FetchFn = fetch): Promise<WearEvent[]> {
  return parseWearLog(await request(baseUrl, 'GET', `/wear${query({ from: p.from, to: p.to })}`, undefined, fetchFn));
}

/** `GET /stats/wear`: how often and how recently each item was worn in the period. */
export async function wearStats(baseUrl: string, p: Period = {}, fetchFn: FetchFn = fetch): Promise<WearStats> {
  return parseWearStats(await request(baseUrl, 'GET', `/stats/wear${query({ from: p.from, to: p.to })}`, undefined, fetchFn));
}

/** `GET /stats/forgotten`: clean items not worn for `days` days (the server's default when absent) up to `to`. */
export async function forgotten(
  baseUrl: string,
  q: { days?: number; to?: string } = {},
  fetchFn: FetchFn = fetch,
): Promise<ForgottenItems> {
  return parseForgotten(await request(baseUrl, 'GET', `/stats/forgotten${query({ days: q.days, to: q.to })}`, undefined, fetchFn));
}

/** `GET /stats/most-worn`: the most worn item of each type in the period. */
export async function mostWorn(baseUrl: string, p: Period = {}, fetchFn: FetchFn = fetch): Promise<MostWorn> {
  return parseMostWorn(await request(baseUrl, 'GET', `/stats/most-worn${query({ from: p.from, to: p.to })}`, undefined, fetchFn));
}

/** `GET /stats/cost-per-wear`: each item's price per time worn, up to `to`. */
export async function costPerWear(baseUrl: string, q: { to?: string } = {}, fetchFn: FetchFn = fetch): Promise<CostPerWear> {
  return parseCostPerWear(await request(baseUrl, 'GET', `/stats/cost-per-wear${query({ to: q.to })}`, undefined, fetchFn));
}

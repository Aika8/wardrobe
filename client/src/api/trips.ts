// Trip endpoints of our own server (WR-089, WR-090, WR-079), on top of the one HTTP helper (`http.ts`). What to pack,
// what is short and who may go or come back are the server's answers (`PackTrip`, `TripMoves`); this file only asks
// and reads. Items are read by `parseItems` of `items.ts` (no second item parser); any other part of a body the
// contract does not allow throws.
import { type Item, parseItems } from '../items.ts';
import { type ItemType, type Season, SEASON_LABEL, TYPE_LABEL } from '../labels.ts';
import { type FetchFn, request } from './http.ts';

/** The contract's `TripRequest`: whole days, whole degrees Celsius, whether laundry is possible on the way. */
export type TripRequest = { days: number; minTemp: number; maxTemp: number; laundry: boolean };
export type TripSlot = { type: ItemType; needed: number; items: Item[] };
export type TripShortage = { type: ItemType; needed: number; found: number; message: string };
export type TripPlan = { seasons: Season[]; slots: TripSlot[]; shortages: TripShortage[] };
/** One line of `POST /trips/returns`: the item and the status it comes back in. */
export type ReturnLine = { id: string; status: 'CLEAN' | 'IN_WASH' };

type Obj = Record<string, unknown>;

function obj(v: unknown, where: string): Obj {
  if (typeof v !== 'object' || v === null || Array.isArray(v)) throw new Error(`${where}: not an object`);
  return v as Obj;
}

function arr(v: unknown, where: string): unknown[] {
  if (!Array.isArray(v)) throw new Error(`${where}: not an array`);
  return v;
}

function count(o: Obj, k: string, where: string, min: number): number {
  const v = o[k];
  if (typeof v !== 'number' || !Number.isSafeInteger(v) || v < min) throw new Error(`${where}: '${k}' is not a whole number from ${min}`);
  return v;
}

function type(o: Obj, where: string): ItemType {
  if (typeof o.type !== 'string' || !Object.hasOwn(TYPE_LABEL, o.type)) throw new Error(`${where}: unknown type '${String(o.type)}'`);
  return o.type as ItemType;
}

/** Reads a `TripPlan`. */
export function parseTripPlan(body: unknown): TripPlan {
  const o = obj(body, 'tripPlan');
  const seasons = arr(o.seasons, 'tripPlan.seasons').map((s, i) => {
    if (typeof s !== 'string' || !Object.hasOwn(SEASON_LABEL, s)) throw new Error(`tripPlan.seasons[${i}]: unknown season '${String(s)}'`);
    return s as Season;
  });
  const slots = arr(o.slots, 'tripPlan.slots').map((raw, i) => {
    const w = `tripPlan.slots[${i}]`;
    const s = obj(raw, w);
    return { type: type(s, w), needed: count(s, 'needed', w, 1), items: parseItems(arr(s.items, `${w}.items`)) };
  });
  const shortages = arr(o.shortages, 'tripPlan.shortages').map((raw, i) => {
    const w = `tripPlan.shortages[${i}]`;
    const s = obj(raw, w);
    if (typeof s.message !== 'string' || s.message.length === 0) throw new Error(`${w}: 'message' is not a non-empty string`);
    return { type: type(s, w), needed: count(s, 'needed', w, 1), found: count(s, 'found', w, 0), message: s.message };
  });
  return { seasons, slots, shortages };
}

/** Reads a `TripItems`: the items in the order sent. */
function parseTripItems(body: unknown): Item[] {
  return parseItems(arr(obj(body, 'tripItems').items, 'tripItems.items'));
}

/** `POST /trips/plan`: what to pack, slot by slot, and what is short. Changes nothing on the server. */
export async function planTrip(baseUrl: string, trip: TripRequest, fetchFn: FetchFn = fetch): Promise<TripPlan> {
  const body: TripRequest = { days: trip.days, minTemp: trip.minTemp, maxTemp: trip.maxTemp, laundry: trip.laundry };
  return parseTripPlan(await request(baseUrl, 'POST', '/trips/plan', body, fetchFn));
}

/** `POST /trips/departures`: every item goes ON_TRIP, or none does (409 names the ones that cannot). */
export async function depart(baseUrl: string, ids: readonly string[], fetchFn: FetchFn = fetch): Promise<Item[]> {
  return parseTripItems(await request(baseUrl, 'POST', '/trips/departures', { items: [...ids] }, fetchFn));
}

/** `POST /trips/returns`: every item comes back in its own status, or none does (409 names the ones not on a trip). */
export async function returnItems(baseUrl: string, lines: readonly ReturnLine[], fetchFn: FetchFn = fetch): Promise<Item[]> {
  const items = lines.map((l) => ({ id: l.id, status: l.status }));
  return parseTripItems(await request(baseUrl, 'POST', '/trips/returns', { items }, fetchFn));
}

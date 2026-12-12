// The item card's calls to our own server (WR-146), on top of the one HTTP helper (`http.ts`): the status history
// (WR-087) and the matches (WR-010). Items are read by `parseItem` of `items.ts` (no second item parser); any other
// part of a body the contract does not allow throws. `since` stays `null` when the server sends `null`: unknown,
// never guessed (intent 01, invariant 5). The server decides what goes with what; this file only asks and reads.
import { type Item, type ItemStatus, parseItem } from '../items.ts';
import { pickWhyLine } from '../itemCard.ts';
import { whyText } from '../why.ts';
import { type FetchFn, request } from './http.ts';
import { checkOutfit } from './outfits.ts';

export type StatusChange = { from: ItemStatus; to: ItemStatus; on: string };
export type StatusHistory = { item: Item; since: string | null; changes: StatusChange[] };
export type Match = { item: Item; reason: string };
export type Matches = { item: Item; goes: Match[]; doesNot: Match[] };

type Obj = Record<string, unknown>;

function obj(v: unknown, where: string): Obj {
  if (typeof v !== 'object' || v === null || Array.isArray(v)) throw new Error(`${where}: not an object`);
  return v as Obj;
}

function arr(o: Obj, k: string, where: string): unknown[] {
  if (!Array.isArray(o[k])) throw new Error(`${where}: '${k}' is not a list`);
  return o[k] as unknown[];
}

const ISO_DATE = /^\d{4}-\d{2}-\d{2}$/;
const STATUSES: readonly string[] = ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'];

function date(o: Obj, k: string, where: string): string {
  const v = o[k];
  if (typeof v !== 'string' || !ISO_DATE.test(v)) throw new Error(`${where}: '${k}' is not a date`);
  return v;
}

function status(o: Obj, k: string, where: string): ItemStatus {
  const v = o[k];
  if (typeof v !== 'string' || !STATUSES.includes(v)) throw new Error(`${where}: '${k}' is not a status`);
  return v as ItemStatus;
}

/** Reads a `StatusHistory` of the contract. */
export function parseStatusHistory(body: unknown): StatusHistory {
  const where = 'statusHistory';
  const o = obj(body, where);
  const since = o.since === null ? null : date(o, 'since', where);
  const changes = arr(o, 'changes', where).map((raw, i) => {
    const w = `${where}.changes[${i}]`;
    const c = obj(raw, w);
    return { from: status(c, 'from', w), to: status(c, 'to', w), on: date(c, 'on', w) };
  });
  return { item: parseItem(o.item, `${where}.item`), since, changes };
}

/** Reads a `Matches` of the contract. */
export function parseMatches(body: unknown): Matches {
  const where = 'matches';
  const o = obj(body, where);
  const side = (k: string) =>
    arr(o, k, where).map((raw, i) => {
      const w = `${where}.${k}[${i}]`;
      const m = obj(raw, w);
      if (typeof m.reason !== 'string' || m.reason === '') throw new Error(`${w}: 'reason' is not a string`);
      return { item: parseItem(m.item, `${w}.item`), reason: m.reason };
    });
  return { item: parseItem(o.item, `${where}.item`), goes: side('goes'), doesNot: side('doesNot') };
}

/** `GET /items/{id}/history`: the item's status changes and since when it is in its status. */
export async function getHistory(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<StatusHistory> {
  const path = `/items/${encodeURIComponent(id)}/history`;
  return parseStatusHistory(await request(baseUrl, 'GET', path, undefined, fetchFn));
}

/** `GET /items/{id}/matches`: the item and its verdicts against every other clean item. */
export async function getMatches(baseUrl: string, id: string, fetchFn: FetchFn = fetch): Promise<Matches> {
  const path = `/items/${encodeURIComponent(id)}/matches`;
  return parseMatches(await request(baseUrl, 'GET', path, undefined, fetchFn));
}

/** One line of the card's «С чем носить»: the partner's name, whether it goes (the server's side), and why. */
export type PartnerLine = { name: string; fits: boolean; reason: string };

/** What the card shows besides the item: since when, how many go with it, and up to two partner lines. */
export type CardExtras = { since: string | null; goesCount: number; lines: PartnerLine[] };

async function partnerLine(baseUrl: string, item: Item, partner: Item, fits: boolean, fetchFn: FetchFn) {
  const verdict = await checkOutfit(baseUrl, [item.id, partner.id], fetchFn);
  const line = pickWhyLine(verdict.why, fits);
  if (line === null) return null;
  const text = whyText(line, new Map([[item.id, item], [partner.id, partner]])).text;
  return { name: partner.name, fits, reason: text };
}

/**
 * Loads the card's extras: `since` from the history; from the matches the first that goes (✓) and the first that
 * does not (✗), each worded by `whyText` of one line of `checkOutfit([id, partner])`. An empty side gives no line.
 */
export async function loadCardExtras(baseUrl: string, item: Item, fetchFn: FetchFn = fetch): Promise<CardExtras> {
  const [history, matches] = await Promise.all([getHistory(baseUrl, item.id, fetchFn), getMatches(baseUrl, item.id, fetchFn)]);
  const firstGoes = matches.goes[0];
  const firstNot = matches.doesNot[0];
  const lines = await Promise.all([
    firstGoes ? partnerLine(baseUrl, item, firstGoes.item, true, fetchFn) : null,
    firstNot ? partnerLine(baseUrl, item, firstNot.item, false, fetchFn) : null,
  ]);
  return {
    since: history.since,
    goesCount: matches.goes.length,
    lines: lines.filter((l): l is PartnerLine => l !== null),
  };
}

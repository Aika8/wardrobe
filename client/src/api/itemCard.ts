// The item card's calls to our own server (WR-146), on top of the one HTTP helper (`http.ts`): the status history
// (WR-087) and the matches (WR-010). Items are read by `parseItem` of `items.ts` (no second item parser); any other
// part of a body the contract does not allow throws. `since` stays `null` when the server sends `null`: unknown,
// never guessed (intent 01, invariant 5). The server decides what goes with what; this file only asks and reads.
import { type Item, type ItemStatus, parseItem } from '../items.ts';
import { pickWhyLine } from '../itemCard.ts';
import { whyText } from '../why.ts';
import { type FetchFn, request } from './http.ts';
import { checkOutfit, type OutfitProblemCode, type OutfitVerdict } from './outfits.ts';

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

/** Problems that make the item and a partner no outfit to wear together (two of a kind; a dress with separates). */
const UNWEARABLE_TOGETHER: readonly OutfitProblemCode[] = ['TWO_OF_A_KIND', 'DRESS_WITH_SEPARATES'];

/** How many `goes` partners the ✓ line checks at most, one by one, before it gives up (AUTO-20261212-5). */
const MAX_GOES_TRIED = 5;

function lineOf(verdict: OutfitVerdict, item: Item, partner: Item, fits: boolean): PartnerLine | null {
  const line = pickWhyLine(verdict.why, fits);
  if (line === null) return null;
  const text = whyText(line, new Map([[item.id, item], [partner.id, partner]])).text;
  return { name: partner.name, fits, reason: text };
}

async function partnerLine(baseUrl: string, item: Item, partner: Item, fits: boolean, fetchFn: FetchFn) {
  return lineOf(await checkOutfit(baseUrl, [item.id, partner.id], fetchFn), item, partner, fits);
}

/**
 * The ✓ line: `/matches` is the pair rules only, so a partner that «goes» may still be no outfit with the item (two
 * tops, a dress with a top). Walks the first `MAX_GOES_TRIED` of `goes` in order and takes the first whose verdict
 * has none of `UNWEARABLE_TOGETHER`; the server's problem codes decide, never the types. None → no line.
 */
async function goesLine(baseUrl: string, item: Item, goes: readonly Match[], fetchFn: FetchFn) {
  for (const { item: partner } of goes.slice(0, MAX_GOES_TRIED)) {
    const verdict = await checkOutfit(baseUrl, [item.id, partner.id], fetchFn);
    if (verdict.problems.some((p) => UNWEARABLE_TOGETHER.includes(p.code))) continue;
    return lineOf(verdict, item, partner, true);
  }
  return null;
}

/**
 * Loads the card's extras: `since` from the history; from the matches the first that goes and can be worn with the
 * item (✓, see `goesLine`) and the first that does not (✗), each worded by `whyText` of one line of
 * `checkOutfit([id, partner])`. An empty side gives no line; «все N» still counts every `goes`.
 */
export async function loadCardExtras(baseUrl: string, item: Item, fetchFn: FetchFn = fetch): Promise<CardExtras> {
  const [history, matches] = await Promise.all([getHistory(baseUrl, item.id, fetchFn), getMatches(baseUrl, item.id, fetchFn)]);
  const firstNot = matches.doesNot[0];
  const lines = await Promise.all([
    goesLine(baseUrl, item, matches.goes, fetchFn),
    firstNot ? partnerLine(baseUrl, item, firstNot.item, false, fetchFn) : null,
  ]);
  return {
    since: history.since,
    goesCount: matches.goes.length,
    lines: lines.filter((l): l is PartnerLine => l !== null),
  };
}

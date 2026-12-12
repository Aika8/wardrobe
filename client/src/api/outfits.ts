// Outfit endpoints of our own server (WR-049, WR-030), on top of the one HTTP helper (`http.ts`). The server builds
// and judges the outfits; this file only asks and reads the answer. Items are read by `parseItems` (no second item
// parser); every other part of a body the contract does not allow throws, instead of showing half an answer.
import {
  CHECK_TEMPLATE,
  CHECK_TITLE,
  MISSING_TEXT,
  OCCASION_LABEL,
  type CheckCode,
  type CheckLine,
  type CheckName,
  type MissingType,
  type Occasion,
  type Rejection,
} from '../checks.ts';
import { type Item, parseItems } from '../items.ts';
import type { Weather } from '../weather.ts';
import type { WhyLine } from '../why.ts';
import { type FetchFn, request } from './http.ts';

export type ScoreLine = { criterion: string; earned: boolean; points: number; reason: string };

export type Suggestion = {
  items: Item[];
  score: number;
  scoreLines: ScoreLine[];
  checks: CheckLine[];
  why: WhyLine[];
};

export type SuggestResult = {
  suggestions: Suggestion[];
  candidatesTried: number;
  rejections: Rejection[];
  missing: MissingType[];
};

export type FitAnswer = { ok: boolean; checks: CheckLine[]; why: WhyLine[] };

export type OutfitProblemCode = 'NOT_CLEAN' | 'TWO_OF_A_KIND' | 'DRESS_WITH_SEPARATES' | 'CLASH';
export type OutfitProblem = { code: OutfitProblemCode; message: string; items: string[] };
export type OutfitVerdict = { ok: boolean; why: WhyLine[]; problems: OutfitProblem[] };

/** The filters of the suggestion endpoints; each is sent only when given. */
export type SuggestQuery = { limit?: number; occasion?: Occasion; weather?: Weather };

const SCORE_CRITERIA = ['SAME_FORMALITY', 'AT_MOST_ONE_ACCENT', 'COMMON_SEASON', 'ONE_STATEMENT_PATTERN'];
const WHY_RULES = ['FORMALITY', 'COLOUR', 'PATTERN', 'SEASON', 'CLEAN'];
const PROBLEM_CODES: readonly string[] = ['NOT_CLEAN', 'TWO_OF_A_KIND', 'DRESS_WITH_SEPARATES', 'CLASH'];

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

function str(o: Obj, k: string, where: string): string {
  if (typeof o[k] !== 'string' || (o[k] as string).length === 0) throw new Error(`${where}: '${k}' is not a non-empty string`);
  return o[k] as string;
}

function bool(o: Obj, k: string, where: string): boolean {
  if (typeof o[k] !== 'boolean') throw new Error(`${where}: '${k}' is not a boolean`);
  return o[k] as boolean;
}

function int(o: Obj, k: string, min: number, where: string): number {
  const v = o[k];
  if (typeof v !== 'number' || !Number.isSafeInteger(v) || v < min) {
    throw new Error(`${where}: '${k}' is not a whole number from ${min} up`);
  }
  return v;
}

function oneOf<T extends string>(o: Obj, k: string, allowed: readonly string[], where: string): T {
  const v = str(o, k, where);
  if (!allowed.includes(v)) throw new Error(`${where}: unknown ${k} '${v}'`);
  return v as T;
}

function ids(o: Obj, k: string, where: string): string[] {
  return arr(o[k], `${where}.${k}`).map((v, i) => {
    if (typeof v !== 'string' || v.length === 0) throw new Error(`${where}.${k}[${i}]: not a non-empty string`);
    return v;
  });
}

const CHECK_NAMES = Object.keys(CHECK_TITLE);
const CHECK_CODES = Object.keys(CHECK_TEMPLATE);
const MISSING_TYPES = Object.keys(MISSING_TEXT);

function parseCheckLine(raw: unknown, where: string): CheckLine {
  const o = obj(raw, where);
  return {
    check: oneOf<CheckName>(o, 'check', CHECK_NAMES, where),
    goes: bool(o, 'goes', where),
    code: oneOf<CheckCode>(o, 'code', CHECK_CODES, where),
    items: ids(o, 'items', where),
    reason: str(o, 'reason', where),
  };
}

/**
 * A `WhyLine`: its rule must be one of the contract's; its code only a string, because `whyText` (WR-030) words a
 * code it does not know with the server's own reason — the one place that decides how why lines are worded.
 */
function parseWhyLine(raw: unknown, where: string): WhyLine {
  const o = obj(raw, where);
  return {
    rule: oneOf<string>(o, 'rule', WHY_RULES, where),
    goes: bool(o, 'goes', where),
    code: str(o, 'code', where),
    items: ids(o, 'items', where),
    reason: str(o, 'reason', where),
  };
}

function parseScoreLine(raw: unknown, where: string): ScoreLine {
  const o = obj(raw, where);
  return {
    criterion: oneOf<string>(o, 'criterion', SCORE_CRITERIA, where),
    earned: bool(o, 'earned', where),
    points: int(o, 'points', 0, where),
    reason: str(o, 'reason', where),
  };
}

const list = <T>(o: Obj, k: string, where: string, each: (raw: unknown, where: string) => T): T[] =>
  arr(o[k], `${where}.${k}`).map((v, i) => each(v, `${where}.${k}[${i}]`));

function parseSuggestion(raw: unknown, where: string): Suggestion {
  const o = obj(raw, where);
  const items = parseItems(o.items);
  if (items.length === 0) throw new Error(`${where}.items: an outfit has at least one item`);
  return {
    items,
    score: int(o, 'score', 0, where),
    scoreLines: list(o, 'scoreLines', where, parseScoreLine),
    checks: list(o, 'checks', where, parseCheckLine),
    why: list(o, 'why', where, parseWhyLine),
  };
}

/** Reads a `SuggestResult` (WR-049). Throws on a shape the contract does not allow. */
export function parseSuggestResult(body: unknown): SuggestResult {
  const where = 'suggestResult';
  const o = obj(body, where);
  const missing = arr(o.missing, `${where}.missing`).map((t, i) => {
    if (typeof t !== 'string' || !MISSING_TYPES.includes(t)) throw new Error(`${where}.missing[${i}]: unknown type '${String(t)}'`);
    return t as MissingType;
  });
  return {
    suggestions: list(o, 'suggestions', where, parseSuggestion),
    candidatesTried: int(o, 'candidatesTried', 0, where),
    rejections: list(o, 'rejections', where, (raw, w) => {
      const r = obj(raw, w);
      return {
        check: oneOf<CheckName>(r, 'check', CHECK_NAMES, w),
        code: oneOf<CheckCode>(r, 'code', CHECK_CODES, w),
        count: int(r, 'count', 1, w),
      };
    }),
    missing,
  };
}

/** Reads a `FitAnswer` (WR-049). Throws on a shape the contract does not allow. */
export function parseFitAnswer(body: unknown): FitAnswer {
  const where = 'fitAnswer';
  const o = obj(body, where);
  return { ok: bool(o, 'ok', where), checks: list(o, 'checks', where, parseCheckLine), why: list(o, 'why', where, parseWhyLine) };
}

/** Reads an `OutfitVerdict` (WR-030): exactly five why lines. Throws on a shape the contract does not allow. */
export function parseOutfitVerdict(body: unknown): OutfitVerdict {
  const where = 'outfitVerdict';
  const o = obj(body, where);
  const why = list(o, 'why', where, parseWhyLine);
  if (why.length !== 5) throw new Error(`${where}.why: expected 5 lines, got ${why.length}`);
  const problems = list(o, 'problems', where, (raw, w) => {
    const p = obj(raw, w);
    const items = ids(p, 'items', w);
    if (items.length === 0) throw new Error(`${w}.items: a problem names at least one item`);
    return { code: oneOf<OutfitProblemCode>(p, 'code', PROBLEM_CODES, w), message: str(p, 'message', w), items };
  });
  return { ok: bool(o, 'ok', where), why, problems };
}

// ---- the calls --------------------------------------------------------------------------------------------------

const OCCASIONS = Object.keys(OCCASION_LABEL);

/** `?limit=…&occasion=…&celsius=…&rain=…&snow=…` with only the given filters; rain and snow only come with celsius. */
function query(q: SuggestQuery): string {
  const p = new URLSearchParams();
  if (q.limit !== undefined) p.set('limit', String(q.limit));
  if (q.occasion !== undefined) {
    if (!OCCASIONS.includes(q.occasion)) throw new Error(`unknown occasion '${String(q.occasion)}'`);
    p.set('occasion', q.occasion);
  }
  if (q.weather !== undefined) {
    p.set('celsius', String(q.weather.celsius));
    p.set('rain', String(q.weather.rain));
    p.set('snow', String(q.weather.snow));
  }
  const s = p.toString();
  return s === '' ? '' : `?${s}`;
}

/** `GET /outfits/today`: up to three outfits for this occasion and weather, none worn in the last 7 days. */
export async function getToday(
  baseUrl: string,
  q: { occasion: Occasion; weather: Weather },
  fetchFn: FetchFn = fetch,
): Promise<SuggestResult> {
  const path = `/outfits/today${query({ occasion: q.occasion, weather: q.weather })}`;
  return parseSuggestResult(await request(baseUrl, 'GET', path, undefined, fetchFn));
}

/** `GET /outfits/suggestions`: complete outfits from the clean items, best first. */
export async function getSuggestions(baseUrl: string, q: SuggestQuery = {}, fetchFn: FetchFn = fetch): Promise<SuggestResult> {
  return parseSuggestResult(await request(baseUrl, 'GET', `/outfits/suggestions${query(q)}`, undefined, fetchFn));
}

/** `GET /items/{id}/outfits`: outfits built around this item. A not-clean item arrives as `ApiError` 409 `ITEM_NOT_CLEAN`. */
export async function getAround(
  baseUrl: string,
  id: string,
  q: SuggestQuery = {},
  fetchFn: FetchFn = fetch,
): Promise<SuggestResult> {
  const path = `/items/${encodeURIComponent(id)}/outfits${query(q)}`;
  return parseSuggestResult(await request(baseUrl, 'GET', path, undefined, fetchFn));
}

/** `POST /outfits/fit`: whether the picked items make a complete outfit, check by check. */
export async function fitOutfit(
  baseUrl: string,
  req: { items: string[]; occasion?: Occasion; weather?: Weather },
  fetchFn: FetchFn = fetch,
): Promise<FitAnswer> {
  const body: { items: string[]; occasion?: Occasion; weather?: Weather } = { items: req.items };
  if (req.occasion !== undefined) body.occasion = req.occasion;
  if (req.weather !== undefined) {
    body.weather = { celsius: req.weather.celsius, rain: req.weather.rain, snow: req.weather.snow };
  }
  return parseFitAnswer(await request(baseUrl, 'POST', '/outfits/fit', body, fetchFn));
}

/** `POST /outfits/check` (WR-030): whether these items go together, rule by rule, and the outfit's problems. */
export async function checkOutfit(baseUrl: string, items: string[], fetchFn: FetchFn = fetch): Promise<OutfitVerdict> {
  return parseOutfitVerdict(await request(baseUrl, 'POST', '/outfits/check', { items }, fetchFn));
}

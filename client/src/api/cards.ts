// Card endpoints of our own server, on top of the one HTTP helper (`http.ts`). Wording is `cardDraft.ts`'s.
import { type FetchFn, request } from './http.ts';

/** The card keys in the key order of `docs/cards.md` as the server answers them (`Doubt.key` of the contract). */
export const CARD_KEYS = ['name', 'type', 'colour', 'pattern', 'fabric', 'seasons', 'formality'] as const;
export type CardKey = (typeof CARD_KEYS)[number];

export type DoubtWhy = 'MISSING' | 'UNREADABLE' | 'CONFLICTING';
const WHYS: readonly DoubtWhy[] = ['MISSING', 'UNREADABLE', 'CONFLICTING'];

/** `CardDraft` of the contract: `null`, `UNKNOWN` or empty seasons where the answer left a field unknown. */
export type CardDraft = {
  name: string | null;
  type: string | null;
  colour: string;
  pattern: string;
  fabric: string;
  seasons: string[];
  formality: string | null;
};

/** `Doubt` of the contract: why one field stayed unknown and what the answer gave for it. */
export type Doubt = { key: CardKey; raw: string | null; why: DoubtWhy };

/** `ParsedCard` of the contract. */
export type ParsedCard = { draft: CardDraft; doubts: Doubt[] };

function isObject(v: unknown): v is Record<string, unknown> {
  return typeof v === 'object' && v !== null && !Array.isArray(v);
}

function isStringArray(v: unknown): v is string[] {
  return Array.isArray(v) && v.every((s) => typeof s === 'string');
}

function stringOrNull(o: Record<string, unknown>, k: string, where: string): string | null {
  const v = o[k];
  if (v !== null && typeof v !== 'string') throw new Error(`${where}: '${k}' is not a string or null`);
  return v;
}

function string(o: Record<string, unknown>, k: string, where: string): string {
  if (typeof o[k] !== 'string') throw new Error(`${where}: '${k}' is not a string`);
  return o[k] as string;
}

function parseDoubt(raw: unknown, where: string): Doubt {
  if (!isObject(raw)) throw new Error(`${where}: expected an object`);
  const key = string(raw, 'key', where);
  if (!(CARD_KEYS as readonly string[]).includes(key)) throw new Error(`${where}: unknown key '${key}'`);
  const why = string(raw, 'why', where);
  if (!WHYS.includes(why as DoubtWhy)) throw new Error(`${where}: unknown why '${why}'`);
  return { key: key as CardKey, raw: stringOrNull(raw, 'raw', where), why: why as DoubtWhy };
}

/**
 * Reads the answer of `POST /cards/parse` (`ParsedCard` in `api/openapi.yaml`). Throws on a shape the contract does
 * not allow, instead of showing half a draft; `null` is accepted only where the contract allows it.
 */
export function parseParsedCard(body: unknown): ParsedCard {
  if (!isObject(body)) throw new Error('card: expected an object');
  const d = body.draft;
  if (!isObject(d)) throw new Error('card.draft: expected an object');
  const where = 'card.draft';
  if (!isStringArray(d.seasons)) throw new Error(`${where}: 'seasons' is not a list of strings`);
  const draft: CardDraft = {
    name: stringOrNull(d, 'name', where),
    type: stringOrNull(d, 'type', where),
    colour: string(d, 'colour', where),
    pattern: string(d, 'pattern', where),
    fabric: string(d, 'fabric', where),
    seasons: d.seasons,
    formality: stringOrNull(d, 'formality', where),
  };
  if (!Array.isArray(body.doubts)) throw new Error('card.doubts: expected an array');
  const doubts = body.doubts.map((raw, i) => parseDoubt(raw, `card.doubts[${i}]`));
  return { draft, doubts };
}

/** `POST /cards/parse`: the model answer, pasted as text, read by the server into a draft and its doubts. */
export async function parseCard(baseUrl: string, answer: string, fetchFn: FetchFn = fetch): Promise<ParsedCard> {
  return parseParsedCard(await request(baseUrl, 'POST', '/cards/parse', { answer }, fetchFn));
}

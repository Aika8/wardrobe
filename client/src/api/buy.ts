// `POST /buy/check` of our own server (WR-149, verdict by WR-092), on top of the one HTTP helper (`http.ts`). Items
// are read by `parseItems` (no second item parser); any other part of a body the contract does not allow throws,
// instead of showing half an answer.
import {
  ANSWER_TITLE,
  candidateBody,
  type BuyAnswer,
  type BuyCandidate,
  type BuyCheck,
  type BuyGap,
  type BuyReasonCode,
} from '../buy.ts';
import { FORMALITY_LABEL, TYPE_LABEL, type Formality, type ItemType } from '../labels.ts';
import { parseItem, parseItems } from '../items.ts';
import { type FetchFn, request } from './http.ts';

export const REASON_CODES: readonly BuyReasonCode[] = [
  'NO_SIMILAR',
  'ALREADY_HAVE_SIMILAR',
  'OPENS_PAIRS',
  'OPENS_NO_PAIRS',
  'FILLS_GAP',
  'FILLS_NO_GAP',
];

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

function oneOf<T extends string>(o: Obj, k: string, allowed: readonly string[], where: string): T {
  const v = str(o, k, where);
  if (!allowed.includes(v)) throw new Error(`${where}: unknown ${k} '${v}'`);
  return v as T;
}

function onlyKeys(o: Obj, keys: readonly string[], where: string): void {
  for (const k of Object.keys(o)) if (!keys.includes(k)) throw new Error(`${where}: unexpected field '${k}'`);
}

function parseGap(raw: unknown, where: string): BuyGap {
  const o = obj(raw, where);
  onlyKeys(o, ['slot', 'formality', 'example', 'message'], where);
  return {
    slot: oneOf<ItemType>(o, 'slot', Object.keys(TYPE_LABEL), where),
    formality: oneOf<Formality>(o, 'formality', Object.keys(FORMALITY_LABEL), where),
    example: parseItem(o.example, `${where}.example`),
    message: str(o, 'message', where),
  };
}

/** Reads a `BuyCheck`. Throws on a shape the contract does not allow. */
export function parseBuyCheck(body: unknown): BuyCheck {
  const where = 'buyCheck';
  const o = obj(body, where);
  onlyKeys(o, ['answer', 'reasons', 'similar', 'pairs', 'outfits', 'outfitExamples', 'fills'], where);
  const reasons = arr(o.reasons, `${where}.reasons`).map((raw, i) => {
    const w = `${where}.reasons[${i}]`;
    const r = obj(raw, w);
    onlyKeys(r, ['code', 'text'], w);
    return { code: oneOf<BuyReasonCode>(r, 'code', REASON_CODES, w), text: str(r, 'text', w) };
  });
  if (reasons.length === 0) throw new Error(`${where}.reasons: a verdict has at least one reason`);
  const pairsRaw = arr(o.pairs, `${where}.pairs`).map((raw, i) => {
    const w = `${where}.pairs[${i}]`;
    const p = obj(raw, w);
    onlyKeys(p, ['item', 'reason'], w);
    return { raw: p.item, reason: str(p, 'reason', w) };
  });
  const pairItems = parseItems(pairsRaw.map((p) => p.raw));
  const outfits = o.outfits;
  if (outfits !== null && (typeof outfits !== 'number' || !Number.isSafeInteger(outfits) || outfits < 0)) {
    throw new Error(`${where}: 'outfits' is neither null nor a whole number from 0 up`);
  }
  const examples = arr(o.outfitExamples, `${where}.outfitExamples`);
  if (examples.length > 3) throw new Error(`${where}.outfitExamples: at most 3`);
  const outfitExamples = examples.map((raw, i) => {
    const ids = arr(raw, `${where}.outfitExamples[${i}]`);
    if (ids.length < 2) throw new Error(`${where}.outfitExamples[${i}]: an outfit has at least two items`);
    return ids.map((id, j) => {
      if (typeof id !== 'string' || id.length === 0) throw new Error(`${where}.outfitExamples[${i}][${j}]: not a non-empty string`);
      return id;
    });
  });
  return {
    answer: oneOf<BuyAnswer>(o, 'answer', Object.keys(ANSWER_TITLE), where),
    reasons,
    similar: parseItems(o.similar),
    pairs: pairItems.map((item, i) => ({ item, reason: (pairsRaw[i] as { reason: string }).reason })),
    outfits: outfits as number | null,
    outfitExamples,
    fills: arr(o.fills, `${where}.fills`).map((g, i) => parseGap(g, `${where}.fills[${i}]`)),
  };
}

/** `POST /buy/check`: the server's verdict on a candidate. Nothing is stored. A bad body arrives as `ApiError` 400. */
export async function checkBuy(baseUrl: string, candidate: BuyCandidate, fetchFn: FetchFn = fetch): Promise<BuyCheck> {
  return parseBuyCheck(await request(baseUrl, 'POST', '/buy/check', candidateBody(candidate), fetchFn));
}

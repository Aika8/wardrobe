// Adding an item from a pasted model answer (WR-152), pure. The server read the answer (`POST /cards/parse`) and
// decides whether a card is complete (`POST /items`, domain `ConfirmCard`); this file only builds the body from the
// draft and the person's choices, and places the server's refusal under the fields it named. It never pre-checks
// completeness and never fills an unknown field (intent 01, invariant 5).
import { ApiError } from './api/http.ts';
import { CARD_KEYS, type CardKey, type ParsedCard } from './api/cards.ts';
import type { NewItem } from './api/items.ts';
import { errorText } from './errors.ts';
import { LABELS } from './labels.ts';

/** The card keys chosen with chips (every key but the name). */
export type ChipKey = Exclude<CardKey, 'name'>;

/** What the person chose on the screen; a key absent here was not touched, and the draft's value stands. */
export type Chosen = {
  name?: string;
  type?: string;
  colour?: string;
  pattern?: string;
  fabric?: string;
  seasons?: string[];
  formality?: string;
};

const isKnown = (v: string | null): v is string => v !== null && v !== 'UNKNOWN' && v.trim() !== '';

/** The draft's own value of `key` when the answer gave it, else `undefined` (unknown). */
export function draftValue(result: ParsedCard, key: CardKey): string | string[] | undefined {
  if (key === 'seasons') return result.draft.seasons.length > 0 ? result.draft.seasons : undefined;
  const v = result.draft[key];
  return isKnown(v) ? v : undefined;
}

/**
 * The body of `POST /items`: for each key the person's choice if any, else the draft's value when it is known, else
 * the key is left out — the server then names it in `INCOMPLETE_CARD`. Seasons keep the order they come in.
 */
export function addBody(result: ParsedCard, chosen: Chosen): NewItem {
  const body: NewItem = {};
  for (const key of CARD_KEYS) {
    const value = chosen[key] ?? draftValue(result, key);
    if (value === undefined) continue;
    if (key === 'seasons') body.seasons = [...(value as string[])];
    else body[key] = value as string;
  }
  return body;
}

/** The values offered as chips for `key`, in the order of its label table; `UNKNOWN` is never a choice. */
export function choices(key: ChipKey): string[] {
  return Object.keys(LABELS[key] ?? {}).filter((v) => v !== 'UNKNOWN');
}

/** `list` with `value` added or removed, kept in the order of `order` (values `order` lacks go last, as they were). */
export function toggled(list: readonly string[], value: string, order: readonly string[]): string[] {
  const next = list.includes(value) ? list.filter((v) => v !== value) : [...list, value];
  const rank = (v: string) => (order.includes(v) ? order.indexOf(v) : order.length);
  return next.map((v, i) => [v, i] as const).sort((a, b) => rank(a[0]) - rank(b[0]) || a[1] - b[1]).map(([v]) => v);
}

/**
 * The sentence under each field a refused add named: for `INCOMPLETE_CARD`, every listed card key gets the sentence
 * of `errors.ts` for that code. Any other failure marks no field (the screen shows it on top).
 */
export function fieldErrors(e: unknown): Partial<Record<CardKey, string>> {
  if (!(e instanceof ApiError) || e.code !== 'INCOMPLETE_CARD') return {};
  const sentence = errorText(new ApiError(e.status, e.code, '')).title;
  const out: Partial<Record<CardKey, string>> = {};
  for (const f of e.fields) if ((CARD_KEYS as readonly string[]).includes(f)) out[f as CardKey] = sentence;
  return out;
}

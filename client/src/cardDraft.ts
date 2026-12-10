// A parsed card draft in plain Russian, for the «add an item» flow (pure data, no React; tested with `node --test`).
// The server read the answer and decided what is unknown (`POST /cards/parse`); whether a card can be saved is the
// server's too (`POST /items`). This file only words the server's answer.
import { CARD_KEYS, type CardKey, type Doubt, type DoubtWhy, type ParsedCard } from './api/cards.ts';
import { label } from './labels.ts';

/** The Russian title of each card key. */
export const CARD_KEY_TITLE: Record<CardKey, string> = {
  name: 'Название',
  type: 'Вид',
  colour: 'Цвет',
  pattern: 'Узор',
  fabric: 'Ткань',
  seasons: 'Сезоны',
  formality: 'Строгость',
};

/** The Russian sentence for each kind of doubt; `{raw}` is what the answer gave. */
export const DOUBT_TEXT: Record<DoubtWhy, (raw: string) => string> = {
  MISSING: () => 'нет в ответе — заполните',
  UNREADABLE: (raw) => `не разобрать: „${raw}“`,
  CONFLICTING: (raw) => `несколько значений: „${raw}“`,
};

/** One line of the draft: the key, its title, its value in Russian (`null` when unknown) and the doubt, if any. */
export type DraftRow = { key: CardKey; title: string; value: string | null; doubt: string | null };

/** The value of one key in Russian, or `null` when the draft leaves it unknown. */
function valueOf(result: ParsedCard, key: CardKey): string | null {
  const d = result.draft;
  switch (key) {
    case 'name':
      return d.name;
    case 'seasons':
      return d.seasons.length === 0 ? null : d.seasons.map((s) => label('seasons', s)).join(', ');
    default: {
      const v = d[key];
      return v === null || v === 'UNKNOWN' ? null : label(key, v);
    }
  }
}

function doubtText(doubt: Doubt | undefined): string | null {
  return doubt === undefined ? null : DOUBT_TEXT[doubt.why](doubt.raw ?? '');
}

/** One row per card key, in the key order of `docs/cards.md`. */
export function draftRows(result: ParsedCard): DraftRow[] {
  return CARD_KEYS.map((key) => ({
    key,
    title: CARD_KEY_TITLE[key],
    value: valueOf(result, key),
    doubt: doubtText(result.doubts.find((d) => d.key === key)),
  }));
}

/** The keys whose value is unknown, for display only: the server decides at `POST /items` whether a card is complete. */
export function unknownKeys(result: ParsedCard): CardKey[] {
  return draftRows(result).filter((r) => r.value === null).map((r) => r.key);
}

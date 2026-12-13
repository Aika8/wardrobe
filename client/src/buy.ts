// «Нужно ли?» (WR-149): the candidate she describes with chips, and Russian words for the server's verdict (WR-092,
// `ShouldBuy`). Pure — no React here (ADR-0002), tested with `node --test`. The server decides the answer and its
// reasons; this file only words them, from the answer's own data.
import {
  COLOUR_LABEL,
  FABRIC_LABEL,
  FORMALITY_LABEL,
  PATTERN_LABEL,
  SEASON_LABEL,
  TYPE_LABEL,
  type Colour,
  type Fabric,
  type Formality,
  type ItemType,
  type Pattern,
  type Season,
} from './labels.ts';
import type { Item } from './items.ts';
import { itemsCount } from './plural.ts';

export type BuyAnswer = 'BUY' | 'THINK' | 'SKIP';
export type BuyReasonCode =
  | 'NO_SIMILAR'
  | 'ALREADY_HAVE_SIMILAR'
  | 'OPENS_PAIRS'
  | 'OPENS_NO_PAIRS'
  | 'FILLS_GAP'
  | 'FILLS_NO_GAP';

/** What `POST /buy/check` takes (`BuyCandidate`); colour, pattern and fabric are never UNKNOWN. */
export type BuyCandidate = {
  type: ItemType;
  colour: Exclude<Colour, 'UNKNOWN'>;
  pattern: Exclude<Pattern, 'UNKNOWN'>;
  fabric: Exclude<Fabric, 'UNKNOWN'>;
  seasons: Season[];
  formality: Formality;
};

/** The candidate while it is being chosen: any field may still be missing. */
export type CandidateDraft = Partial<Omit<BuyCandidate, 'seasons'>> & { seasons: Season[] };

export type BuyReason = { code: BuyReasonCode; text: string };
export type BuyPair = { item: Item; reason: string };
export type BuyGap = { slot: ItemType; formality: Formality; example: Item; message: string };

/** The server's verdict (`BuyCheck`). */
export type BuyCheck = {
  answer: BuyAnswer;
  reasons: BuyReason[];
  similar: Item[];
  pairs: BuyPair[];
  outfits: number | null;
  outfitExamples: string[][];
  fills: BuyGap[];
};

export const ANSWER_TITLE: Record<BuyAnswer, string> = {
  BUY: 'Брать',
  THINK: 'Подумать',
  SKIP: 'Не брать',
};

/** The values offered as chips, in the order of the label tables; UNKNOWN is never offered. */
const known = <K extends string>(table: Record<K, string>): Exclude<K, 'UNKNOWN'>[] =>
  (Object.keys(table) as K[]).filter((k) => k !== 'UNKNOWN') as Exclude<K, 'UNKNOWN'>[];

export const BUY_OPTIONS = {
  type: known(TYPE_LABEL),
  colour: known(COLOUR_LABEL),
  pattern: known(PATTERN_LABEL),
  fabric: known(FABRIC_LABEL),
  seasons: known(SEASON_LABEL),
  formality: known(FORMALITY_LABEL),
} as const;

export const EMPTY_DRAFT: CandidateDraft = { seasons: [] };

/** Every field chosen, seasons at least one. */
export function candidateComplete(c: CandidateDraft): c is BuyCandidate {
  return (
    c.type !== undefined &&
    c.colour !== undefined &&
    c.pattern !== undefined &&
    c.fabric !== undefined &&
    c.formality !== undefined &&
    c.seasons.length > 0
  );
}

/** A new draft with this season on or off (the order of `BUY_OPTIONS.seasons` kept); the input is not changed. */
export function toggleSeason(c: CandidateDraft, s: Season): CandidateDraft {
  const on = c.seasons.includes(s);
  const seasons = BUY_OPTIONS.seasons.filter((x) => (x === s ? !on : c.seasons.includes(x)));
  return { ...c, seasons };
}

/**
 * Tickets for the latest check only: `next()` starts a check (and makes every earlier ticket stale), `drop()` makes
 * the running one stale too (the draft changed), `isCurrent(t)` says whether an answer for ticket `t` may still be
 * shown. A verdict for an old candidate must never appear under the chips she has changed since.
 */
export function latestOnly(): { next(): number; drop(): void; isCurrent(ticket: number): boolean } {
  let current = 0;
  return {
    next: () => ++current,
    drop: () => {
      current++;
    },
    isCurrent: (ticket) => ticket === current,
  };
}

/** The draft as the request body: only the contract's fields. */
export function candidateBody(c: BuyCandidate): BuyCandidate {
  return {
    type: c.type,
    colour: c.colour,
    pattern: c.pattern,
    fabric: c.fabric,
    seasons: [...c.seasons],
    formality: c.formality,
  };
}

/**
 * The Russian line of one reason, from the answer's own data. `reason` is `answer.reasons[index]`: the n-th
 * FILLS_GAP reason speaks of the n-th of `fills`. A FILLS_GAP without its gap falls back to the server's text.
 */
export function reasonText(reason: BuyReason, answer: BuyCheck, index = answer.reasons.indexOf(reason)): string {
  switch (reason.code) {
    case 'NO_SIMILAR':
      return 'Похожего у тебя нет';
    case 'ALREADY_HAVE_SIMILAR':
      return `Похожее уже есть: ${answer.similar.map((i) => i.name).join(', ')}`;
    case 'OPENS_PAIRS':
      return `Есть с чем носить: ${itemsCount(answer.pairs.length)}`;
    case 'OPENS_NO_PAIRS':
      return 'Из чистого не с чем носить';
    case 'FILLS_GAP': {
      const n = answer.reasons.slice(0, Math.max(index, 0)).filter((r) => r.code === 'FILLS_GAP').length;
      const gap = answer.fills[n];
      if (gap === undefined) return reason.text;
      return `Закроет пробел: ${TYPE_LABEL[gap.slot]} для «${FORMALITY_LABEL[gap.formality]}»`;
    }
    case 'FILLS_NO_GAP':
      return 'Пробелов не закрывает';
  }
}

/** Every reason of the answer as a Russian line, in the server's order. */
export function reasonLines(answer: BuyCheck): string[] {
  return answer.reasons.map((r, i) => reasonText(r, answer, i));
}

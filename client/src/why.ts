// Plain Russian for one line of the server's `OutfitVerdict.why` (pure data, no React; tested with `node --test`).
// The server decides whether things go together (one rule in one place); this file only words its answer:
// the mark is the line's `goes`, the sentence comes from one template per `WhyLine.code` of `api/openapi.yaml`.
// It never compares items itself (no steps counted, no seasons intersected). `client/test/why.test.mjs` fails
// when the contract gains a code without a template here.
import { type Item, STATUS_LABEL } from './items.ts';
import { COLOUR_LABEL, FORMALITY_LABEL, PATTERN_LABEL, SEASON_LABEL } from './labels.ts';

export type WhyRule = 'FORMALITY' | 'COLOUR' | 'PATTERN' | 'SEASON' | 'CLEAN';
export type WhyCode =
  | 'SAME_ITEM' | 'CLOSE_ENOUGH' | 'STEPS_APART' | 'NEUTRAL' | 'SAME_COLOUR' | 'FRIENDS' | 'NOT_FRIENDS'
  | 'UNKNOWN_COLOUR' | 'ONE_PATTERN' | 'TWO_PATTERNS' | 'SHARED_SEASON' | 'NO_SHARED_SEASON' | 'ALL_CLEAN'
  | 'NOT_CLEAN' | 'NO_PAIRS' | 'UNCODED';

/** One line of `OutfitVerdict.why` as the contract's `WhyLine` sends it. */
export type WhyLine = {
  rule: string;
  goes: boolean;
  code: string;
  items: string[];
  reason: string;
};

export type WhyText = { mark: '✓' | '✗'; title: string; text: string };

export const RULE_TITLE: Record<WhyRule, string> = {
  FORMALITY: 'Строгость',
  COLOUR: 'Цвет',
  PATTERN: 'Узор',
  SEASON: 'Сезон',
  CLEAN: 'Чистота',
};

/** What a template gets: the line, and its items as the client knows them (an unknown id stays the id). */
type Ctx = {
  line: WhyLine;
  /** Names of the line's items, in the line's order. */
  names: string[];
  /** The line's items the client knows, by position; `undefined` where it does not. */
  items: (Item | undefined)[];
};

function word(table: Readonly<Record<string, string>>, value: string | undefined): string {
  if (value === undefined) return 'не известно';
  return table[value] || value;
}

const a = (c: Ctx) => c.names[0] ?? '—';
const b = (c: Ctx) => c.names[1] ?? '—';
const colour = (c: Ctx, i: number) => word(COLOUR_LABEL, c.items[i]?.colour);
const pattern = (c: Ctx, i: number) => word(PATTERN_LABEL, c.items[i]?.pattern);
const formality = (c: Ctx, i: number) => word(FORMALITY_LABEL, c.items[i]?.formality);
const seasons = (c: Ctx, i: number) => {
  const s = c.items[i]?.seasons;
  return s && s.length > 0 ? s.map((v) => word(SEASON_LABEL, v)).join(', ') : 'сезон не известен';
};

/**
 * A ✓ line is about every item and its code is the first pair's (`Explain`, WR-029): the sentence names that pair,
 * and with more items says the other pairs pass too — which the ✓ itself already means.
 */
function pairSentence(c: Ctx, sentence: string): string {
  return c.line.goes && c.names.length > 2 ? `${sentence}. Остальные пары тоже подходят` : sentence;
}

/**
 * Whose `field` is unknown: the line's items the client holds with that field `UNKNOWN` (the value it shows on the
 * details screen), named so the person knows which card to fix. Only words are picked here; the verdict is the
 * server's. `undefined` when the client knows no such item; the caller keeps its own words then.
 */
function whoseIsUnknown(c: Ctx, field: 'colour' | 'pattern'): string | undefined {
  const unknown = c.names.filter((_, i) => c.items[i]?.[field] === 'UNKNOWN');
  if (unknown.length === 0) return undefined;
  if (unknown.length === 1) return `у вещи «${unknown[0]}»`;
  if (unknown.length === 2 && c.names.length === 2) return 'у обеих вещей';
  return `у вещей ${unknown.map((n) => `«${n}»`).join(', ')}`;
}

/**
 * `TWO_PATTERNS` with an item of unknown pattern: nobody saw two patterns, so the words say whose pattern is not
 * known instead of «два узора спорят» (the server never vouches for an unknown pattern, intent 01 invariant 5).
 */
function twoPatterns(c: Ctx): string {
  const who = whoseIsUnknown(c, 'pattern');
  if (who !== undefined) return `${a(c)} и ${b(c)}: ${who} не указан узор, поручиться нельзя`;
  return `${a(c)} (${pattern(c, 0)}) и ${b(c)} (${pattern(c, 1)}) — два узора спорят`;
}

/**
 * One side of `STEPS_APART`: «Пиджак — деловой стиль» for a known item, «x1 — строгость не известна» for one the
 * client does not hold (`word()`'s «не известно» would read «не известно стиль»).
 */
function stepsSide(c: Ctx, i: number, name: string, suffix: string): string {
  if (c.items[i]?.formality === undefined) return `${name} — строгость не известна`;
  return `${name} — ${formality(c, i)}${suffix}`;
}

/** One template per `WhyLine.code` of the contract. */
export const WHY_TEMPLATE: Record<WhyCode, (c: Ctx) => string> = {
  SAME_ITEM: () => 'Одна и та же вещь — с собой она сочетается',
  CLOSE_ENOUGH: (c) => pairSentence(c, `${a(c)} и ${b(c)} близки по строгости`),
  STEPS_APART: (c) => `${stepsSide(c, 0, a(c), ' стиль')}, ${stepsSide(c, 1, b(c), '')}: слишком далеко по строгости`,
  NEUTRAL: (c) => pairSentence(c, `${a(c)} и ${b(c)}: нейтральный цвет подходит к любому`),
  SAME_COLOUR: (c) => pairSentence(c, `${a(c)} и ${b(c)} одного цвета — ${colour(c, 0)}`),
  FRIENDS: (c) => pairSentence(c, `${a(c)} (${colour(c, 0)}) и ${b(c)} (${colour(c, 1)}) — цвета дружат`),
  NOT_FRIENDS: (c) => `${a(c)} (${colour(c, 0)}) и ${b(c)} (${colour(c, 1)}) — цвета не дружат`,
  UNKNOWN_COLOUR: (c) => `${a(c)} и ${b(c)}: ${whoseIsUnknown(c, 'colour') ?? 'у одной из вещей'} не указан цвет, поручиться нельзя`,
  ONE_PATTERN: (c) => pairSentence(c, `${a(c)} и ${b(c)}: узор не больше чем у одной вещи`),
  TWO_PATTERNS: twoPatterns,
  SHARED_SEASON: (c) => pairSentence(c, `${a(c)} и ${b(c)} носят в одно время года`),
  NO_SHARED_SEASON: (c) => `${a(c)} (${seasons(c, 0)}) и ${b(c)} (${seasons(c, 1)}) — нет общего сезона`,
  ALL_CLEAN: () => 'Все вещи чистые',
  NOT_CLEAN: (c) =>
    'Не готово: ' +
    c.names.map((n, i) => `${n} — ${word(STATUS_LABEL, c.items[i]?.status)}`).join(', '),
  NO_PAIRS: () => 'Меньше двух вещей — сравнивать нечего',
  UNCODED: (c) => `Пояснения по-русски нет; сервер пишет: ${c.line.reason}`,
};

/**
 * The Russian wording of one `WhyLine`. The mark is the server's `goes`; nothing is decided here. A code this client
 * does not know (a newer server) is worded like `UNCODED`: the server's own reason, never a guess.
 */
export function whyText(line: WhyLine, itemsById: ReadonlyMap<string, Item>): WhyText {
  const items = line.items.map((id) => itemsById.get(id));
  const names = line.items.map((id, i) => items[i]?.name ?? id);
  const template = WHY_TEMPLATE[line.code as WhyCode] ?? WHY_TEMPLATE.UNCODED;
  return {
    mark: line.goes ? '✓' : '✗',
    title: RULE_TITLE[line.rule as WhyRule] ?? line.rule,
    text: template({ line, names, items }),
  };
}

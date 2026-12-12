// Plain Russian for the generator's checks and for an empty suggestion result (pure data, no React; tested with
// `node --test`). The server decides which outfit passes which check (one rule in one place); this file only words
// its answer: the mark is the line's `goes`, the title comes from its `CheckName`, the sentence from one template per
// `CheckCode` of `api/openapi.yaml`. `client/test/outfits-client.test.mjs` fails when the contract gains a name, a
// code or an occasion without Russian here.
import type { Item } from './items.ts';
import { ITEM_FORMS, OUTFIT_FORMS, countText } from './plural.ts';

export type Occasion = 'OFFICE' | 'WEEKEND' | 'EVENING' | 'SPORT';

export type CheckName =
  | 'PREFILTER' | 'ACCENTS' | 'COMPLETE' | 'ACCESSORIES' | 'OCCASION' | 'SEASON' | 'OUTERWEAR' | 'FABRIC' | 'SHOES'
  | 'REPEAT' | 'PAIRS';

export type CheckCode =
  | 'FEW_ACCENTS' | 'TOO_MANY_ACCENTS' | 'UNKNOWN_COLOUR' | 'COMPLETE' | 'MISSING_BODY' | 'MISSING_TOP'
  | 'MISSING_BOTTOM' | 'MISSING_SHOES' | 'FEW_ACCESSORIES' | 'TOO_MANY_ACCESSORIES' | 'FITS_OCCASION' | 'TOO_CASUAL'
  | 'TOO_FORMAL' | 'SEASON_FITS' | 'WRONG_SEASON' | 'OUTERWEAR_OK' | 'OUTERWEAR_MISSING' | 'OUTERWEAR_NOT_WANTED'
  | 'FABRIC_OK' | 'TOO_HEAVY_FOR_HEAT' | 'TOO_LIGHT_FOR_COLD' | 'UNKNOWN_FABRIC' | 'SHOES_OK' | 'SHOES_NOT_FOR_SNOW'
  | 'FRESH' | 'REPEATS_OUTFIT' | 'NOT_CLEAN' | 'WRONG_FORMALITY' | 'NO_OUTFIT';

/** The item types `SuggestResult.missing` may name. */
export type MissingType = 'TOP' | 'BOTTOM' | 'DRESS' | 'OUTERWEAR' | 'SHOES' | 'ACCESSORY';

/** One line of `Suggestion.checks` / `FitAnswer.checks` as the contract's `CheckLine` sends it. */
export type CheckLine = { check: CheckName; goes: boolean; code: CheckCode; items: string[]; reason: string };

/** How many candidates one check turned down (`Rejection`): items for `PREFILTER`, outfits for every other check. */
export type Rejection = { check: CheckName; code: CheckCode; count: number };

export type CheckText = { mark: '✓' | '✗'; title: string; text: string };

export const OCCASION_LABEL: Record<Occasion, string> = {
  OFFICE: 'офис',
  WEEKEND: 'выходной',
  EVENING: 'вечер',
  SPORT: 'спорт',
};

export const CHECK_TITLE: Record<CheckName, string> = {
  PREFILTER: 'Отбор',
  ACCENTS: 'Акценты',
  COMPLETE: 'Комплект',
  ACCESSORIES: 'Аксессуары',
  OCCASION: 'Повод',
  SEASON: 'Сезон',
  OUTERWEAR: 'Верхняя одежда',
  FABRIC: 'Ткань',
  SHOES: 'Обувь',
  REPEAT: 'Повтор',
  PAIRS: 'Пары',
};

/** `base`, and after a colon the names of the items the line is about when there are any. */
const about = (base: string) => (names: string) => (names === '' ? base : `${base}: ${names}`);
const plain = (base: string) => () => base;

/**
 * One template per `CheckCode`. It gets the line's item names joined with commas ('' when the line names none, as
 * a `Rejection` never does) and uses them only where the sentence is about particular items.
 */
export const CHECK_TEMPLATE: Record<CheckCode, (names: string) => string> = {
  FEW_ACCENTS: plain('ярких цветов в меру'),
  TOO_MANY_ACCENTS: about('слишком много ярких цветов'),
  UNKNOWN_COLOUR: about('не указан цвет, яркие цвета не посчитать'),
  COMPLETE: plain('комплект полный'),
  MISSING_BODY: plain('не хватает основы: верха с низом или платья'),
  MISSING_TOP: plain('не хватает верха'),
  MISSING_BOTTOM: plain('не хватает низа'),
  MISSING_SHOES: plain('не хватает обуви'),
  FEW_ACCESSORIES: plain('аксессуаров в меру'),
  TOO_MANY_ACCESSORIES: about('слишком много аксессуаров'),
  FITS_OCCASION: plain('подходит к поводу'),
  TOO_CASUAL: about('слишком просто для повода'),
  TOO_FORMAL: about('слишком строго для повода'),
  SEASON_FITS: plain('всё по сезону'),
  WRONG_SEASON: about('не по сезону'),
  OUTERWEAR_OK: plain('с верхней одеждой всё в порядке'),
  OUTERWEAR_MISSING: plain('на такую погоду нужна верхняя одежда'),
  OUTERWEAR_NOT_WANTED: about('верхняя одежда в такую погоду лишняя'),
  FABRIC_OK: plain('ткани по погоде'),
  TOO_HEAVY_FOR_HEAT: about('слишком тёплая ткань для жары'),
  TOO_LIGHT_FOR_COLD: about('слишком лёгкая ткань для холода'),
  UNKNOWN_FABRIC: about('не указана ткань, погоду не проверить'),
  SHOES_OK: plain('обувь по погоде'),
  SHOES_NOT_FOR_SNOW: about('обувь не для снега'),
  FRESH: plain('этот образ давно не надевали'),
  REPEATS_OUTFIT: plain('этот образ уже был на днях'),
  NOT_CLEAN: about('сейчас не чистое'),
  WRONG_FORMALITY: about('не та строгость для повода'),
  NO_OUTFIT: plain('из этих вещей не собрать ни одного образа'),
};

/** What `PREFILTER` says about the items it left out, after their count («3 вещи — в стирке, в ремонте или в поездке»). */
const PREFILTER_TEXT: Partial<Record<CheckCode, string>> = {
  NOT_CLEAN: 'в стирке, в ремонте или в поездке',
  WRONG_FORMALITY: 'не для этого повода',
  WRONG_SEASON: 'не по сезону',
  OUTERWEAR_NOT_WANTED: 'верхняя одежда, в такую погоду лишняя',
};

/** One line per type in `SuggestResult.missing`. */
export const MISSING_TEXT: Record<MissingType, string> = {
  TOP: 'нет чистого верха',
  BOTTOM: 'нет чистого низа',
  DRESS: 'нет чистого платья',
  OUTERWEAR: 'нет чистой верхней одежды',
  SHOES: 'нет чистой обуви',
  ACCESSORY: 'нет чистых аксессуаров',
};

/**
 * The Russian wording of one `CheckLine`. The mark is the server's `goes`; nothing is decided here. Item names come
 * from `itemsById` (an id the client does not know stays the id). A name or code this client does not know (only a
 * caller outside the parser can pass one) is worded with the server's own reason, never a guess.
 */
export function checkText(line: CheckLine, itemsById: ReadonlyMap<string, Item> = new Map()): CheckText {
  const names = line.items.map((id) => itemsById.get(id)?.name ?? id).join(', ');
  const template = CHECK_TEMPLATE[line.code] as ((names: string) => string) | undefined;
  return {
    mark: line.goes ? '✓' : '✗',
    title: CHECK_TITLE[line.check] ?? line.check,
    text: template ? template(names) : `пояснения по-русски нет; сервер пишет: ${line.reason}`,
  };
}

/** One `Rejection` in Russian: the count (items for `PREFILTER`, outfits otherwise), a dash, and why. */
export function rejectionText(r: Rejection): string {
  if (r.code === 'NO_OUTFIT') return CHECK_TEMPLATE.NO_OUTFIT('');
  const prefilter = r.check === 'PREFILTER' ? PREFILTER_TEXT[r.code] : undefined;
  if (prefilter !== undefined) return `${countText(r.count, ITEM_FORMS)} — ${prefilter}`;
  const forms = r.check === 'PREFILTER' ? ITEM_FORMS : OUTFIT_FORMS;
  const template = CHECK_TEMPLATE[r.code] as ((names: string) => string) | undefined;
  return `${countText(r.count, forms)} — ${template ? template('') : r.code}`;
}

/**
 * Why a `SuggestResult` has no suggestions (invariant 8: the empty answer says why too): one line per `missing` type,
 * then one per rejection, in the server's order. Never an empty list: when the server names no reason, one line says
 * how many outfits were tried and none fit.
 */
export function emptyText(result: {
  candidatesTried: number;
  rejections: readonly Rejection[];
  missing: readonly MissingType[];
}): string[] {
  const lines = [
    ...result.missing.map((t) => MISSING_TEXT[t] ?? `нет чистых вещей типа ${t}`),
    ...result.rejections.map(rejectionText),
  ];
  if (lines.length === 0) {
    lines.push(`ни один образ не подошёл (проверено: ${countText(result.candidatesTried, OUTFIT_FORMS)})`);
  }
  return lines;
}

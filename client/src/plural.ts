// Russian plural forms for counts on screens («1 вещь», «3 вещи», «17 вещей»). Pure data, no React; tested with
// `node --test`. Written by hand, not with `Intl.PluralRules`: its availability in the phone runtime is not
// guaranteed (DECISIONS.md, WR-103).

/** The three Russian forms of a counted word: for 1 (`one`), for 2–4 (`few`), for 5–20 and 0 (`many`). */
export type PluralForms = readonly [one: string, few: string, many: string];

export const ITEM_FORMS: PluralForms = ['вещь', 'вещи', 'вещей'];
export const OUTFIT_FORMS: PluralForms = ['образ', 'образа', 'образов'];

function checkCount(n: number): void {
  if (!Number.isSafeInteger(n) || n < 0) {
    throw new RangeError(`a count is a whole number from 0 up, got ${n}`);
  }
}

/**
 * The form of a word for the count `n` by the Russian rule: n % 10 == 1 and n % 100 != 11 → `one`;
 * n % 10 in 2..4 and n % 100 not in 12..14 → `few`; otherwise `many`. Throws for a negative or non-integer `n`.
 */
export function plural(n: number, one: string, few: string, many: string): string {
  checkCount(n);
  const lastDigit = n % 10;
  const lastTwo = n % 100;
  if (lastDigit === 1 && lastTwo !== 11) return one;
  if (lastDigit >= 2 && lastDigit <= 4 && (lastTwo < 12 || lastTwo > 14)) return few;
  return many;
}

/** The number, a space and the word in the right form: `countText(17, ITEM_FORMS)` → «17 вещей». */
export function countText(n: number, forms: PluralForms): string {
  return `${n} ${plural(n, forms[0], forms[1], forms[2])}`;
}

/** «1 вещь», «3 вещи», «17 вещей». */
export function itemsCount(n: number): string {
  return countText(n, ITEM_FORMS);
}

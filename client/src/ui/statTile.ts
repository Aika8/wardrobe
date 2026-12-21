// StatTile's number text (pure): a count with groups of three digits split by a narrow no-break space (U+202F),
// «1 234», the way Russian typography writes numbers. Done by hand, not with toLocaleString, so it is the same on
// every device and in tests. A count is whole and not negative; anything else is a bug in the caller and throws.

import { plural, type PluralForms } from '../plural.ts';

/** Narrow no-break space (U+202F) between groups of three digits. */
export const GROUP_SEPARATOR = ' ';

export function numberText(n: number): string {
  if (!Number.isSafeInteger(n)) throw new RangeError(`a count is a whole number, got ${n}`);
  if (n < 0) throw new RangeError(`a count is not negative, got ${n}`);
  const digits = String(n);
  const groups: string[] = [];
  for (let end = digits.length; end > 0; end -= 3) groups.unshift(digits.slice(Math.max(0, end - 3), end));
  return groups.join(GROUP_SEPARATOR);
}

/**
 * StatTile's label for the count `n`: a plain string is returned as is; three forms (one, few, many) are chosen by
 * the Russian rule of `plural.ts` — `statLabel(3, ['вещь не надевалась', 'вещи не надевались', 'вещей не
 * надевались'])` → «вещи не надевались». The caller passes the forms; the tile never builds the words itself.
 */
export function statLabel(n: number, label: string | PluralForms): string {
  if (typeof label === 'string') return label;
  return plural(n, label[0], label[1], label[2]);
}

// The words of the wear log and the wear statistics (WR-141): money, counts and «how long ago» in Russian. Pure, no
// React; tested with `node --test`. No statistic is computed here: every number is the server's (`api/wear.ts`), and
// `null` (unknown) is worded as unknown, never as 0 (intent 01, invariant 5).
import type { ItemCostPerWear } from './api/wear.ts';
import { plural } from './plural.ts';
import { numberText } from './ui/statTile.ts';

/** No-break space (U+00A0) between a number and its word or sign, so «₸» never wraps to a line of its own. */
const NBSP = ' ';

/** «3 333 ₸»: whole tenge, groups of three split by U+202F (`numberText`). Throws for a negative or non-integer `n`. */
export function tengeText(n: number): string {
  return `${numberText(n)}${NBSP}₸`;
}

/** «1 раз», «2 раза», «5 раз». Throws for a negative or non-integer `n`. */
export function timesText(n: number): string {
  return `${numberText(n)} ${plural(n, 'раз', 'раза', 'раз')}`;
}

/** «сегодня», «вчера», «12 дней назад»; `null` (never worn) → «ни разу». Throws for a negative or non-integer `days`. */
export function sinceText(days: number | null): string {
  if (days === null) return 'ни разу';
  const n = numberText(days);
  if (days === 0) return 'сегодня';
  if (days === 1) return 'вчера';
  return `${n} ${plural(days, 'день', 'дня', 'дней')} назад`;
}

/**
 * «3 333 ₸ за носку»; «цена не указана» when the price is unknown (also for an item never worn: the missing price is
 * what Aika can fix); «ещё не носили» when the price is known and the item was never worn.
 */
export function perWearText(row: Pick<ItemCostPerWear, 'tenge' | 'timesWorn' | 'perWear'>): string {
  if (row.tenge === null) return 'цена не указана';
  if (row.timesWorn === 0 || row.perWear === null) return 'ещё не носили';
  return `${tengeText(row.perWear)} за носку`;
}

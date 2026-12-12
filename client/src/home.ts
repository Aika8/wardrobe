// The home screen's own small rules (WR-142): the greeting by the hour, the occasion shown by default, the recently
// added items and the round robin of «другой». Pure — no React, no clock: the screen reads the device clock and
// passes the hour and the date in. Which outfit fits is the server's answer (GET /outfits/today), never decided here.
import type { Occasion } from './checks.ts';
import { weekday } from './dates.ts';

/** «Доброе утро» 5–11, «Добрый день» 12–17, «Добрый вечер» 18–22, «Доброй ночи» otherwise. No name in the code. */
export function greeting(hour: number): string {
  if (!Number.isInteger(hour) || hour < 0 || hour > 23) throw new RangeError(`not an hour: ${hour}`);
  if (hour >= 5 && hour <= 11) return 'Доброе утро';
  if (hour >= 12 && hour <= 17) return 'Добрый день';
  if (hour >= 18 && hour <= 22) return 'Добрый вечер';
  return 'Доброй ночи';
}

/** The occasion the home screen asks for until one is tapped: OFFICE Monday–Friday, WEEKEND Saturday–Sunday. */
export function defaultOccasion(iso: string): Occasion {
  return weekday(iso) <= 4 ? 'OFFICE' : 'WEEKEND';
}

/** The last `n` items of `GET /items` (the server appends new items at the end), newest first. */
export function recentItems<T>(items: readonly T[], n: number): T[] {
  if (!Number.isInteger(n) || n < 0) throw new RangeError(`not a count: ${n}`);
  return n === 0 ? [] : items.slice(-n).reverse();
}

/** The suggestion after `i` of `n`, back to the first after the last; 0 when there are none. */
export function nextIndex(i: number, n: number): number {
  if (!Number.isInteger(n) || n <= 0) return 0;
  if (!Number.isInteger(i) || i < 0) return 0;
  return (i + 1) % n;
}

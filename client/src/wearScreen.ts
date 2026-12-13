// Pure logic of the wear statistics screen (route `wear`, «Носка»; ADR-0002: no React here, tested with
// `node --test`). Every number is the server's (`GET /wear`, `/stats/wear`, `/stats/forgotten`, `/stats/most-worn`,
// `/stats/cost-per-wear`): this file only picks the period sent and the rows shown. Dates are ISO strings of `dates.ts`.
import type { CostPerWear, ItemCostPerWear } from './api/wear.ts';
import { addDays, dayMonth } from './dates.ts';
import { plural } from './plural.ts';

/** The three periods of the chip row, in the order shown. */
export type PeriodKey = '30' | '90' | 'all';

export const PERIODS: readonly { key: PeriodKey; label: string }[] = [
  { key: '30', label: '30 дней' },
  { key: '90', label: '90 дней' },
  { key: 'all', label: 'всё время' },
];

/** Length in days of a bounded period; also the `days` of `/stats/forgotten` («всё время» asks for 30). */
const PERIOD_DAYS: Record<PeriodKey, number> = { '30': 30, '90': 90, all: 30 };

/** The `days` of `GET /stats/forgotten` for a period: the period's length, 30 for «всё время». */
export function forgottenDays(key: PeriodKey): number {
  return PERIOD_DAYS[key];
}

/**
 * `from` and `to` of the period ending today, both inclusive: «30 дней» is today and the 29 days before it
 * (DECISIONS.md, WR-147). «всё время» has no `from` (the server counts from the first record).
 */
export function periodRange(key: PeriodKey, todayIso: string): { from?: string; to: string } {
  if (key === 'all') return { to: todayIso };
  return { from: addDays(todayIso, -(PERIOD_DAYS[key] - 1)), to: todayIso };
}

/** The subtitle under «Носка»: «13 ноября — 12 декабря», or «за всё время». */
export function periodText(range: { from?: string; to: string }): string {
  return range.from === undefined ? `за всё время по ${dayMonth(range.to)}` : `${dayMonth(range.from)} — ${dayMonth(range.to)}`;
}

/** The rows of «Цена за носку»: priced items in the server's order, and how many items have no price. */
export function costRows(answer: CostPerWear): { rows: ItemCostPerWear[]; unpriced: number } {
  const rows = answer.items.filter((r) => r.tenge !== null);
  return { rows, unpriced: answer.items.length - rows.length };
}

/** «у 1 вещи не указана цена», «у 5 вещей не указана цена». */
export function unpricedText(n: number): string {
  return `у ${n} ${plural(n, 'вещи', 'вещей', 'вещей')} не указана цена`;
}

/** «вещь надевалась», «вещи надевались», «вещей надевались» — the label under the count of items worn. */
export function wornLabel(n: number): string {
  return plural(n, 'вещь надевалась', 'вещи надевались', 'вещей надевались');
}

/** At most this many rows of «Давно не надевала». */
export const FORGOTTEN_ROWS = 10;

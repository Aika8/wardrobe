// Pure logic of the calendar screen (route `calendar`, mockup «4 · Календарь образов»; ADR-0002: no React here,
// tested with `node --test`). Every count is read from the server's answers (`GET /wear`, `GET /stats/wear`): this
// file only picks what each day and each tile shows. Dates are ISO strings handled by `dates.ts`.
import type { ItemWear, WearEvent } from './api/wear.ts';
import { daysInMonth, isoDate, monthGrid } from './dates.ts';
import type { Item } from './items.ts';
import { OUTFIT_FORMS, plural } from './plural.ts';

/** A month of the calendar: year and month 1–12. */
export type YearMonth = { y: number; m: number };

const YEAR_MONTH = /^(\d{4})-(\d{2})$/;

/** Strict parse of `YYYY-MM` (year 1–9999, month 01–12); anything else → `null` (the screen shows this month). */
export function parseYearMonth(s: string | undefined): YearMonth | null {
  const match = typeof s === 'string' ? YEAR_MONTH.exec(s) : null;
  if (!match) return null;
  const y = Number(match[1]);
  const m = Number(match[2]);
  return y >= 1 && m >= 1 && m <= 12 ? { y, m } : null;
}

/**
 * The month the calendar shows for a route param: a real `YYYY-MM` (`parseYearMonth`) whose grid `monthGrid` can
 * draw — its padding weeks must stay within years 1–9999 (9999-12 pads into 10000-01-02); else `null` (the screen
 * shows this month, as for any bad param). The grid stays the one judge of its own range: it is asked, not mirrored.
 */
export function calendarMonth(s: string | undefined): YearMonth | null {
  const parsed = parseYearMonth(s);
  if (parsed === null) return null;
  try {
    monthGrid(parsed.y, parsed.m);
  } catch (e) {
    if (e instanceof RangeError) return null;
    throw e;
  }
  return parsed;
}

/** The month «‹» (`by` −1) or «›» (`by` 1) leads to, or `null` when the calendar cannot show it (the arrow is hidden). */
export function calendarNeighbour(ym: string, by: number): string | null {
  let shifted: string;
  try {
    shifted = shiftMonth(ym, by);
  } catch (e) {
    if (e instanceof RangeError) return null;
    throw e;
  }
  return calendarMonth(shifted) === null ? null : shifted;
}

/** `{ y: 2026, m: 12 }` → `'2026-12'`. */
export function yearMonthText({ y, m }: YearMonth): string {
  return `${String(y).padStart(4, '0')}-${String(m).padStart(2, '0')}`;
}

/** `shiftMonth('2026-12', 1)` → `'2027-01'`; `shiftMonth('2026-01', -1)` → `'2025-12'`. Throws on a bad month. */
export function shiftMonth(ym: string, by: number): string {
  const parsed = parseYearMonth(ym);
  if (parsed === null) throw new RangeError(`not a YYYY-MM month: ${ym}`);
  if (!Number.isSafeInteger(by)) throw new RangeError(`not a whole number of months: ${by}`);
  const index = parsed.y * 12 + (parsed.m - 1) + by;
  const y = Math.floor(index / 12);
  const shifted = { y, m: index - y * 12 + 1 };
  if (parseYearMonth(yearMonthText(shifted)) === null) throw new RangeError(`month out of range: ${ym} ${by}`);
  return yearMonthText(shifted);
}

/** The first and the last day of a month, as the `from` and `to` of `GET /wear` and `GET /stats/wear`. */
export function monthPeriod({ y, m }: YearMonth): { from: string; to: string } {
  return { from: isoDate(y, m, 1), to: isoDate(y, m, daysInMonth(y, m)) };
}

/** Which item of an outfit stands for it in a day cell: a dress, else a top, else the first item. */
const SHOWN_FIRST: readonly string[] = ['DRESS', 'TOP'];

/**
 * The thumb of each day: the **last** event logged on that day (`GET /wear` lists events in the order logged), and
 * of its items the first DRESS, else the first TOP, else the first item (DECISIONS.md, WR-145). Ids the catalogue
 * does not know are skipped; a day whose items are all unknown gets no thumb.
 */
export function dayThumbs(
  events: readonly WearEvent[],
  itemsById: ReadonlyMap<string, Item>,
): Record<string, Item> {
  const find = (id: string): Item | undefined => itemsById.get(id);
  const lastOfDay = new Map<string, WearEvent>();
  for (const e of events) lastOfDay.set(e.on, e);
  const thumbs: Record<string, Item> = {};
  for (const [day, e] of lastOfDay) {
    const items = e.items.map(find).filter((i): i is Item => i !== undefined);
    const shown = SHOWN_FIRST.map((t) => items.find((i) => i.type === t)).find((i) => i !== undefined) ?? items[0];
    if (shown !== undefined) thumbs[day] = shown;
  }
  return thumbs;
}

/** The three tiles of «Итоги месяца». */
export type MonthTotals = {
  /** Wear events logged in the month. */
  outfits: number;
  /** The item worn on the most days (first in the server's order on a tie); `null` when nothing was worn. */
  mostWorn: Item | null;
  /** Items not worn once in the month. */
  notWorn: number;
};

export function monthTotals(events: readonly WearEvent[], stats: readonly ItemWear[]): MonthTotals {
  let top: ItemWear | null = null;
  for (const s of stats) if (s.timesWorn > 0 && (top === null || s.timesWorn > top.timesWorn)) top = s;
  return {
    outfits: events.length,
    mostWorn: top?.item ?? null,
    notWorn: stats.filter((s) => s.timesWorn === 0).length,
  };
}

/** «1 образ записан», «14 образов записано» — the label under the number (the number is the tile's own). */
export function outfitsLabel(n: number): string {
  const [one, few, many] = OUTFIT_FORMS;
  return `${plural(n, one, few, many)} ${plural(n, 'записан', 'записано', 'записано')}`;
}

/** «вещь не надевалась», «вещи не надевались», «вещей не надевались». */
export function notWornLabel(n: number): string {
  return plural(n, 'вещь не надевалась', 'вещи не надевались', 'вещей не надевались');
}

/** The item of the card under the tiles: the first not worn in the month that cannot be worn now; else `null`. */
export function idleUnwearable(stats: readonly ItemWear[]): Item | null {
  return stats.find((s) => s.timesWorn === 0 && s.item.wearable === false)?.item ?? null;
}

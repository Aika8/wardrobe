// CalendarMonth's cell model (pure, WR-137). The month grid itself — weeks, Monday first, the neighbour months' days —
// is the caller's, from monthGrid (src/dates.ts, WR-128); this file does no date arithmetic, it only says what each
// cell shows: a day outside the month is `out` and never holds a thumb, the given day inside the month is `today`.
import type { GridDay } from '../dates.ts';
import type { Item } from '../items.ts';

export type CellKind = 'out' | 'day' | 'today';

export type CellModel<T = Item> = { iso: string; day: number; kind: CellKind; item: T | null };

/** Days in a week: a row of the grid is exactly this wide. */
export const WEEK = 7;

export function cellModels<T = Item>(
  weeks: readonly (readonly GridDay[])[],
  thumbs: Readonly<Record<string, T>>,
  today: string,
): CellModel<T>[][] {
  return weeks.map((week, i) => {
    if (week.length !== WEEK) throw new RangeError(`week ${i} has ${week.length} days, not ${WEEK}`);
    return week.map(({ iso, day, inMonth }) => {
      if (!inMonth) return { iso, day, kind: 'out', item: null };
      const item = Object.hasOwn(thumbs, iso) ? thumbs[iso]! : null;
      return { iso, day, kind: iso === today ? 'today' : 'day', item };
    });
  });
}

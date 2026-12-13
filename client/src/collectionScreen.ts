// The collection screen (route `collection`, WR-154), pure: how its items lay out in the grid and what the subtitle
// says. No React here (ADR-0002), tested with `node --test`. What a collection holds, and in which order, is the
// server's (GET /collections/{id}); this file only lays its answer out.
import type { Item } from './items.ts';
import { itemsCount } from './plural.ts';

/**
 * `items` in rows of at most `columns`, in the server's order; the last row is padded with `null` up to `columns`, so
 * every row has as many cells. No items → no rows. `columns` below 1 or not a whole number throws.
 */
export function gridRows<T>(items: readonly T[], columns: number): (T | null)[][] {
  if (!Number.isInteger(columns) || columns < 1) throw new Error(`gridRows: columns must be a whole number from 1 up, got ${columns}`);
  const rows: (T | null)[][] = [];
  for (let i = 0; i < items.length; i += columns) {
    const row: (T | null)[] = items.slice(i, i + columns);
    while (row.length < columns) row.push(null);
    rows.push(row);
  }
  return rows;
}

/** «17 вещей»: how many items the server sent for the collection. */
export function collectionSubtitle(items: readonly Item[]): string {
  return itemsCount(items.length);
}

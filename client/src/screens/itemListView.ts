// Pure logic of the item list screen (route `list`; ADR-0002: no React here, tested with `node --test`). Filtering
// is `filterByStatus` of `filter.ts`, the count line is `subtitle` of `wardrobe.ts`, the status word is
// `statusWord` of `ui/status.ts`: this file only puts their answers together for `ItemList.tsx`.
import { FILTER_STATUSES, filterByStatus, type StatusFilter } from '../filter.ts';
import type { Item, ItemStatus } from '../items.ts';
import { statusWord } from '../ui/status.ts';
import { subtitle } from '../wardrobe.ts';

export const LIST_TITLE = 'Мой шкаф';

/** Side of a row's ItemThumb in points (a drawing size, not a token: DESIGN.md). */
export const ROW_THUMB = 48;

/** The route's param as a filter: a known status, else «Все». */
export function filterOf(param: string | undefined): StatusFilter {
  return FILTER_STATUSES.find((s) => s === param) ?? 'ALL';
}

/** «64 вещи · без ограничений» for the whole wardrobe: the count does not change with the chosen chip. */
export function countLine(items: readonly Item[]): string {
  return subtitle(items.length);
}

/** One row of the list: what the row shows and says to a screen reader. */
export interface ItemRow {
  id: string;
  name: string;
  status: ItemStatus;
  /** «Синий свитер, в стирке». */
  label: string;
  item: Item;
}

/** The rows under the chosen chip, in the order of `items` (already sorted by `sortForList`). */
export function itemRows(items: readonly Item[], filter: StatusFilter): ItemRow[] {
  return filterByStatus(items, filter).map((item) => ({
    id: item.id,
    name: item.name,
    status: item.status,
    label: `${item.name}, ${statusWord(item.status)}`,
    item,
  }));
}

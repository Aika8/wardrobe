// Pure words of the item card (WR-146; ADR-0002: no React here, tested with `node --test`).
// The server decides every wardrobe rule — which moves are allowed (`next`), since when an item is in its status
// (`since`), what goes with it; this file only words its answers for the screen and never re-decides them.
import { dayMonth } from './dates.ts';
import type { Item, ItemStatus } from './items.ts';
import { STATUS_LABEL } from './items.ts';
import { label } from './labels.ts';
import type { WhyLine } from './why.ts';

/** «с 1 декабря»; `null` when `since` is null (unknown, never guessed). */
export function sinceText(since: string | null): string | null {
  return since === null ? null : `с ${dayMonth(since)}`;
}

/** «в стирке с 1 декабря»; with `since` null only the status word. */
export function badgeText(status: ItemStatus, since: string | null): string {
  const tail = sinceText(since);
  return tail === null ? STATUS_LABEL[status] : `${STATUS_LABEL[status]} ${tail}`;
}

const ALL_SEASONS = ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'];

function capital(s: string): string {
  return s === '' ? s : s[0]!.toUpperCase() + s.slice(1);
}

/**
 * The attribute chips of the card: type, then the cut when it is known (a non-empty value other than 'UNKNOWN';
 * a cut the table lacks is shown as it came), fabric, formality (labels of WR-022) and seasons — «Круглый год» when
 * all four, else the season labels in the item's order joined by «, »; no season chip when the item has none.
 */
export function attributeChips(
  item: Pick<Item, 'type' | 'fabric' | 'formality' | 'seasons'> & { cut?: string },
): string[] {
  const chips = [label('type', item.type)];
  if (item.cut !== undefined && item.cut !== '' && item.cut !== 'UNKNOWN') chips.push(label('cut', item.cut));
  chips.push(label('fabric', item.fabric), label('formality', item.formality));
  if (ALL_SEASONS.every((s) => item.seasons.includes(s))) chips.push('круглый год');
  else if (item.seasons.length > 0) chips.push(item.seasons.map((s) => label('seasons', s)).join(', '));
  return chips.map(capital);
}

/** Where a move leads, as the hint under the switch says it. Words only: which moves exist is the server's `next`. */
const WHERE: Record<ItemStatus, string> = {
  CLEAN: 'в шкаф',
  IN_WASH: 'в стирку',
  IN_REPAIR: 'в ремонт',
  ON_TRIP: 'в поездку',
};

/** «Отсюда можно: в шкаф, в ремонт.» from the server's `next`, in its order; empty → «Сейчас статус не меняется.» */
export function nextHint(next: readonly ItemStatus[]): string {
  if (next.length === 0) return 'Сейчас статус не меняется.';
  return `Отсюда можно: ${next.map((s) => WHERE[s]).join(', ')}.`;
}

/**
 * The line of a pair's verdict (`checkOutfit([id, partner]).why`) the card shows: for a partner that goes, the
 * COLOUR line; for one that does not, the first failing line. `null` when the verdict has no such line.
 */
export function pickWhyLine(why: readonly WhyLine[], goes: boolean): WhyLine | null {
  const line = goes ? why.find((l) => l.rule === 'COLOUR') : why.find((l) => !l.goes);
  return line ?? null;
}

// Pure logic of the wardrobe screen (route `wardrobe`, mockup «2 · Шкаф»; ADR-0002: no React here, tested with
// `node --test`). Counting is `countsByStatus` of `filter.ts`, words and order are `filterChips`'s, the plural is
// `itemsCount` of `plural.ts`: this file only puts their answers together.
import { filterChips, type FilterChip } from './filter.ts';
import type { ItemStatus } from './items.ts';
import { itemsCount } from './plural.ts';
import type { IconName } from './ui/icons.ts';
import type { AccentColour } from './ui/RoundAction.tsx';

/** The words after the count: the wardrobe has no limit on items (intent 01, invariant 9). */
const NO_LIMIT = 'без ограничений';

/** «64 вещи · без ограничений». Throws for a negative or non-integer `n` (as `itemsCount` does). */
export function subtitle(n: number): string {
  return `${itemsCount(n)} · ${NO_LIMIT}`;
}

export type StatusChip = FilterChip;

/**
 * The chips of «Где вещи сейчас»: «Все» with `total`, then CLEAN, IN_WASH, IN_REPAIR, ON_TRIP with their counts,
 * zero included. Keys, order and capitalised words are those of `filterChips` (one place for them); only the counts
 * come from here.
 */
export function statusChips(counts: Readonly<Record<ItemStatus, number>>, total: number): StatusChip[] {
  return filterChips([]).map((c) => ({ ...c, count: c.key === 'ALL' ? total : counts[c.key] }));
}

/** One round action of the wardrobe screen: its word, icon, accent and the route it opens. */
export type RoundActionSpec = Readonly<{ label: string; icon: IconName; accent: AccentColour; route: string }>;

/**
 * The round actions of «Мой шкаф» in mockup order. «Хочу» opens «Нужно ли?» (`buy`): there is no wish list, and a
 * wish is a thing one is thinking of buying (decided 26 November, DECISIONS.md, WR-155).
 */
export const ROUND_ACTIONS: readonly RoundActionSpec[] = [
  { label: 'Носка', icon: 'wear', accent: 'plum', route: 'wear' },
  { label: 'Хочу', icon: 'want', accent: 'terracotta', route: 'buy' },
  { label: 'Поездка', icon: 'trip', accent: 'mustard', route: 'trip' },
  { label: 'Нужно ли?', icon: 'shouldBuy', accent: 'sage', route: 'buy' },
];

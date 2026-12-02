// Pure logic of the outfit builder's category tabs (mockup «Конструктор образа», `CategoryTabs`; ADR-0002: no React
// here, tested with `node --test`). This is display grouping only, not a wardrobe rule: which items go together is
// decided on the server.
import type { Item } from './items.ts';

export type TabKey = 'ALL' | 'TOP' | 'BOTTOM' | 'OUTER' | 'SHOES' | 'ACCESSORIES';

export type Tab = { readonly key: TabKey; readonly title: string };

/** The tabs in mockup order. */
export const TABS: readonly Tab[] = [
  { key: 'ALL', title: 'Все' },
  { key: 'TOP', title: 'Верх' },
  { key: 'BOTTOM', title: 'Низ' },
  { key: 'OUTER', title: 'Верхняя' },
  { key: 'SHOES', title: 'Обувь' },
  { key: 'ACCESSORIES', title: 'Аксессуары' },
];

// DRESS goes under «Верх»: the mockup has no dress tab (DECISIONS.md, WR-104).
const TAB_OF_TYPE: Readonly<Record<string, Exclude<TabKey, 'ALL'>>> = {
  TOP: 'TOP',
  DRESS: 'TOP',
  BOTTOM: 'BOTTOM',
  OUTERWEAR: 'OUTER',
  SHOES: 'SHOES',
  ACCESSORY: 'ACCESSORIES',
};

/** The tab an item type belongs to besides «Все»; `null` for a type the client does not know (shown only under «Все»). */
export function tabOf(type: string): Exclude<TabKey, 'ALL'> | null {
  return Object.hasOwn(TAB_OF_TYPE, type) ? (TAB_OF_TYPE[type] ?? null) : null;
}

/** The items shown under that tab, in their input order; 'ALL' gives every item. The input is not changed. */
export function itemsInTab(items: readonly Item[], key: TabKey): Item[] {
  return key === 'ALL' ? [...items] : items.filter((i) => tabOf(i.type) === key);
}

/** How many items each tab shows; every tab is present, zero included. */
export function tabCounts(items: readonly Item[]): Record<TabKey, number> {
  const counts: Record<TabKey, number> = { ALL: items.length, TOP: 0, BOTTOM: 0, OUTER: 0, SHOES: 0, ACCESSORIES: 0 };
  for (const i of items) {
    const tab = tabOf(i.type);
    if (tab !== null) counts[tab] += 1;
  }
  return counts;
}

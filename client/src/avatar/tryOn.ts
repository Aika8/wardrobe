// What the doll tries on (WR-156; pure, tested with `node --test`): the doll's own tabs of the mockup «6 · Кукла для
// примерки» and the choice of at most one item per tab. Display grouping only, not a wardrobe rule: whether a dress
// goes with a top, or an outfit is possible at all, is the server's (`POST /avatar/dress` answers 409, WR-021).
// The builder's `TABS` (src/tabs.ts, WR-104) are a different grouping. Draft — вид проверяет Aika.
import type { Item } from '../items.ts';
import type { DressRequest } from './types.ts';

export type TryTabKey = 'TOP' | 'BOTTOM' | 'DRESS' | 'OUTERWEAR';

export type TryTab = { readonly key: TryTabKey; readonly title: string };

/** The doll's tabs, in mockup order. */
export const TRY_TABS: readonly TryTab[] = [
  { key: 'TOP', title: 'Верх' },
  { key: 'BOTTOM', title: 'Низ' },
  { key: 'DRESS', title: 'Платья' },
  { key: 'OUTERWEAR', title: 'Верхняя' },
];

const ORDER: ReadonlyMap<string, number> = new Map(TRY_TABS.map((t, i) => [t.key, i]));

/** The doll's tab of an item type; `null` for any other type (shoes, accessories, a type the client does not know). */
export function tryTabOf(type: string): TryTabKey | null {
  return ORDER.has(type) ? (type as TryTabKey) : null;
}

/** The items under that tab, in the server's order. The input is not changed. */
export function itemsForTab(items: readonly Item[], key: TryTabKey): Item[] {
  return items.filter((i) => tryTabOf(i.type) === key);
}

/**
 * The chosen ids after a tap on `item`: the chosen one is removed; another one replaces whatever its tab held. At most
 * one item per tab, ordered by tab. Chosen ids in no tab (a route that named shoes) and ids not among `items` are kept
 * after them, in their order: a tap on a tab cannot touch them. `items` tells the type of each chosen id.
 */
export function choose(chosen: readonly string[], item: Item, items: readonly Item[]): string[] {
  const typeOf = new Map(items.map((i) => [i.id, i.type]));
  const tab = tryTabOf(item.type);
  const wasChosen = chosen.includes(item.id);
  const byTab = new Map<TryTabKey, string>();
  const rest: string[] = [];
  for (const id of chosen) {
    const t = tryTabOf(typeOf.get(id) ?? '');
    if (t === null) {
      if (id !== item.id) rest.push(id);
    } else if (t !== tab && !byTab.has(t)) {
      byTab.set(t, id);
    }
  }
  if (tab !== null && !wasChosen) byTab.set(tab, item.id);
  const tabbed = [...byTab.entries()].sort((a, b) => ORDER.get(a[0])! - ORDER.get(b[0])!).map(([, id]) => id);
  return [...tabbed, ...rest];
}

type Row = { n: number; name: string; text: string; ok: boolean; drawn: boolean };

/**
 * The fit rows of WR-027 for what was asked: a layer whose item went without a size and got no fit note from the
 * server reads «размер не указан» and is not ok — never «сидит.»: without a size nothing is known about the fit.
 */
export function sizedFitRows(rows: readonly Row[], layerIds: readonly string[], request: DressRequest): Row[] {
  const sized = new Set(request.items.filter((i) => i.size !== undefined).map((i) => i.id));
  return rows.map((r, i) => {
    const id = layerIds[i];
    if (id === undefined || sized.has(id) || !r.ok) return r;
    return { ...r, text: r.drawn ? 'размер не указан' : 'размер не указан; на кукле не нарисовано', ok: false };
  });
}

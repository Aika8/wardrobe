// CategoryTabs' model (pure): which tab is selected. The screen passes the tabs and the selected key; a key that is
// not among the tabs selects the first, so the row always shows one underline. Two tabs with one key are a bug in
// the caller (a press could not tell them apart) and throw.

export type Tab = { key: string; title: string; count?: number };
export type TabCell = { key: string; title: string; selected: boolean };

export function tabCells(tabs: readonly Tab[], selected: string): TabCell[] {
  const seen = new Set<string>();
  for (const tab of tabs) {
    if (seen.has(tab.key)) throw new Error(`two tabs have the key "${tab.key}"`);
    seen.add(tab.key);
  }
  const first = tabs[0];
  if (first === undefined) return [];
  const chosen = seen.has(selected) ? selected : first.key;
  return tabs.map((tab) => ({ key: tab.key, title: tab.title, selected: tab.key === chosen }));
}

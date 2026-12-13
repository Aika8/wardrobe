// Pure logic of the UI kit (no React): which status dot a filter chip draws before its word (WR-160).
// The colour itself comes from `status.ts`; this file only says which chip is about which status.
import type { StatusFilter } from '../filter.ts';
import type { ItemStatus } from '../items.ts';

/** The status a filter chip stands for, drawn as a dot before its word; «Все» ('ALL') stands for none. */
export function chipStatus(key: StatusFilter): ItemStatus | undefined {
  return key === 'ALL' ? undefined : key;
}

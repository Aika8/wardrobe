// StatusSwitch's model (pure): the four cells of the switch for an item's status and its `next`. The client never
// knows the transition table — which moves are allowed is the server's answer (`next`, WR-008); this file only
// turns it into cells: the current status, the moves the server allows, and the rest switched off.
import { type ItemStatus, MOVE_LABEL, STATUS_LABEL } from '../items.ts';
import type { IconName } from './icons.ts';

/**
 * The word on a cell that moves an item to this status («В стирку»). One table: it is still declared in
 * `items.ts` (WR-025), which this task may not change; the switch and `ItemDetails` take it from here.
 */
export { MOVE_LABEL };

/** The order of the cells, as in the mockup «Карточка вещи». */
export const SWITCH_ORDER: readonly ItemStatus[] = ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'];

/** The drawn icon of each status (WR-127). */
export const STATUS_ICON: Record<ItemStatus, IconName> = {
  CLEAN: 'clean',
  IN_WASH: 'wash',
  IN_REPAIR: 'repair',
  ON_TRIP: 'trip',
};

export type CellState = 'current' | 'move' | 'off';
export type SwitchCell = { status: ItemStatus; label: string; icon: IconName; state: CellState };

function capitalised(word: string): string {
  return word.charAt(0).toUpperCase() + word.slice(1);
}

function isStatus(s: unknown): s is ItemStatus {
  return SWITCH_ORDER.includes(s as ItemStatus);
}

/**
 * The four cells in the order CLEAN, IN_WASH, IN_REPAIR, ON_TRIP. Throws on an unknown status (in `status` or
 * `next`) and on a `next` that holds the current status: both are a broken answer, not something to draw.
 */
export function switchCells(status: ItemStatus, next: readonly ItemStatus[]): SwitchCell[] {
  if (!isStatus(status)) throw new Error(`unknown status '${String(status)}'`);
  const unknown = next.find((s) => !isStatus(s));
  if (unknown !== undefined) throw new Error(`unknown status '${String(unknown)}' in next`);
  if (next.includes(status)) throw new Error(`next holds the current status '${status}'`);
  return SWITCH_ORDER.map((s) => {
    if (s === status) return { status: s, label: capitalised(STATUS_LABEL[s]), icon: STATUS_ICON[s], state: 'current' };
    return { status: s, label: MOVE_LABEL[s], icon: STATUS_ICON[s], state: next.includes(s) ? 'move' : 'off' };
  });
}

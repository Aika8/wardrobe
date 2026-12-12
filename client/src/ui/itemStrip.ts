// ItemStrip's model (pure): one entry per item, in the input order. Whether an item can be worn is the server's
// rule (invariant 1, `Item.availableForOutfit()`, sent as `wearable` since WR-110); this file only reads it and
// never derives it from `status`. With no answer (`wearable === null`, an older server) nothing is faded.
import { type Item, STATUS_LABEL } from '../items.ts';

export type StripEntry = { id: string; item: Item; caption: string; faded: boolean };

/** A faded entry is captioned with its status word («в стирке»), any other with the item's name. */
export function stripEntries(items: readonly Item[]): StripEntry[] {
  return items.map((item) => {
    const faded = item.wearable === false;
    return { id: item.id, item, caption: faded ? STATUS_LABEL[item.status] : item.name, faded };
  });
}

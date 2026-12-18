package wardrobe.domain.trip;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

/**
 * What {@link PackTrip} packs for a trip (WR-078): the needs it was packed against, the items chosen per slot (a slot
 * needing 0 is absent), every slot that could not be filled, the packed tops, shoes and outerwear that go with none
 * of the packed bottoms ({@code alone}: TOP, then SHOES, then OUTERWEAR, each in its chosen order; empty when no bottom
 * is packed), and for each short slot the items that suit the trip but are not clean ({@code waiting}; a slot that is
 * not short has no key). Immutable; slots are in {@link ItemType} order.
 */
public record PackingList(TripNeeds needs, Map<ItemType, List<Item>> chosen, List<Shortage> shortages,
                          List<Item> alone, Map<ItemType, List<Item>> waiting) {

    public PackingList {
        Objects.requireNonNull(needs, "needs");
        chosen = copyOf(chosen);
        shortages = List.copyOf(shortages);
        alone = List.copyOf(alone);
        waiting = copyOf(waiting);
    }

    private static Map<ItemType, List<Item>> copyOf(Map<ItemType, List<Item>> bySlot) {
        Map<ItemType, List<Item>> ordered = new EnumMap<>(ItemType.class);
        bySlot.forEach((slot, items) -> ordered.put(slot, List.copyOf(items)));
        return Collections.unmodifiableMap(ordered);
    }

    /** A slot with fewer clean items that suit the trip than it needs; all of the found ones are packed. */
    public record Shortage(ItemType slot, int needed, int found) {

        public Shortage {
            Objects.requireNonNull(slot, "slot");
            if (found < 0 || found >= needed) {
                throw new IllegalArgumentException("not a shortage: need " + needed + ", found " + found);
            }
        }

        /** For a person, e.g. "need 5 TOP for this trip, found 3 clean that suit it". */
        public String message() {
            return "need " + needed + " " + slot + " for this trip, found " + found + " clean that suit it";
        }
    }
}

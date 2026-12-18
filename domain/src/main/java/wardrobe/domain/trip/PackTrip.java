package wardrobe.domain.trip;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.trip.PackingList.Shortage;

/**
 * Packs for a trip (WR-078): chooses clean items that suit it, slot by slot, against {@link TripNeeds#of(Trip)}.
 *
 * <p>Only CLEAN items go (intent 01, invariant 1). An item suits the trip when its seasons meet the trip's seasons;
 * outerwear must also have a season of the coldest day. Order: BOTTOM in catalogue order; then TOP and SHOES, each
 * first those that go with at least one chosen bottom by the given rule, then the rest, both in catalogue order; then
 * OUTERWEAR in catalogue order. A slot short of items gets all it found and a {@link Shortage}. The chosen TOP, SHOES
 * and OUTERWEAR items that go with none of the chosen bottoms are named in {@link PackingList#alone()} (in that slot
 * order, each slot in its chosen order; empty when no bottom was chosen). Colours and formality are judged only
 * through the rule passed in. The same input gives the same list.
 *
 * <p>For every short slot the list also keeps the items of that type, in catalogue order, that are not clean but whose
 * seasons would otherwise suit the trip (AUTO-20261207-2): they are never packed, only shown as waiting.
 */
public final class PackTrip {

    private PackTrip() {
    }

    public static PackingList pack(Trip trip, List<Item> items, CombinationRule rule) {
        Objects.requireNonNull(trip, "trip");
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(rule, "rule");
        TripNeeds needs = TripNeeds.of(trip);

        Map<ItemType, List<Item>> chosen = new EnumMap<>(ItemType.class);
        List<Shortage> shortages = new ArrayList<>();

        List<Item> bottoms = choose(needs, ItemType.BOTTOM, suitable(items, ItemType.BOTTOM, needs), chosen, shortages);
        for (ItemType slot : List.of(ItemType.TOP, ItemType.SHOES)) {
            List<Item> candidates = goingWithFirst(suitable(items, slot, needs), bottoms, rule);
            choose(needs, slot, candidates, chosen, shortages);
        }
        choose(needs, ItemType.OUTERWEAR, suitable(items, ItemType.OUTERWEAR, needs), chosen, shortages);

        shortages.sort((a, b) -> a.slot().compareTo(b.slot()));
        return new PackingList(needs, chosen, shortages, alone(chosen, bottoms, rule),
                waiting(items, needs, shortages));
    }

    /**
     * The chosen TOP, SHOES and OUTERWEAR items that go with none of the bottoms, in that slot order, each slot in its
     * chosen order; empty when there is no bottom.
     */
    private static List<Item> alone(Map<ItemType, List<Item>> chosen, List<Item> bottoms, CombinationRule rule) {
        List<Item> alone = new ArrayList<>();
        if (bottoms.isEmpty()) {
            return alone;
        }
        for (ItemType slot : List.of(ItemType.TOP, ItemType.SHOES, ItemType.OUTERWEAR)) {
            for (Item item : chosen.getOrDefault(slot, List.of())) {
                if (!goesWithAny(item, bottoms, rule)) {
                    alone.add(item);
                }
            }
        }
        return alone;
    }

    private static boolean goesWithAny(Item item, List<Item> bottoms, CombinationRule rule) {
        return bottoms.stream().anyMatch(bottom -> rule.judge(item, bottom).goes());
    }

    /** Takes the first {@code needed} candidates; records a shortage when there are fewer. Returns what was taken. */
    private static List<Item> choose(TripNeeds needs, ItemType slot, List<Item> candidates,
                                     Map<ItemType, List<Item>> chosen, List<Shortage> shortages) {
        int needed = needs.counts().getOrDefault(slot, 0);
        if (needed == 0) {
            return List.of();
        }
        List<Item> taken = List.copyOf(candidates.subList(0, Math.min(needed, candidates.size())));
        chosen.put(slot, taken);
        if (taken.size() < needed) {
            shortages.add(new Shortage(slot, needed, taken.size()));
        }
        return taken;
    }

    /** Clean items of the slot, in catalogue order, whose seasons suit the trip ({@link #seasonsFor}). */
    private static List<Item> suitable(List<Item> items, ItemType slot, TripNeeds needs) {
        Set<Season> seasons = seasonsFor(slot, needs);
        List<Item> found = new ArrayList<>();
        for (Item item : items) {
            if (item.type() == slot && item.availableForOutfit() && suitsSeasons(item, seasons)) {
                found.add(item);
            }
        }
        return found;
    }

    /** For every short slot: its items that are not clean but suit the trip's seasons, in catalogue order. */
    private static Map<ItemType, List<Item>> waiting(List<Item> items, TripNeeds needs, List<Shortage> shortages) {
        Map<ItemType, List<Item>> waiting = new EnumMap<>(ItemType.class);
        for (Shortage shortage : shortages) {
            ItemType slot = shortage.slot();
            Set<Season> seasons = seasonsFor(slot, needs);
            List<Item> found = new ArrayList<>();
            for (Item item : items) {
                if (item.type() == slot && !item.availableForOutfit() && suitsSeasons(item, seasons)) {
                    found.add(item);
                }
            }
            waiting.put(slot, found);
        }
        return waiting;
    }

    /** The seasons a slot is judged against: outerwear against the coldest day's, the rest against the trip's. */
    private static Set<Season> seasonsFor(ItemType slot, TripNeeds needs) {
        return slot == ItemType.OUTERWEAR ? needs.coldestSeasons() : needs.seasons();
    }

    /** The season test of packing: the item has at least one season in {@code seasons}. */
    private static boolean suitsSeasons(Item item, Set<Season> seasons) {
        return item.seasons().stream().anyMatch(seasons::contains);
    }

    /** The candidates that go with at least one of the bottoms first, then the rest; each part keeps its order. */
    private static List<Item> goingWithFirst(List<Item> candidates, List<Item> bottoms, CombinationRule rule) {
        if (bottoms.isEmpty()) {
            return candidates;
        }
        List<Item> going = new ArrayList<>();
        List<Item> rest = new ArrayList<>();
        for (Item candidate : candidates) {
            (goesWithAny(candidate, bottoms, rule) ? going : rest).add(candidate);
        }
        going.addAll(rest);
        return going;
    }
}

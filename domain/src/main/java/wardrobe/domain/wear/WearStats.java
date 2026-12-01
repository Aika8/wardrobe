package wardrobe.domain.wear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;

/**
 * Wear statistics over an inclusive period. The one place that counts wears: cost per wear and the REST layer reuse
 * it. An item's wears are the <b>distinct days</b> in the period on which it was worn (two events on one day count
 * once, DECISIONS.md WR-073). Events for ids not in the items are ignored; items of every status are counted.
 */
public final class WearStats {
    private final List<ItemWear> items;

    private WearStats(List<ItemWear> items) {
        this.items = List.copyOf(items);
    }

    /**
     * @param items  the catalogue, in its order; an id twice is refused
     * @param events the wear log, in any order
     * @param from   first day of the period; empty means "since the first event" (no lower bound)
     * @param to     last day of the period
     * @throws IllegalArgumentException if {@code from} is after {@code to} or an item id occurs twice
     */
    public static WearStats of(List<Item> items, List<WearEvent> events, Optional<Day> from, Day to) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(events, "events");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (from.isPresent() && from.get().compareTo(to) > 0) {
            throw new IllegalArgumentException("period start " + from.get() + " is after its end " + to);
        }
        Map<ItemId, Set<Day>> days = new HashMap<>();
        for (Item item : items) {
            Objects.requireNonNull(item, "item");
            if (days.putIfAbsent(item.id(), new HashSet<>()) != null) {
                throw new IllegalArgumentException("item listed twice: " + item.id());
            }
        }
        for (WearEvent event : events) {
            Objects.requireNonNull(event, "event");
            Day on = event.on();
            if (on.compareTo(to) > 0 || (from.isPresent() && on.compareTo(from.get()) < 0)) {
                continue;
            }
            for (ItemId id : event.items()) {
                Set<Day> worn = days.get(id);
                if (worn != null) {
                    worn.add(on);
                }
            }
        }
        List<ItemWear> result = new ArrayList<>(items.size());
        for (Item item : items) {
            Set<Day> worn = days.get(item.id());
            if (worn.isEmpty()) {
                result.add(new ItemWear(item, 0, Optional.empty(), OptionalLong.empty()));
            } else {
                Day last = Collections.max(worn);
                result.add(new ItemWear(item, worn.size(), Optional.of(last), OptionalLong.of(last.daysUntil(to))));
            }
        }
        return new WearStats(result);
    }

    /** One entry per item, in catalogue order. */
    public List<ItemWear> items() {
        return items;
    }

    /**
     * Clean items (only they could have been worn: intent 01, invariant 1) not worn in the period, or last worn
     * {@code days} or more days before its end. Never worn first, in catalogue order; then the longest unworn first,
     * ties in catalogue order.
     *
     * @throws IllegalArgumentException if {@code days} is negative
     */
    public List<ItemWear> forgotten(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("days must not be negative, was " + days);
        }
        List<ItemWear> never = new ArrayList<>();
        List<ItemWear> stale = new ArrayList<>();
        for (ItemWear wear : items) {
            if (wear.item().status() != ItemStatus.CLEAN) {
                continue;
            }
            if (!wear.worn()) {
                never.add(wear);
            } else if (wear.daysSinceLastWorn().getAsLong() >= days) {
                stale.add(wear);
            }
        }
        // List.sort is stable, so equal gaps keep catalogue order.
        stale.sort(Comparator.comparingLong((ItemWear w) -> w.daysSinceLastWorn().getAsLong()).reversed());
        never.addAll(stale);
        return List.copyOf(never);
    }

    /**
     * Per type (enum order), the most worn item; tie: the one worn more recently; tie: catalogue order. Only types
     * with at least one item worn at least once in the period appear. A fresh {@link EnumMap} on every call.
     */
    public Map<ItemType, ItemWear> mostWornPerType() {
        EnumMap<ItemType, ItemWear> best = new EnumMap<>(ItemType.class);
        for (ItemWear wear : items) {
            if (!wear.worn()) {
                continue;
            }
            best.merge(wear.item().type(), wear, (current, candidate) -> beats(candidate, current) ? candidate : current);
        }
        return best;
    }

    /** Whether {@code candidate}, later in catalogue order, strictly beats {@code current}. */
    private static boolean beats(ItemWear candidate, ItemWear current) {
        if (candidate.timesWorn() != current.timesWorn()) {
            return candidate.timesWorn() > current.timesWorn();
        }
        return candidate.lastWorn().get().compareTo(current.lastWorn().get()) > 0;
    }
}

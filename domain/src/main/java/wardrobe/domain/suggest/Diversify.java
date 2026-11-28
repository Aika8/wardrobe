package wardrobe.domain.suggest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;

/**
 * Makes a list of suggestions varied: no more than {@code maxPerMain} of the first picks share one main piece
 * (a candidate's first dress, else its first top). Diversity only changes the order; it never shrinks the answer.
 * Generic over the candidate type, so it works for plain and for ranked outfits.
 */
public final class Diversify {
    private Diversify() {
    }

    /**
     * Picks up to {@code limit} candidates from {@code ordered}: walks it in order, taking a candidate while its
     * main piece has been taken fewer than {@code maxPerMain} times (candidates without a main piece are never
     * limited); if fewer than {@code limit} were taken, the skipped ones follow in their original order.
     *
     * @throws IllegalArgumentException when {@code limit < 0} or {@code maxPerMain < 1}
     */
    public static <T> List<T> pick(List<T> ordered, Function<T, List<Item>> itemsOf, int limit, int maxPerMain) {
        Objects.requireNonNull(ordered, "ordered");
        Objects.requireNonNull(itemsOf, "itemsOf");
        if (limit < 0) {
            throw new IllegalArgumentException("limit must not be negative: " + limit);
        }
        if (maxPerMain < 1) {
            throw new IllegalArgumentException("maxPerMain must be at least 1: " + maxPerMain);
        }
        List<T> taken = new ArrayList<>();
        List<T> skipped = new ArrayList<>();
        Map<ItemId, Integer> perMain = new HashMap<>();
        for (T candidate : ordered) {
            if (taken.size() == limit) {
                break;
            }
            Optional<ItemId> main = mainPiece(itemsOf.apply(candidate));
            if (main.isEmpty()) {
                taken.add(candidate);
                continue;
            }
            int count = perMain.getOrDefault(main.get(), 0);
            if (count < maxPerMain) {
                perMain.put(main.get(), count + 1);
                taken.add(candidate);
            } else {
                skipped.add(candidate);
            }
        }
        for (T candidate : skipped) {
            if (taken.size() == limit) {
                break;
            }
            taken.add(candidate);
        }
        return List.copyOf(taken);
    }

    /** The main piece of a candidate: its first dress, else its first top, else none. */
    static Optional<ItemId> mainPiece(List<Item> items) {
        return first(items, ItemType.DRESS).or(() -> first(items, ItemType.TOP));
    }

    private static Optional<ItemId> first(List<Item> items, ItemType type) {
        return items.stream().filter(item -> item.type() == type).map(Item::id).findFirst();
    }
}

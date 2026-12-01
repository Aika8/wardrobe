package wardrobe.domain.buy;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.FormalityRule;

/**
 * Finds what the wardrobe lacks to complete an outfit at some formality. Whether two items go together is asked of
 * {@link FormalityRule}; formality steps are never compared here. Every owned item counts, whatever its status: a gap
 * is about owning, not about today's laundry.
 */
public final class Gaps {

    /** The slots an item of each type needs; outerwear, accessories and shoes need nothing in version 1. */
    static final Map<ItemType, Set<ItemType>> NEEDS = Map.of(
            ItemType.TOP, EnumSet.of(ItemType.BOTTOM, ItemType.SHOES),
            ItemType.BOTTOM, EnumSet.of(ItemType.TOP, ItemType.SHOES),
            ItemType.DRESS, EnumSet.of(ItemType.SHOES));

    private static final Comparator<Gap> ORDER = Comparator.comparing(Gap::formality).thenComparing(Gap::slot);

    private Gaps() {
    }

    /**
     * One gap per (slot, formality), with the first owned item in catalogue order as its example; ordered by
     * formality, then slot. The input list is not changed.
     */
    public static List<Gap> find(List<Item> owned) {
        Objects.requireNonNull(owned, "owned");
        FormalityRule formality = new FormalityRule();
        Map<Key, Gap> gaps = new LinkedHashMap<>();
        for (Item x : owned) {
            for (ItemType slot : NEEDS.getOrDefault(x.type(), Set.of())) {
                boolean met = owned.stream()
                        .filter(y -> y.type() == slot)
                        .anyMatch(y -> formality.judge(x, y).goes());
                if (!met) {
                    gaps.putIfAbsent(new Key(slot, x.formality()), new Gap(slot, x.formality(), x));
                }
            }
        }
        return gaps.values().stream().sorted(ORDER).toList();
    }

    private record Key(ItemType slot, Formality formality) {
    }
}

package wardrobe.domain.suggest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.CombinationRule;

/**
 * Finds the clean items that go into no outfit at all, and says which kind of partner each one lacks. Whether an
 * outfit exists is asked of {@link OutfitGenerator} (anchored at the item, limit 1); there is no second search here.
 */
public final class Orphans {

    /** The parts an outfit is built from, in {@link ItemType} order; outerwear and accessories are optional. */
    private static final List<ItemType> PARTS = List.of(ItemType.TOP, ItemType.BOTTOM, ItemType.DRESS, ItemType.SHOES);

    static final String NO_WHOLE_OUTFIT = "each part goes with it, but no whole outfit does";

    private final CombinationRule pairs;
    private final OutfitGenerator generator;

    public Orphans(CombinationRule pairs) {
        this.pairs = Objects.requireNonNull(pairs, "pairs");
        this.generator = new OutfitGenerator(pairs);
    }

    /** Every clean item no outfit can be built around, in catalogue order. The input list is not changed. */
    public List<Orphan> find(List<Item> catalogue) {
        Objects.requireNonNull(catalogue, "catalogue");
        List<Orphan> orphans = new ArrayList<>();
        for (Item item : catalogue) {
            if (!item.availableForOutfit()) {
                continue;
            }
            GenerateRequest one = new GenerateRequest(1, Optional.of(item.id()), false);
            if (generator.generate(catalogue, one).isEmpty()) {
                List<ItemType> missing = missing(item, catalogue);
                orphans.add(new Orphan(item, missing, reason(missing)));
            }
        }
        return List.copyOf(orphans);
    }

    /** Parts other than the item's own for which no clean item of that type goes with it. */
    private List<ItemType> missing(Item item, List<Item> catalogue) {
        List<ItemType> missing = new ArrayList<>();
        for (ItemType part : PARTS) {
            if (part == item.type() || !relevant(item.type(), part)) {
                continue;
            }
            boolean partner = catalogue.stream()
                    .filter(Item::availableForOutfit)
                    .filter(other -> other.type() == part)
                    .anyMatch(other -> pairs.judge(item, other).goes());
            if (!partner) {
                missing.add(part);
            }
        }
        return missing;
    }

    /** A top or a bottom is never worn with a dress, so neither lacks one; a dress never lacks a top or bottom. */
    private static boolean relevant(ItemType own, ItemType part) {
        return switch (own) {
            case TOP, BOTTOM -> part != ItemType.DRESS;
            case DRESS -> part != ItemType.TOP && part != ItemType.BOTTOM;
            default -> true;
        };
    }

    /** "no clean shoes go with it", "no clean top goes with it", "no clean top, bottom or shoes go with it". */
    static String reason(List<ItemType> missing) {
        if (missing.isEmpty()) {
            return NO_WHOLE_OUTFIT;
        }
        List<String> names = missing.stream().map(t -> t.name().toLowerCase(Locale.ROOT)).toList();
        String joined = names.size() == 1
                ? names.get(0)
                : String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.get(names.size() - 1);
        boolean plural = missing.size() > 1 || missing.get(0) == ItemType.SHOES;
        return "no clean " + joined + (plural ? " go" : " goes") + " with it";
    }
}

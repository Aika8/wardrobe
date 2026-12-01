package wardrobe.domain.trip;

import java.util.EnumSet;
import java.util.Set;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.match.Verdict;

/** Invented items and a stub rule for the trip packing tests (no real brands, no real person's things). */
final class TripItems {
    private TripItems() {
    }

    static Item item(String id, ItemType type, ItemStatus status, Season first, Season... more) {
        return new Item(new ItemId(id), "trip " + id, type, Colour.NAVY, Pattern.PLAIN,
                Fabric.COTTON, EnumSet.of(first, more), Formality.CASUAL, status);
    }

    static Item clean(String id, ItemType type, Season first, Season... more) {
        return item(id, type, ItemStatus.CLEAN, first, more);
    }

    static Item allYear(String id, ItemType type) {
        return clean(id, type, Season.WINTER, Season.SPRING, Season.SUMMER, Season.AUTUMN);
    }

    /** Everything goes with everything. */
    static final CombinationRule ANY = (a, b) -> Verdict.yes("stub: goes");

    /** Two items go only when the pair is listed (either way round), or an item is paired with itself. */
    static CombinationRule onlyPairs(Set<Set<String>> pairs) {
        return (a, b) -> a.id().equals(b.id()) || pairs.contains(Set.of(a.id().value(), b.id().value()))
                ? Verdict.yes("stub: listed pair")
                : Verdict.no("stub: not listed");
    }
}

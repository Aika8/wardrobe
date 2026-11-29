package wardrobe.domain.suggest;

import java.util.List;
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
import wardrobe.domain.outfit.Outfit;

/** Invented items for the generator tests: plain, cotton, summer, casual; only id, type, colour and status vary. */
final class GeneratorItems {
    private GeneratorItems() {
    }

    /** A rule that says yes to every pair, so only the shape of an outfit matters. */
    static final CombinationRule YES = (a, b) -> Verdict.yes("test: everything goes");

    static Item item(String id, ItemType type, Colour colour) {
        return item(id, type, colour, ItemStatus.CLEAN);
    }

    static Item item(String id, ItemType type, Colour colour, ItemStatus status) {
        return new Item(new ItemId(id), "test " + id, type, colour, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, status);
    }

    static ItemId id(String value) {
        return new ItemId(value);
    }

    /** Each outfit as its item ids joined with "+", in the outfit's own order. */
    static List<String> ids(List<Outfit> outfits) {
        return outfits.stream()
                .map(o -> String.join("+", o.items().stream().map(i -> i.id().value()).toList()))
                .toList();
    }
}

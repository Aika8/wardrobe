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

/**
 * Invented items for the {@link Suggest} tests. By default an item is white, plain, cotton, worn in spring and
 * summer, casual and clean; the {@code with…} methods change one field.
 */
final class SuggestItems {
    private SuggestItems() {
    }

    /** A rule that says yes to every pair, so only the shape and the checks matter. */
    static final CombinationRule YES = (a, b) -> Verdict.yes("test: everything goes");
    /** A rule that says no to every pair, so the generator finds nothing. */
    static final CombinationRule NO = (a, b) -> Verdict.no("test: nothing goes");

    static Item item(String id, ItemType type) {
        return new Item(new ItemId(id), "test " + id, type, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SPRING, Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
    }

    static Item withColour(Item i, Colour colour) {
        return new Item(i.id(), i.name(), i.type(), colour, i.pattern(), i.fabric(), i.seasons(), i.formality(),
                i.status());
    }

    static Item withPattern(Item i, Pattern pattern) {
        return new Item(i.id(), i.name(), i.type(), i.colour(), pattern, i.fabric(), i.seasons(), i.formality(),
                i.status());
    }

    static Item withFabric(Item i, Fabric fabric) {
        return new Item(i.id(), i.name(), i.type(), i.colour(), i.pattern(), fabric, i.seasons(), i.formality(),
                i.status());
    }

    static Item withSeasons(Item i, Season... seasons) {
        return new Item(i.id(), i.name(), i.type(), i.colour(), i.pattern(), i.fabric(), Set.of(seasons),
                i.formality(), i.status());
    }

    static Item withFormality(Item i, Formality formality) {
        return new Item(i.id(), i.name(), i.type(), i.colour(), i.pattern(), i.fabric(), i.seasons(), formality,
                i.status());
    }

    static Item withStatus(Item i, ItemStatus status) {
        return new Item(i.id(), i.name(), i.type(), i.colour(), i.pattern(), i.fabric(), i.seasons(), i.formality(),
                status);
    }

    static ItemId id(String value) {
        return new ItemId(value);
    }

    /** An outfit as its item ids joined with "+", in the outfit's own order. */
    static String ids(Outfit outfit) {
        return String.join("+", outfit.items().stream().map(i -> i.id().value()).toList());
    }

    /** Each suggestion's outfit as {@link #ids(Outfit)}. */
    static List<String> ids(SuggestResult result) {
        return result.suggestions().stream().map(s -> ids(s.outfit())).toList();
    }
}

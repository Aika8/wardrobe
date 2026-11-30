package wardrobe.domain.buy;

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

/** Items for the gap tests: a copy of the seed catalogue's cards (app's InMemoryItemCatalog), statuses included. */
final class GapItems {
    private GapItems() {
    }

    static final Item WHITE_SHIRT = item("white-shirt", "White shirt", ItemType.TOP, Formality.BUSINESS, ItemStatus.CLEAN);
    static final Item NAVY_TROUSERS =
            item("navy-trousers", "Navy trousers", ItemType.BOTTOM, Formality.BUSINESS, ItemStatus.CLEAN);
    static final Item BLUE_JEANS = item("blue-jeans", "Blue jeans", ItemType.BOTTOM, Formality.CASUAL, ItemStatus.IN_WASH);
    static final Item STRIPED_TEE =
            item("striped-tee", "Striped T-shirt", ItemType.TOP, Formality.CASUAL, ItemStatus.CLEAN);
    static final Item BEIGE_COAT =
            item("beige-coat", "Beige coat", ItemType.OUTERWEAR, Formality.SMART_CASUAL, ItemStatus.IN_REPAIR);
    static final Item GREEN_DRESS =
            item("green-dress", "Green dress", ItemType.DRESS, Formality.SMART_CASUAL, ItemStatus.ON_TRIP);
    static final Item WHITE_SNEAKERS =
            item("white-sneakers", "White sneakers", ItemType.SHOES, Formality.SPORT, ItemStatus.CLEAN);

    /** The seed catalogue, in its order. */
    static final List<Item> SEED =
            List.of(WHITE_SHIRT, NAVY_TROUSERS, BLUE_JEANS, STRIPED_TEE, BEIGE_COAT, GREEN_DRESS, WHITE_SNEAKERS);

    static Item item(String id, String name, ItemType type, Formality formality, ItemStatus status) {
        return new Item(new ItemId(id), name, type, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON, Set.of(Season.SUMMER),
                formality, status);
    }

    static Item item(String id, ItemType type, Formality formality) {
        return item(id, "test " + id, type, formality, ItemStatus.CLEAN);
    }

    /** Each gap as "SLOT/FORMALITY (example name)". */
    static List<String> describe(List<Gap> gaps) {
        return gaps.stream().map(g -> g.slot() + "/" + g.formality() + " (" + g.example().name() + ")").toList();
    }
}

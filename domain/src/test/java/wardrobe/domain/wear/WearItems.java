package wardrobe.domain.wear;

import java.util.Arrays;
import java.util.Set;
import wardrobe.domain.Colour;
import wardrobe.domain.Day;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/** Invented items and wear events for wear tests (no real brands, no real person's things). */
final class WearItems {
    private WearItems() {
    }

    static Item item(String id, ItemType type, ItemStatus status) {
        return new Item(new ItemId(id), "test " + id, type, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, status);
    }

    static Item clean(String id, ItemType type) {
        return item(id, type, ItemStatus.CLEAN);
    }

    static Item clean(String id) {
        return clean(id, ItemType.TOP);
    }

    static WearEvent worn(Day on, String... ids) {
        return new WearEvent(on, Arrays.stream(ids).map(ItemId::new).toList());
    }
}

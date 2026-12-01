package wardrobe.domain.buy;

import java.util.Optional;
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

/** Invented items and candidates for the buy tests (no real brands, no real person's things). */
final class BuyItems {
    private BuyItems() {
    }

    static Candidate candidate(ItemType type, Colour colour, Formality formality) {
        return new Candidate(Optional.of("striped shirt idea"), type, colour, Pattern.STRIPED, Fabric.LINEN,
                Set.of(Season.SUMMER, Season.SPRING), formality);
    }

    static Item owned(String id, ItemType type, Colour colour, Formality formality, ItemStatus status) {
        return new Item(new ItemId(id), "owned " + id, type, colour, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.AUTUMN), formality, status);
    }

    static Item owned(String id, ItemType type, Colour colour, Formality formality) {
        return owned(id, type, colour, formality, ItemStatus.CLEAN);
    }
}

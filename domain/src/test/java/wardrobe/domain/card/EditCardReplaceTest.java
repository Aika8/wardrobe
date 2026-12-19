package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Cut;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.UnknownItem;

class EditCardReplaceTest {
    private static final ItemId ID = new ItemId("tee-1");

    private static Item tee(ItemStatus status) {
        return new Item(ID, "Striped T-shirt", ItemType.TOP, Colour.WHITE, Pattern.STRIPED, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, status, Cut.TEE);
    }

    private static Corrections full(ItemType type, Colour colour) {
        return Corrections.none().withName("Navy top").withType(type).withColour(colour)
                .withPattern(Pattern.PLAIN).withFabric(Fabric.LINEN).withSeasons(Set.of(Season.SPRING, Season.SUMMER))
                .withFormality(Formality.SMART_CASUAL);
    }

    @Test
    void anUnknownColourIsRefusedNamingColourAndTheCatalogueIsUnchanged() {
        Item stored = tee(ItemStatus.CLEAN);
        Catalog catalog = new Catalog(stored);

        IncompleteCard refused = assertThrows(IncompleteCard.class,
                () -> new EditCard(catalog).replace(ID, full(ItemType.TOP, Colour.UNKNOWN)));

        assertEquals(List.of("colour"), refused.keys());
        assertEquals(Optional.of(stored), catalog.find(ID));
        assertEquals(0, catalog.replaces);
    }

    @Test
    void allSevenFieldsKnownAreStoredKeepingIdStatusAndCut() {
        Catalog catalog = new Catalog(tee(ItemStatus.IN_WASH));

        Item replaced = new EditCard(catalog).replace(ID, full(ItemType.TOP, Colour.NAVY));

        Item expected = new Item(ID, "Navy top", ItemType.TOP, Colour.NAVY, Pattern.PLAIN, Fabric.LINEN,
                Set.of(Season.SPRING, Season.SUMMER), Formality.SMART_CASUAL, ItemStatus.IN_WASH, Cut.TEE);
        assertEquals(expected, replaced);
        assertEquals(Optional.of(expected), catalog.find(ID));
        assertEquals(1, catalog.replaces);
    }

    @Test
    void anotherTypeDropsTheCut() {
        Catalog catalog = new Catalog(tee(ItemStatus.CLEAN));

        Item replaced = new EditCard(catalog).replace(ID, full(ItemType.DRESS, Colour.NAVY));

        assertEquals(ItemType.DRESS, replaced.type());
        assertEquals(Cut.UNKNOWN, replaced.cut());
        assertEquals(ItemStatus.CLEAN, replaced.status());
    }

    @Test
    void noCorrectionsNameAllSevenFields() {
        Item stored = tee(ItemStatus.CLEAN);
        Catalog catalog = new Catalog(stored);

        IncompleteCard refused = assertThrows(IncompleteCard.class,
                () -> new EditCard(catalog).replace(ID, Corrections.none()));

        assertEquals(List.of("type", "colour", "pattern", "fabric", "seasons", "formality", "name"),
                refused.keys());
        assertEquals(Optional.of(stored), catalog.find(ID));
        assertEquals(0, catalog.replaces);
    }

    @Test
    void anUnknownIdIsRefused() {
        Catalog catalog = new Catalog(tee(ItemStatus.CLEAN));
        ItemId missing = new ItemId("nope");

        UnknownItem refused = assertThrows(UnknownItem.class,
                () -> new EditCard(catalog).replace(missing, full(ItemType.TOP, Colour.NAVY)));

        assertEquals(missing, refused.id());
        assertEquals(0, catalog.replaces);
    }

    /** A plain list behind the port; counts the writes. */
    private static final class Catalog implements ItemCatalog {
        private final List<Item> items;
        int replaces;

        Catalog(Item... items) {
            this.items = new ArrayList<>(List.of(items));
        }

        @Override
        public List<Item> all() {
            return List.copyOf(items);
        }

        @Override
        public Optional<Item> find(ItemId id) {
            return items.stream().filter(i -> i.id().equals(id)).findFirst();
        }

        @Override
        public void replace(Item item) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).id().equals(item.id())) {
                    items.set(i, item);
                    replaces++;
                    return;
                }
            }
            throw new UnknownItem(item.id());
        }
    }
}

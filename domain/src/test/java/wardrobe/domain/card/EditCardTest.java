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

class EditCardTest {
    private static final ItemId ID = new ItemId("coat-1");

    private static Item coat(Colour colour, ItemStatus status) {
        return new Item(ID, "Wool coat", ItemType.OUTERWEAR, colour, Pattern.PLAIN, Fabric.WOOL,
                Set.of(Season.WINTER), Formality.SMART_CASUAL, status);
    }

    @Test
    void changesColourAndNameKeepingIdAndStatus() {
        Catalog catalog = new Catalog(coat(Colour.NAVY, ItemStatus.CLEAN));

        Item edited = new EditCard(catalog).edit(ID,
                Corrections.none().withColour(Colour.BLACK).withName("Black coat"));

        Item expected = new Item(ID, "Black coat", ItemType.OUTERWEAR, Colour.BLACK, Pattern.PLAIN, Fabric.WOOL,
                Set.of(Season.WINTER), Formality.SMART_CASUAL, ItemStatus.CLEAN);
        assertEquals(expected, edited);
        assertEquals(Optional.of(expected), catalog.find(ID));
    }

    @Test
    void anItemInTheWashStaysInTheWash() {
        Catalog catalog = new Catalog(coat(Colour.NAVY, ItemStatus.IN_WASH));

        Item edited = new EditCard(catalog).edit(ID, Corrections.none().withColour(Colour.GREY));

        assertEquals(ItemStatus.IN_WASH, edited.status());
        assertEquals(ItemStatus.IN_WASH, catalog.find(ID).orElseThrow().status());
        assertEquals(Colour.GREY, catalog.find(ID).orElseThrow().colour());
    }

    @Test
    void aStoredUnknownColourLeftUnfixedIsRefusedAndTheItemIsUnchanged() {
        Item stored = coat(Colour.UNKNOWN, ItemStatus.CLEAN);
        Catalog catalog = new Catalog(stored);

        IncompleteCard refused = assertThrows(IncompleteCard.class,
                () -> new EditCard(catalog).edit(ID, Corrections.none().withName("Other name")));

        assertEquals(List.of("colour"), refused.keys());
        assertEquals(Optional.of(stored), catalog.find(ID));
        assertEquals(0, catalog.replaces);
    }

    @Test
    void settingUnknownColourCountsAsNotSetAsInConfirmCard() {
        Item stored = coat(Colour.NAVY, ItemStatus.CLEAN);
        Catalog catalog = new Catalog(stored);

        Item edited = new EditCard(catalog).edit(ID, Corrections.none().withColour(Colour.UNKNOWN));

        assertEquals(stored, edited);
        assertEquals(Optional.of(stored), catalog.find(ID));
    }

    @Test
    void anUnknownIdIsRefusedAndNothingIsStored() {
        Catalog catalog = new Catalog(coat(Colour.NAVY, ItemStatus.CLEAN));

        ItemId missing = new ItemId("nope");
        UnknownItem refused = assertThrows(UnknownItem.class,
                () -> new EditCard(catalog).edit(missing, Corrections.none().withColour(Colour.BLACK)));

        assertEquals(missing, refused.id());
        assertEquals(0, catalog.replaces);
    }

    @Test
    void emptyCorrectionsGiveTheSameCard() {
        Item stored = coat(Colour.NAVY, ItemStatus.ON_TRIP);
        Catalog catalog = new Catalog(stored);

        assertEquals(stored, new EditCard(catalog).edit(ID, Corrections.none()));
        assertEquals(Optional.of(stored), catalog.find(ID));
    }

    /** A plain list behind the port; counts the writes. */
    private static Item tee() {
        return new Item(ID, "Striped T-shirt", ItemType.TOP, Colour.WHITE, Pattern.STRIPED, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN, Cut.TEE);
    }

    @Test
    void anEditKeepsTheCutWhileTheTypeStays() {
        Catalog catalog = new Catalog(tee());

        Item edited = new EditCard(catalog).edit(ID, Corrections.none().withColour(Colour.NAVY));

        assertEquals(Cut.TEE, edited.cut());
        assertEquals(Cut.TEE, catalog.find(ID).orElseThrow().cut());
    }

    @Test
    void anEditThatChangesTheTypeDropsTheCut() {
        Catalog catalog = new Catalog(tee());

        Item edited = new EditCard(catalog).edit(ID, Corrections.none().withType(ItemType.DRESS));

        assertEquals(ItemType.DRESS, edited.type());
        assertEquals(Cut.UNKNOWN, edited.cut());
    }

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

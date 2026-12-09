package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/** WR-116: a confirmed card gets a fresh readable id and joins the catalogue at the end, clean. */
class AddItemTest {

    private static CardDraft shirt() {
        return new CardDraft(Optional.of("Белая рубашка"), Optional.of(ItemType.TOP), Colour.WHITE, Pattern.PLAIN,
                Fabric.COTTON, EnumSet.of(Season.SUMMER), Optional.of(Formality.BUSINESS));
    }

    private static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    @Test
    void anIncompleteCardIsRefusedWithItsKeysAndNothingIsAdded() {
        AddingCatalog catalog = new AddingCatalog();

        IncompleteCard e = assertThrows(IncompleteCard.class,
                () -> new AddItem(catalog).add(CardDraft.unknown(), Corrections.none().withName("Шарф")));

        assertEquals(List.of("type", "colour", "pattern", "fabric", "seasons", "formality"), e.keys());
        assertTrue(catalog.active.isEmpty());
        assertEquals(0, catalog.addCalls);
    }

    @Test
    void aBlankNameIsRefusedByConfirmCard() {
        AddingCatalog catalog = new AddingCatalog();
        CardDraft draft = new CardDraft(Optional.of("  "), Optional.of(ItemType.TOP), Colour.WHITE, Pattern.PLAIN,
                Fabric.COTTON, EnumSet.of(Season.SUMMER), Optional.of(Formality.BUSINESS));

        IncompleteCard e = assertThrows(IncompleteCard.class,
                () -> new AddItem(catalog).add(draft, Corrections.none()));

        assertEquals(List.of("name"), e.keys());
        assertTrue(catalog.active.isEmpty());
    }

    @Test
    void aCompleteCardIsAddedCleanAtTheEndWithAFreshId() {
        AddingCatalog catalog = new AddingCatalog();
        AddItem addItem = new AddItem(catalog);

        Item first = addItem.add(shirt(), Corrections.none());
        Item second = addItem.add(shirt(), Corrections.none());

        assertEquals(new Item(new ItemId("belaya-rubashka"), "Белая рубашка", ItemType.TOP, Colour.WHITE,
                Pattern.PLAIN, Fabric.COTTON, EnumSet.of(Season.SUMMER), Formality.BUSINESS, ItemStatus.CLEAN), first);
        assertEquals("belaya-rubashka-2", second.id().value());
        assertEquals(List.of("belaya-rubashka", "belaya-rubashka-2"), ids(catalog.all()));
    }

    @Test
    void theCorrectedNameMakesTheId() {
        AddingCatalog catalog = new AddingCatalog();

        Item item = new AddItem(catalog).add(shirt(), Corrections.none().withName("Синяя рубашка"));

        assertEquals("sinyaya-rubashka", item.id().value());
        assertEquals("Синяя рубашка", item.name());
    }

    @Test
    void anArchivedIdIsNotGivenAgain() {
        AddingCatalog catalog = new AddingCatalog();
        AddItem addItem = new AddItem(catalog);
        addItem.add(shirt(), Corrections.none());
        catalog.archive(new ItemId("belaya-rubashka"));

        Item again = addItem.add(shirt(), Corrections.none());

        assertEquals("belaya-rubashka-2", again.id().value());
        assertEquals(2, catalog.addCalls, "the archived id is counted as taken up front, not found by a retry");
        assertEquals(List.of("belaya-rubashka-2"), ids(catalog.all()));
    }

    @Test
    void anIdTakenByAnotherRequestMeanwhileIsRetried() {
        AddingCatalog catalog = new AddingCatalog();
        catalog.raceNextAdds(1);

        Item item = new AddItem(catalog).add(shirt(), Corrections.none());

        assertEquals("belaya-rubashka-2", item.id().value());
        assertEquals(2, catalog.addCalls);
        assertEquals(List.of("belaya-rubashka", "belaya-rubashka-2"), ids(catalog.all()));
    }

    @Test
    void afterThreeRetriesTheDuplicateIsRethrown() {
        AddingCatalog catalog = new AddingCatalog();
        catalog.raceNextAdds(AddItem.RETRIES + 1);

        assertThrows(DuplicateItem.class, () -> new AddItem(catalog).add(shirt(), Corrections.none()));
        assertEquals(AddItem.RETRIES + 1, catalog.addCalls);
    }
}

package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.suggest.SuggestItems.YES;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/** AUTO-20261207-3: an outfit around an item that is not clean names the item and says where it is, in words. */
class ItemNotCleanMessageTest {

    private static final ItemId SHIRT = new ItemId("office-blue-cotton-shirt");
    private static final String NAME = "Sky blue cotton shirt";

    private static Item shirt(ItemStatus status) {
        return new Item(SHIRT, NAME, ItemType.TOP, Colour.BLUE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SPRING, Season.SUMMER), Formality.BUSINESS, status);
    }

    private static List<Item> catalogue(ItemStatus status) {
        return List.of(shirt(status), SuggestItems.item("b", ItemType.BOTTOM), SuggestItems.item("s", ItemType.SHOES));
    }

    @ParameterizedTest
    @CsvSource({
        "IN_WASH, Sky blue cotton shirt is in the wash; outfits are built only from clean items",
        "IN_REPAIR, Sky blue cotton shirt is in repair; outfits are built only from clean items",
        "ON_TRIP, Sky blue cotton shirt is away on a trip; outfits are built only from clean items",
    })
    void theMessageNamesTheItemAndWhereItIs(ItemStatus status, String expected) {
        ItemNotClean e = new ItemNotClean(SHIRT, NAME, status);

        assertEquals(expected, e.getMessage());
        assertEquals(SHIRT, e.id());
        assertEquals(status, e.status());
        assertFalse(e.getMessage().contains(SHIRT.toString()), e.getMessage());
        for (ItemStatus s : ItemStatus.values()) {
            assertFalse(e.getMessage().contains(s.name()), e.getMessage());
        }
    }

    @ParameterizedTest
    @CsvSource({"IN_WASH, in the wash", "IN_REPAIR, in repair", "ON_TRIP, away on a trip"})
    void suggestThrowsTheMessageWithTheName(ItemStatus status, String where) {
        SuggestRequest r = new SuggestRequest(20, Optional.of(SHIRT), Optional.empty(), Optional.empty(),
                Optional.empty());

        ItemNotClean e = assertThrows(ItemNotClean.class, () -> new Suggest(YES).suggest(catalogue(status), r));

        assertEquals(NAME + " is " + where + "; outfits are built only from clean items", e.getMessage());
        assertEquals(SHIRT, e.id());
        assertEquals(status, e.status());
    }

    @Test
    void theTwoArgumentConstructorStillWorks() {
        ItemNotClean e = new ItemNotClean(SHIRT, ItemStatus.IN_WASH);

        assertEquals(SHIRT, e.id());
        assertEquals(ItemStatus.IN_WASH, e.status());
        assertEquals("item office-blue-cotton-shirt is IN_WASH, only a CLEAN item can be worn", e.getMessage());
    }
}

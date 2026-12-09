package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** ADR-0005: a cut belongs to one type; unknown fits every type; nothing is guessed. */
class CutTest {

    private static Item item(ItemType type, Cut cut) {
        return new Item(new ItemId("a"), "a", type, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN, cut);
    }

    @Test
    void theTopCutsFitOnlyATop() {
        for (Cut cut : Set.of(Cut.TEE, Cut.SHIRT, Cut.KNIT)) {
            for (ItemType type : ItemType.values()) {
                assertEquals(type == ItemType.TOP, cut.fits(type), cut + " on " + type);
            }
        }
    }

    @Test
    void unknownFitsEveryType() {
        for (ItemType type : ItemType.values()) {
            assertTrue(Cut.UNKNOWN.fits(type), type.name());
        }
    }

    @Test
    void anItemRefusesACutOfAnotherType() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> item(ItemType.BOTTOM, Cut.TEE));
        assertTrue(e.getMessage().contains("TEE"), e.getMessage());
        assertThrows(NullPointerException.class, () -> item(ItemType.TOP, null));
    }

    @Test
    void anItemMadeWithoutACutHasAnUnknownCut() {
        Item item = new Item(new ItemId("a"), "a", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
        assertEquals(Cut.UNKNOWN, item.cut());
    }

    @Test
    void aStatusChangeKeepsTheCut() {
        assertEquals(Cut.TEE, item(ItemType.TOP, Cut.TEE).withStatus(ItemStatus.IN_WASH).cut());
    }

    @Test
    void keptForDropsACutThatNoLongerFits() {
        assertEquals(Cut.SHIRT, Cut.SHIRT.keptFor(ItemType.TOP));
        assertEquals(Cut.UNKNOWN, Cut.SHIRT.keptFor(ItemType.DRESS));
        assertEquals(Cut.UNKNOWN, Cut.UNKNOWN.keptFor(ItemType.SHOES));
        assertFalse(Cut.KNIT.fits(ItemType.OUTERWEAR));
    }
}

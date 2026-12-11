package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** No-break spaces at the edges of a collection name are trimmed like ordinary spaces; inside the name they stay. */
class ItemCollectionNoBreakSpaceNameTest {
    private static final String NBSP = " ";
    private static final String FIGURE_SPACE = " ";
    private static final String NARROW_NBSP = " ";

    @Test
    void noBreakSpacesAtTheEdgesAreTrimmed() {
        assertEquals("Офис", ItemCollection.checkedName(NBSP + "Офис"));
        assertEquals("Офис", ItemCollection.checkedName("Офис" + NBSP));
        assertEquals("Офис", ItemCollection.checkedName(NBSP + "Офис" + NBSP));
        assertEquals("Офис", ItemCollection.checkedName(FIGURE_SPACE + "Офис" + NARROW_NBSP));
        assertEquals("Офис", ItemCollection.checkedName(" " + NBSP + "\t" + "Офис" + NARROW_NBSP + " "));
    }

    @Test
    void aNameWithANoBreakSpaceAtTheEdgeClashesWithThePlainName() {
        assertEquals(ItemCollection.nameKey("Офис"), ItemCollection.nameKey(NBSP + "Офис"));
        assertEquals(ItemCollection.nameKey("Офис"), ItemCollection.nameKey("офис" + FIGURE_SPACE));
    }

    @Test
    void noBreakSpaceInsideTheNameStays() {
        assertEquals("Лето" + NBSP + "2026", ItemCollection.checkedName("Лето" + NBSP + "2026"));
        assertEquals("Лето" + NBSP + "2026", ItemCollection.checkedName(NBSP + "Лето" + NBSP + "2026" + NBSP));
    }

    @Test
    void fortyCharactersAreCountedAfterTrimmingNoBreakSpaces() {
        assertEquals(40, ItemCollection.checkedName(NBSP + "a".repeat(40) + NBSP).length());
    }

    @Test
    void aNameOfOnlyNoBreakSpacesIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName(NBSP + FIGURE_SPACE + NARROW_NBSP));
    }
}

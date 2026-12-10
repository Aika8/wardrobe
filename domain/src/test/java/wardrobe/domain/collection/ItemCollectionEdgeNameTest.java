package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.collection.CollectionCatalog.item;

import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemStatus;

/** Names that differ only by invisible characters at the edges are the same name. */
class ItemCollectionEdgeNameTest {
    private static final String ZWSP = "​";
    private static final String BOM = "﻿";
    private static final String ZWJ = "‍";

    @Test
    void leadingAndTrailingFormatCharactersAreTrimmed() {
        assertEquals("Офис", ItemCollection.checkedName(" " + ZWSP + "Офис" + ZWSP + " "));
        assertEquals("Офис", ItemCollection.checkedName("Офис" + ZWSP));
        assertEquals("Офис", ItemCollection.checkedName(BOM + "Офис"));
        assertEquals("Офис", ItemCollection.checkedName(ZWSP + " Офис"));
    }

    @Test
    void nameKeysOfLookAlikeNamesAreEqual() {
        assertEquals(ItemCollection.nameKey("Офис"), ItemCollection.nameKey("Офис" + ZWSP));
        assertEquals(ItemCollection.nameKey("офис"), ItemCollection.nameKey(ZWSP + " ОФИС"));
    }

    @Test
    void formatCharactersInsideTheNameStay() {
        String family = "👩" + ZWJ + "👧";
        assertEquals("Семья " + family, ItemCollection.checkedName("Семья " + family + ZWSP));
        assertEquals("О" + ZWSP + "фис", ItemCollection.checkedName("О" + ZWSP + "фис"));
    }

    @Test
    void aNameOfOnlyFormatCharactersIsBlank() {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName(ZWSP + " " + BOM));
    }

    @Test
    void trimmedFormatCharactersDoNotCountTowardTheLength() {
        String forty = "x".repeat(ItemCollection.MAX_NAME);
        assertEquals(forty, ItemCollection.checkedName(ZWSP + forty + ZWSP));
    }

    @Test
    void aSecondOfficeWithAHiddenZeroWidthSpaceIsADuplicate() {
        var book = new CollectionBook(new FakeCollectionStore(), new CollectionCatalog(item("shirt", ItemStatus.CLEAN)));
        book.create("Офис");
        assertThrows(DuplicateCollectionName.class, () -> book.create("Офис" + ZWSP));
        assertThrows(DuplicateCollectionName.class, () -> book.create(ZWSP + "Офис"));
    }
}

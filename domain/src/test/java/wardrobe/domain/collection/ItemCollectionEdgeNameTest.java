package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.collection.CollectionCatalog.item;

import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemStatus;

/** Names that differ only by invisible characters at the edges are the same name. */
class ItemCollectionEdgeNameTest {
    private static final String ZWSP = "\u200B";
    private static final String BOM = "\uFEFF";
    private static final String ZWJ = "\u200D";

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

    @Test
    void controlCharactersAreStillRefusedAfterTrimming() {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName(ZWSP + "Оф\u0007ис" + ZWSP));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName(ZWSP + "\u0000" + ZWSP));
    }

    @Test
    void aNameWithNoVisibleCharacterInsideIsStillRefused() {
        assertThrows(
                IllegalArgumentException.class, () -> ItemCollection.checkedName("\u00A0" + ZWSP + "\u3000"));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName("\u2028\u2029"));
    }

    /** A subdivision flag: black flag, the tag letters of {@code code}, cancel tag. */
    private static String flag(String code) {
        var flag = new StringBuilder(Character.toString(0x1F3F4));
        code.codePoints().forEach(c -> flag.appendCodePoint(0xE0000 + c));
        return flag.appendCodePoint(0xE007F).toString();
    }

    @Test
    void aSubdivisionFlagAtTheEdgeKeepsItsTags() {
        String england = flag("gbeng");
        String scotland = flag("gbsct");
        assertEquals("Англия " + england, ItemCollection.checkedName("Англия " + england));
        assertEquals(england + " Англия", ItemCollection.checkedName(ZWSP + england + " Англия"));
        assertNotEquals(ItemCollection.nameKey("Поездка " + england), ItemCollection.nameKey("Поездка " + scotland));
    }

    @Test
    void englandAndScotlandFlagNamesDoNotClash() {
        var book = new CollectionBook(new FakeCollectionStore(), new CollectionCatalog(item("shirt", ItemStatus.CLEAN)));
        book.create("Поездка " + flag("gbeng"));
        book.create("Поездка " + flag("gbsct"));
    }

    @Test
    void aPrependedConcatenationMarkAtTheStartIsKept() {
        assertEquals("\u0600123", ItemCollection.checkedName("\u0600123"));
        assertEquals("\u06DD12", ItemCollection.checkedName(ZWSP + "\u06DD12"));
        assertNotEquals(ItemCollection.nameKey("\u06DD12"), ItemCollection.nameKey("12"));
        for (int mark : new int[] {0x0601, 0x0605, 0x070F, 0x0890, 0x0891, 0x08E2, 0x110BD, 0x110CD}) {
            String name = Character.toString(mark) + "7";
            assertEquals(name, ItemCollection.checkedName(name));
        }
    }
}

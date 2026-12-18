package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemStatus;

/** Names that differ only in how «й»/«ё» are written (one letter vs «и» + U+0306) are one name, stored composed. */
class CollectionNameFormTest {
    private static final String COMPOSED = "Мой офис";
    private static final String DECOMPOSED = "Мои\u0306 офис";

    private final FakeCollectionStore store = new FakeCollectionStore();
    private final CollectionBook book = new CollectionBook(
            store, new CollectionCatalog(CollectionCatalog.item("shirt", ItemStatus.CLEAN)));

    @Test
    void theTwoFormsDifferAsStrings() {
        assertTrue(!COMPOSED.equals(DECOMPOSED));
        assertEquals(8, COMPOSED.length());
        assertEquals(9, DECOMPOSED.length());
    }

    @Test
    void aDecomposedNameClashesWithTheComposedOne() {
        var office = book.create(COMPOSED);

        var e = assertThrows(DuplicateCollectionName.class, () -> book.create(DECOMPOSED));
        assertEquals(office.id(), e.holder());
        assertEquals(1, store.all().size());
    }

    @Test
    void aComposedNameClashesWithTheDecomposedOne() {
        var office = book.create(DECOMPOSED);

        var e = assertThrows(DuplicateCollectionName.class, () -> book.create(COMPOSED));
        assertEquals(office.id(), e.holder());
    }

    @Test
    void renamingToTheOtherFormOfAnotherCollectionsNameClashes() {
        book.create(COMPOSED);
        var other = book.create("Дача");

        assertThrows(DuplicateCollectionName.class, () -> book.rename(other.id(), DECOMPOSED));
        assertEquals("Дача", store.find(other.id()).orElseThrow().name());
    }

    @Test
    void theStoredNameHasTheComposedLetter() {
        var office = book.create("  " + DECOMPOSED + " ");

        assertEquals(COMPOSED, office.name());
        assertEquals(COMPOSED, store.find(office.id()).orElseThrow().name());
        assertEquals(COMPOSED, ItemCollection.empty(new CollectionId("x"), DECOMPOSED).name());
        assertEquals(ItemCollection.nameKey(COMPOSED), ItemCollection.nameKey(DECOMPOSED));
    }

    @Test
    void capitalLettersAreComposedToo() {
        assertEquals("ЙЁ", ItemCollection.checkedName("И\u0306Е\u0308"));
        assertEquals(ItemCollection.nameKey("Ёлка"), ItemCollection.nameKey("е\u0308лка"));
    }

    @Test
    void lengthIsCountedAfterComposing() {
        // 20 × «й» + 20 × «ё», each decomposed: 80 code points before composing, 40 after.
        String decomposed = "и\u0306".repeat(20) + "е\u0308".repeat(20);
        assertEquals(80, decomposed.codePointCount(0, decomposed.length()));

        var name = ItemCollection.checkedName(decomposed);

        assertEquals(ItemCollection.MAX_NAME, name.codePointCount(0, name.length()));
        assertEquals("й".repeat(20) + "ё".repeat(20), name);
    }

    @Test
    void fortyOneLettersAfterComposingAreStillTooLong() {
        String decomposed = "и\u0306".repeat(41);

        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName(decomposed));
    }
}

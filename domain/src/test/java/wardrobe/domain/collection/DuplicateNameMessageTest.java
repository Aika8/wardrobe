package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DuplicateNameMessageTest {
    private final FakeCollectionStore store = new FakeCollectionStore();
    private final CollectionBook book = new CollectionBook(store, new CollectionCatalog());

    @Test
    void createNamesTheExistingCollectionByItsStoredName() {
        var weekend = book.create("Выходные");

        var e = assertThrows(DuplicateCollectionName.class, () -> book.create("выходные"));

        assertEquals("another collection is already called \"Выходные\"", e.getMessage());
        assertEquals("выходные", e.name());
        assertEquals(weekend.id(), e.holder());
        assertEquals("Выходные", e.holderName());
    }

    @Test
    void renameNamesTheExistingCollectionByItsStoredName() {
        var office = book.create("Офис");
        var summer = book.create("Лето");

        var e = assertThrows(DuplicateCollectionName.class, () -> book.rename(summer.id(), "ОФИС"));

        assertEquals("another collection is already called \"Офис\"", e.getMessage());
        assertEquals("ОФИС", e.name());
        assertEquals(office.id(), e.holder());
        assertEquals("Офис", e.holderName());
    }
}

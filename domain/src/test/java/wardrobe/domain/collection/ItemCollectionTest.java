package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemId;

class ItemCollectionTest {
    private static final CollectionId OFFICE = new CollectionId("ofis");

    @Test
    void collectionIdIsNotBlank() {
        assertThrows(IllegalArgumentException.class, () -> new CollectionId(" "));
        assertThrows(IllegalArgumentException.class, () -> new CollectionId(null));
    }

    @Test
    void nameIsTrimmed() {
        assertEquals("Офис", ItemCollection.empty(OFFICE, "  Офис \t").name());
    }

    @Test
    void nameHasOneToFortyCharacters() {
        assertEquals("О", ItemCollection.empty(OFFICE, "О").name());
        assertEquals(40, ItemCollection.empty(OFFICE, "я".repeat(40)).name().length());
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.empty(OFFICE, "я".repeat(41)));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.empty(OFFICE, "   "));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.empty(OFFICE, null));
    }

    @Test
    void fortyCharactersAreCountedAfterTrimming() {
        assertEquals(40, ItemCollection.empty(OFFICE, "  " + "a".repeat(40) + "  ").name().length());
    }

    @Test
    void itemsMayNotRepeat() {
        var shirt = new ItemId("shirt");
        assertThrows(IllegalArgumentException.class,
                () -> new ItemCollection(OFFICE, "Офис", List.of(shirt, new ItemId("skirt"), shirt)));
    }

    @Test
    void itemsAreAnImmutableCopy() {
        var input = new ArrayList<>(List.of(new ItemId("a")));
        var collection = new ItemCollection(OFFICE, "Офис", input);
        input.add(new ItemId("b"));

        assertEquals(List.of(new ItemId("a")), collection.items());
        assertThrows(UnsupportedOperationException.class, () -> collection.items().add(new ItemId("c")));
    }

    @Test
    void withAddsAtTheEndAndLeavesTheOriginal() {
        var empty = ItemCollection.empty(OFFICE, "Офис");
        var two = empty.with(new ItemId("b")).with(new ItemId("a"));

        assertEquals(List.of(new ItemId("b"), new ItemId("a")), two.items());
        assertTrue(empty.items().isEmpty());
    }

    @Test
    void withAnItemAlreadyThereIsTheSameCollection() {
        var one = ItemCollection.empty(OFFICE, "Офис").with(new ItemId("a"));
        assertSame(one, one.with(new ItemId("a")));
    }

    @Test
    void withoutKeepsTheOrderOfTheRest() {
        var three = new ItemCollection(OFFICE, "Офис", List.of(new ItemId("a"), new ItemId("b"), new ItemId("c")));
        assertEquals(List.of(new ItemId("a"), new ItemId("c")), three.without(new ItemId("b")).items());
        assertSame(three, three.without(new ItemId("x")));
    }

    @Test
    void nameKeyIgnoresCaseAndSpaces() {
        assertEquals(ItemCollection.nameKey("офис"), ItemCollection.nameKey(" ОФИС "));
    }
}

package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A collection name of only invisible or control characters is refused; ordinary names pass. */
class ItemCollectionNameTest {
    private static final CollectionId ID = new CollectionId("x");

    @ParameterizedTest
    @ValueSource(strings = {"\u0000", "\u200B", "\uFEFF", "\u200B\uFEFF", "\u0000\u0000", "\u041E\u0444\u0007\u0438\u0441"})
    void invisibleOrControlNameIsRefused(String name) {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.empty(ID, name));
    }

    @Test
    void plainNamePasses() {
        assertEquals("Офис", ItemCollection.empty(ID, "Офис").name());
    }

    @Test
    void nameWithSpacesIsTrimmed() {
        assertEquals("Офис 2", ItemCollection.empty(ID, " Офис 2 ").name());
    }

    @Test
    void emojiNamePasses() {
        assertEquals("\uD83D\uDC57", ItemCollection.empty(ID, "\uD83D\uDC57").name());
    }
}

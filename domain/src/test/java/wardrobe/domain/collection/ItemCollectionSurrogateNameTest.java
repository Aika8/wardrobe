package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** A lone UTF-16 surrogate shows as «�»; a name that holds one is refused, a well-formed pair is not. */
class ItemCollectionSurrogateNameTest {
    @Test
    void aLoneHighSurrogateIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName("\uD800"));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName("x\uD800"));
    }

    @Test
    void aLoneLowSurrogateIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName("\uDC00x"));
        assertThrows(IllegalArgumentException.class, () -> ItemCollection.checkedName("a\uDC00b"));
    }

    @Test
    void anEmojiIsAWellFormedPairAndStays() {
        assertEquals("👗", ItemCollection.checkedName("👗"));
        assertEquals("Платья 👗", ItemCollection.checkedName("Платья 👗"));
    }

    @Test
    void englandsFlagWithItsTagCharactersStays() {
        String england = "🏴󠁧󠁢󠁥󠁮󠁧󠁿";
        assertEquals(england, ItemCollection.checkedName(england));
    }
}

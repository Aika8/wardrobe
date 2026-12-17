package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Pattern;

/** The words the client shows on a card are read back by the parser (AUTO-20261204-3). */
class RussianClientWordsTest {

    @ParameterizedTest
    @ValueSource(strings = {"торжественный", "торжественная", "торжественное", "торжественные", " Торжественный "})
    void formalClientWordIsReadWithoutDoubt(String word) {
        ParsedCard read = CardParser.read("formality: " + word);
        assertEquals(Optional.of(Formality.FORMAL), read.draft().formality(), word);
        assertFalse(read.doubts().stream().anyMatch(d -> d.key().equals("formality")), read.doubts().toString());
    }

    @Test
    void parseGivesFormalForTheClientWord() {
        assertEquals(Optional.of(Formality.FORMAL), CardParser.parse("formality: торжественный").formality());
    }

    @Test
    void denimClientWordIsReadWithoutDoubt() {
        ParsedCard read = CardParser.read("fabric: джинса");
        assertEquals(Fabric.DENIM, read.draft().fabric());
        assertFalse(read.doubts().stream().anyMatch(d -> d.key().equals("fabric")), read.doubts().toString());
    }

    @Test
    void earlierWordsStillReadAsBefore() {
        assertEquals(Fabric.DENIM, CardParser.parse("fabric: деним").fabric());
        assertEquals(Optional.of(Formality.FORMAL), CardParser.parse("formality: официальный").formality());
    }

    @Test
    void floralPhraseStaysUnknown() {
        assertEquals(Pattern.UNKNOWN, CardParser.parse("pattern: в цветочек").pattern());
    }
}

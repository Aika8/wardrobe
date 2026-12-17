package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Pattern;
import wardrobe.domain.card.Doubt.Why;

/**
 * AUTO-20261204-6: the last-word rule of garment words (WR-106, {@code docs/cards.md}) is for {@code type} only.
 * A multi-word value of any other key is not read by its last word: it stays unknown with one unreadable doubt.
 */
class CardParserLastWordScopeTest {

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(delimiter = '|', value = {
        "colour    | dark blue",
        "colour    | темно синий",
        "colour    | light grey",
        "fabric    | stretch denim",
        "fabric    | натуральная кожа",
        "pattern   | small checked",
        "formality | very casual",
        "seasons   | late autumn"})
    void aMultiWordValueOfAnotherKeyStaysUnknown(String key, String value) {
        ParsedCard read = CardParser.read(key + ": " + value);
        CardDraft draft = read.draft();

        switch (key) {
            case "colour" -> assertEquals(Colour.UNKNOWN, draft.colour());
            case "fabric" -> assertEquals(Fabric.UNKNOWN, draft.fabric());
            case "pattern" -> assertEquals(Pattern.UNKNOWN, draft.pattern());
            case "formality" -> assertEquals(Optional.empty(), draft.formality());
            case "seasons" -> assertEquals(Set.of(), draft.seasons());
            default -> throw new AssertionError("no case for " + key);
        }
        List<Doubt> ofKey = read.doubts().stream().filter(d -> d.key().equals(key)).toList();
        assertEquals(List.of(new Doubt(key, value, Why.UNREADABLE)), ofKey);
    }
}

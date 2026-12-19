package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Pattern;

/**
 * AUTO-20261208-6: the pattern nouns a model writes instead of the adjective of {@code docs/cards.md} are read as the
 * pattern they name, as whole values only; longer phrases stay unknown with a doubt.
 */
class CardParserPatternNounsTest {

    @ParameterizedTest
    @CsvSource({
            "stripes, STRIPED", "stripe, STRIPED", "Stripes, STRIPED",
            "solid, PLAIN", "SOLID, PLAIN",
            "plaid, CHECKED", "check, CHECKED", "checks, CHECKED", "checkered, CHECKED", "chequered, CHECKED",
            "polka dot, DOTTED", "polka dots, DOTTED", "Polka Dots, DOTTED", "dots, DOTTED",
            "print, PRINTED", "принт, PRINTED", "Принт, PRINTED"})
    void aPatternNounIsItsPatternWithoutDoubt(String value, Pattern expected) {
        ParsedCard card = CardParser.read("pattern: " + value + "\n");

        assertEquals(expected, card.draft().pattern(), value);
        assertTrue(card.doubts().stream().noneMatch(doubt -> doubt.key().equals("pattern")), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"small checks", "floral print", "полоски", "в цветочек", "stripy"})
    void aLongerOrNearValueStaysUnknownWithAnUnreadableDoubt(String value) {
        ParsedCard card = CardParser.read("pattern: " + value + "\n");

        assertEquals(Pattern.UNKNOWN, card.draft().pattern(), value);
        List<Doubt> pattern = card.doubts().stream().filter(doubt -> doubt.key().equals("pattern")).toList();
        assertEquals(List.of(new Doubt("pattern", value, Doubt.Why.UNREADABLE)), pattern, value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"stripes", "solid", "plaid", "dots", "print"})
    void aPatternNounIsNotAType(String value) {
        ParsedCard card = CardParser.read("type: " + value + "\n");

        assertTrue(card.draft().type().isEmpty(), value);
    }
}

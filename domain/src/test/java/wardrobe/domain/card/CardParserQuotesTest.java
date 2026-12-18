package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Season;

/**
 * AUTO-20261206-8: one pair of quotes that wraps the whole value is not part of it; quotes inside a value, or quotes
 * that do not pair up around all of it, stay as written.
 */
class CardParserQuotesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "name: \"White tee\"|White tee",
        "name: «Белая футболка»|Белая футболка",
        "name: 'Navy jeans'|Navy jeans",
        "name: “Coat”|Coat",
        "name: „Пальто“|Пальто",
        "name:   \" White tee \"  |White tee",
        "name: **\"White tee\"**|White tee",
    })
    void onePairAroundTheWholeValueIsDropped(String line, String name) {
        assertEquals(Optional.of(name), CardParser.parse(line + "\n").name(), line);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "name: Пальто \"Осень\"|Пальто \"Осень\"",
        "name: \"Осень\" и \"Зима\"|\"Осень\" и \"Зима\"",
        "name: \"|\"",
        "name: «Coat\"|«Coat\"",
        "name: “Coat“|“Coat“",
        "name: 'Bob's coat'|'Bob's coat'",
    })
    void quotesNotWrappingTheWholeValueAreKept(String line, String name) {
        assertEquals(Optional.of(name), CardParser.parse(line + "\n").name(), line);
    }

    @Test
    void aQuotedColourIsReadWithoutDoubt() {
        ParsedCard card = CardParser.read("colour: \"white\"\n");
        assertEquals(Colour.WHITE, card.draft().colour());
        assertFalse(card.doubts().stream().anyMatch(d -> d.key().equals("colour")), card.doubts().toString());
    }

    @Test
    void quotedSeasonsAreRead() {
        assertEquals(EnumSet.of(Season.WINTER, Season.SPRING),
                CardParser.parse("seasons: \"winter, spring\"\n").seasons());
    }

    @Test
    void emptyQuotesAreAMissingName() {
        ParsedCard card = CardParser.read("name: \"\"\n");
        assertEquals(Optional.empty(), card.draft().name());
        assertTrue(card.doubts().contains(new Doubt("name", "", Doubt.Why.MISSING)), card.doubts().toString());
    }

    @Test
    void quotedAndUnquotedValuesAgree() {
        ParsedCard card = CardParser.read("colour: \"white\"\ncolour: white\n");
        assertEquals(Colour.WHITE, card.draft().colour());
    }
}

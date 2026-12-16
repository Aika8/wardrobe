package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;

/**
 * AUTO-20261215-13: Markdown emphasis is dropped from a value only when one run wraps the whole value; emphasis on
 * one word, or a lone {@code *}/{@code _} at one end, stays as written instead of being half-stripped.
 */
class CardParserEmphasisPairTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "name: **Navy** jeans|**Navy** jeans",
        "name: Top *new*|Top *new*",
        "name: snake_|snake_",
        "name: _snake|_snake",
        "name: **Navy** and **red**|**Navy** and **red**",
        "name: **Navy jeans*|**Navy jeans*",
        "name: _a_ and _b_|_a_ and _b_",
    })
    void emphasisNotWrappingTheWholeValueIsKept(String line, String name) {
        assertEquals(Optional.of(name), CardParser.parse(line + "\n").name(), line);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "name: **Navy jeans**|Navy jeans",
        "name: *Navy jeans*|Navy jeans",
        "name: __Navy jeans__|Navy jeans",
        "**Name:** **Navy jeans**|Navy jeans",
        "- **name**: Navy jeans|Navy jeans",
        "name: _snake_case_|snake_case",
    })
    void emphasisWrappingTheWholeValueIsDropped(String line, String name) {
        assertEquals(Optional.of(name), CardParser.parse(line + "\n").name(), line);
    }

    @ParameterizedTest
    @ValueSource(strings = {"**Type:** bottom", "**type**: bottom", "__type__: bottom", "*type*: bottom",
        "**Type:** **bottom**", "**Type** : bottom", "__type__ : bottom"})
    void anEmphasisedKeyIsReadAsAWhole(String line) {
        assertEquals(Optional.of(ItemType.BOTTOM), CardParser.parse(line + "\n").type(), line);
    }

    @ParameterizedTest
    @ValueSource(strings = {"formality: _smart_casual_", "formality: **smart_casual**", "formality: smart_casual"})
    void anIntrawordUnderscoreDoesNotStopTheWrapFromBeingDropped(String line) {
        assertEquals(Optional.of(Formality.SMART_CASUAL), CardParser.parse(line + "\n").formality(), line);
    }

    @ParameterizedTest
    @ValueSource(strings = {"name: *", "name: __", "name: ***", "name: ****", "**name**: **", "name: * *"})
    void aValueMadeOnlyOfEmphasisIsMissing(String line) {
        ParsedCard card = CardParser.read(line + "\n");
        assertEquals(Optional.empty(), card.draft().name(), line);
        assertTrue(card.doubts().contains(new Doubt("name", "", Doubt.Why.MISSING)), card.doubts() + " for " + line);
    }
}

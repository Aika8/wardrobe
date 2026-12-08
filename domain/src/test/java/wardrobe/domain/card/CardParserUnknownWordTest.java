package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Pattern;
import wardrobe.domain.card.Doubt.Why;

/** AUTO-20261206-7: the word "unknown" is not a reading; the field stays unknown and says why. */
class CardParserUnknownWordTest {

    private static List<Doubt> doubtsFor(ParsedCard read, String key) {
        return read.doubts().stream().filter(doubt -> doubt.key().equals(key)).toList();
    }

    @ParameterizedTest
    @CsvSource({
        "colour, unknown",
        "pattern, Unknown",
        "fabric, UNKNOWN",
        "type, unknown",
        "formality, unknown",
        "seasons, unknown"})
    void unknownIsAnUnreadableDoubtWithTheRawValue(String key, String value) {
        ParsedCard read = CardParser.read(key + ": " + value);

        assertEquals(List.of(new Doubt(key, value, Why.UNREADABLE)), doubtsFor(read, key));
    }

    @Test
    void unknownColourPatternFabricStayUnknown() {
        CardDraft draft = CardParser.read("colour: unknown\npattern: Unknown\nfabric: UNKNOWN").draft();

        assertEquals(Colour.UNKNOWN, draft.colour());
        assertEquals(Pattern.UNKNOWN, draft.pattern());
        assertEquals(Fabric.UNKNOWN, draft.fabric());
    }

    @Test
    void theReportedAnswerGivesThreeUnreadableDoubts() {
        ParsedCard read = CardParser.read(String.join("\n",
                "type: top", "colour: unknown", "pattern: unknown", "fabric: Unknown",
                "seasons: winter", "formality: casual", "name: Tee"));

        assertEquals(List.of(
                new Doubt("colour", "unknown", Why.UNREADABLE),
                new Doubt("pattern", "unknown", Why.UNREADABLE),
                new Doubt("fabric", "Unknown", Why.UNREADABLE)), read.doubts());
    }

    @Test
    void nameUnknownIsStillTheName() {
        ParsedCard read = CardParser.read("name: unknown");

        assertEquals(Optional.of("unknown"), read.draft().name());
        assertTrue(doubtsFor(read, "name").isEmpty());
    }

    @Test
    void aKnownColourIsStillReadWithNoDoubt() {
        ParsedCard read = CardParser.read("colour: white");

        assertEquals(Colour.WHITE, read.draft().colour());
        assertTrue(doubtsFor(read, "colour").isEmpty());
    }
}

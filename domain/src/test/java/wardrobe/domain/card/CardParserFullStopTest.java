package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * AUTO-20261208-8: one trailing full stop on a card value is not part of it (a model writing each line as a
 * sentence); the name keeps it as written; two stops, a lone stop or other punctuation stay unread.
 */
class CardParserFullStopTest {

    private static final String SENTENCES = """
            type: top.
            colour: white.
            pattern: plain.
            fabric: linen.
            seasons: spring, summer.
            formality: casual.
            name: Linen shirt.
            """;

    @Test
    void everyLineWrittenAsASentenceIsRead() {
        ParsedCard card = CardParser.read(SENTENCES);
        CardDraft draft = card.draft();
        assertEquals(Optional.of(ItemType.TOP), draft.type());
        assertEquals(Colour.WHITE, draft.colour());
        assertEquals(Pattern.PLAIN, draft.pattern());
        assertEquals(Fabric.LINEN, draft.fabric());
        assertEquals(EnumSet.of(Season.SPRING, Season.SUMMER), draft.seasons());
        assertEquals(Optional.of(Formality.CASUAL), draft.formality());
        assertEquals(Optional.of("Linen shirt."), draft.name());
        assertTrue(card.doubts().isEmpty(), card.doubts().toString());
    }

    @Test
    void aRussianWordWithAFullStopIsRead() {
        assertEquals(Colour.WHITE, CardParser.parse("colour: белый.\n").colour());
    }

    @ParameterizedTest
    @ValueSource(strings = {"white..", ".", "white!", "white?"})
    void otherwiseTheColourStaysUnknownWithTheValueAsWritten(String value) {
        ParsedCard card = CardParser.read("colour: " + value + "\n");
        assertEquals(Colour.UNKNOWN, card.draft().colour());
        List<Doubt> colour = card.doubts().stream().filter(d -> d.key().equals("colour")).toList();
        assertEquals(List.of(new Doubt("colour", value, Doubt.Why.UNREADABLE)), colour);
    }

    @ParameterizedTest
    @ValueSource(strings = {"type: .", "seasons: .", "seasons: spring.., summer"})
    void aLoneOrDoubledStopLeavesTypeAndSeasonsUnknown(String line) {
        ParsedCard card = CardParser.read(line + "\n");
        String key = line.substring(0, line.indexOf(':'));
        String value = line.substring(line.indexOf(':') + 1).strip();
        assertTrue(card.doubts().contains(new Doubt(key, value, Doubt.Why.UNREADABLE)), card.doubts().toString());
    }
}

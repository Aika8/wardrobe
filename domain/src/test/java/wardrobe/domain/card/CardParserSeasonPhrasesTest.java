package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Season;
import wardrobe.domain.card.Doubt.Why;

/** AUTO-20261206-9: a whole seasons value that is a season phrase reads as the seasons it names. */
class CardParserSeasonPhrasesTest {

    private static final String REST = """
            name: Item
            type: top
            colour: black
            pattern: plain
            fabric: cotton
            formality: casual
            """;

    @ParameterizedTest
    @ValueSource(strings = {"all", "All seasons", "all-season", "year-round", "круглый год", "все сезоны",
            "всесезонный", "всесезонная", "всесезонное", "всесезонные", "  ALL SEASONS  ", "Круглый год"})
    void anAllSeasonsPhraseGivesEverySeasonWithoutDoubt(String value) {
        ParsedCard read = CardParser.read(REST + "seasons: " + value + "\n");

        assertEquals(EnumSet.allOf(Season.class), read.draft().seasons(), value);
        assertEquals(List.of(), seasonsDoubts(read), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"демисезонный", "демисезонная", "демисезонное", "демисезонные", "Демисезонный"})
    void aMidSeasonPhraseGivesSpringAndAutumnWithoutDoubt(String value) {
        ParsedCard read = CardParser.read(REST + "seasons: " + value + "\n");

        assertEquals(EnumSet.of(Season.SPRING, Season.AUTUMN), read.draft().seasons(), value);
        assertEquals(List.of(), seasonsDoubts(read), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"winter, all", "зима и осень", "all, summer", "демисезонный, зима", "all year"})
    void aPhraseMixedWithOtherWordsStaysUnknownWithAnUnreadableDoubt(String value) {
        ParsedCard read = CardParser.read(REST + "seasons: " + value + "\n");

        assertEquals(Set.of(), read.draft().seasons(), value);
        assertEquals(List.of(new Doubt("seasons", value, Why.UNREADABLE)), seasonsDoubts(read), value);
    }

    @Test
    void commaSeparatedSeasonsAreStillReadAsBefore() {
        ParsedCard read = CardParser.read(REST + "seasons: зима, весна\n");

        assertEquals(EnumSet.of(Season.WINTER, Season.SPRING), read.draft().seasons());
        assertEquals(List.of(), seasonsDoubts(read));
    }

    private static List<Doubt> seasonsDoubts(ParsedCard read) {
        return read.doubts().stream().filter(doubt -> doubt.key().equals("seasons")).toList();
    }
}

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

/** AUTO-20261216-2: an empty part of the seasons value is not a season, so the seasons stay unknown with a doubt. */
class CardParserSeasonsEmptyPartTest {

    private static final String REST = """
            name: Item
            type: top
            colour: black
            pattern: plain
            fabric: cotton
            formality: casual
            """;

    @ParameterizedTest
    @ValueSource(strings = {",", "winter,,summer", "winter,", ",winter", "winter, ", "fall,"})
    void aSeasonsValueWithAnEmptyPartIsUnknownWithOneUnreadableDoubt(String value) {
        ParsedCard read = CardParser.read(REST + "seasons: " + value + "\n");

        assertEquals(Set.of(), read.draft().seasons(), value);
        assertEquals(List.of(new Doubt("seasons", value.strip(), Why.UNREADABLE)), seasonsDoubts(read), value);
    }

    @Test
    void seasonsWithoutAnEmptyPartAreStillReadWithoutDoubt() {
        ParsedCard read = CardParser.read(REST + "seasons: winter, summer\n");

        assertEquals(EnumSet.of(Season.WINTER, Season.SUMMER), read.draft().seasons());
        assertEquals(List.of(), seasonsDoubts(read));
    }

    private static List<Doubt> seasonsDoubts(ParsedCard read) {
        return read.doubts().stream().filter(doubt -> doubt.key().equals("seasons")).toList();
    }
}

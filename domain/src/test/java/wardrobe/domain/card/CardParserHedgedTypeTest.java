package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.card.Doubt.Why;

/** AUTO-20261215-9: a hedged several-word {@code type} stays unknown instead of being read by its last word. */
class CardParserHedgedTypeTest {

    private static final String REST = """
            name: Item
            colour: black
            pattern: plain
            fabric: cotton
            seasons: summer
            formality: casual
            """;

    @ParameterizedTest
    @ValueSource(strings = {
        "top or dress", "dress or top", "not a dress", "dress, not a skirt", "unsure, maybe a dress", "shoes or bag",
        "jacket / coat", "top and skirt", "платье или юбка", "не платье", "может быть платье"})
    void aHedgedTypeIsUnknownWithOneUnreadableDoubt(String value) {
        ParsedCard read = CardParser.read("type: " + value + "\n" + REST);

        assertEquals(Optional.empty(), read.draft().type(), value);
        assertEquals(List.of(new Doubt("type", value, Why.UNREADABLE)), typeDoubts(read), value);
    }

    @ParameterizedTest
    @CsvSource({
        "ankle boots, SHOES",
        "trench coat, OUTERWEAR",
        "shirt dress, DRESS",
        "кожаные ботинки, SHOES",
        "верхняя одежда, OUTERWEAR"})
    void anUnhedgedSeveralWordTypeIsStillReadWithoutDoubt(String value, ItemType expected) {
        ParsedCard read = CardParser.read("type: " + value + "\n" + REST);

        assertEquals(Optional.of(expected), read.draft().type(), value);
        assertEquals(List.of(), typeDoubts(read), value);
    }

    private static List<Doubt> typeDoubts(ParsedCard read) {
        return read.doubts().stream().filter(doubt -> doubt.key().equals("type")).toList();
    }
}

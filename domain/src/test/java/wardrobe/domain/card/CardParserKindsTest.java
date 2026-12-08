package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.card.Doubt.Why;

/** WR-114: the garment words of {@code docs/cards.md} («Garment words») read as an {@link ItemType}. */
class CardParserKindsTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "01-skirt", "02-russian-hoodie", "03-ankle-boots", "04-scarf", "05-cardigan", "06-jumpsuit",
        "07-trench-coat", "08-russian-jeans", "09-plural-sneakers", "10-russian-suit"})
    void everyFixtureReadsToItsExpectedCard(String fixture) throws IOException {
        String answer = resource(fixture + ".txt");
        ParsedCard read = CardParser.read(answer);

        assertEquals(resource(fixture + ".expected"), render(read.draft()), fixture);
        assertEquals(CardParser.parse(answer), read.draft(), fixture);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "01-skirt", "02-russian-hoodie", "03-ankle-boots", "04-scarf", "05-cardigan", "07-trench-coat",
        "08-russian-jeans", "09-plural-sneakers"})
    void aGarmentWordLeavesNoDoubt(String fixture) throws IOException {
        assertEquals(List.of(), CardParser.read(resource(fixture + ".txt")).doubts(), fixture);
    }

    @Test
    void theJumpsuitIsOneUnreadableTypeDoubtWithTheRawValue() throws IOException {
        assertEquals(List.of(new Doubt("type", "jumpsuit", Why.UNREADABLE)),
                CardParser.read(resource("06-jumpsuit.txt")).doubts());
    }

    @Test
    void theRussianSuitIsOneUnreadableTypeDoubtWithTheRawValue() throws IOException {
        assertEquals(List.of(new Doubt("type", "костюм", Why.UNREADABLE)),
                CardParser.read(resource("10-russian-suit.txt")).doubts());
    }

    @ParameterizedTest
    @CsvSource({
        "trench coat, OUTERWEAR",
        "кожаные ботинки, SHOES",
        "верхняя одежда, OUTERWEAR",
        "T-Shirts, TOP",
        "Платья, DRESS",
        "ankle   boots, SHOES",
        "shoes, SHOES"})
    void theWholeValueFirstThenTheLastWord(String value, ItemType expected) {
        assertEquals(Optional.of(expected), CardParser.parse("type: " + value + "\n").type(), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"denim jumpsuit", "overalls", "Комбинезон", "boots ankle-high", "skirtt", "кофта",
        "shirt dresss", "sets"})
    void anAmbiguousOrUnknownLastWordLeavesTheTypeUnknown(String value) {
        ParsedCard read = CardParser.read("type: " + value + "\n");

        assertEquals(Optional.empty(), read.draft().type(), value);
        assertEquals(new Doubt("type", value, Why.UNREADABLE), read.doubts().getFirst(), value);
    }

    @Test
    void garmentWordsNameOnlyTheType() {
        ParsedCard read = CardParser.read("colour: skirt\nfabric: coat\n");

        assertEquals(new Doubt("colour", "skirt", Why.UNREADABLE), read.doubts().get(1));
        assertEquals(new Doubt("fabric", "coat", Why.UNREADABLE), read.doubts().get(3));
    }

    /** The card in the {@code .expected} format of docs/cards.md. */
    private static String render(CardDraft draft) {
        String seasons = draft.seasons().isEmpty()
                ? "?"
                : draft.seasons().stream().map(Enum::name).collect(Collectors.joining(","));
        return "type: " + draft.type().map(Enum::name).orElse("?") + "\n"
                + "colour: " + draft.colour().name() + "\n"
                + "pattern: " + draft.pattern().name() + "\n"
                + "fabric: " + draft.fabric().name() + "\n"
                + "seasons: " + seasons + "\n"
                + "formality: " + draft.formality().map(Enum::name).orElse("?") + "\n"
                + "name: " + draft.name().orElse("?") + "\n";
    }

    /** A fixture of {@code card-kinds/}, read from the classpath (the domain has no file I/O). */
    private static String resource(String name) throws IOException {
        try (InputStream in = CardParserKindsTest.class.getResourceAsStream("/card-kinds/" + name)) {
            assertNotNull(in, "missing fixture " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

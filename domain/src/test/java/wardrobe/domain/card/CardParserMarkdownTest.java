package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.ItemType;

/**
 * AUTO-20261203-2: a card a chat model writes as a Markdown list or with bold keys is read as the plain card; prose
 * and keys we did not ask for are still skipped (docs/cards.md).
 */
class CardParserMarkdownTest {

    @ParameterizedTest
    @ValueSource(strings = {"- type: bottom", "* type: bottom", "• type: bottom", "**Type:** bottom",
        "**type**: bottom", "__type__: bottom"})
    void aListMarkerOrEmphasisAroundTheKeyIsReadThrough(String line) {
        ParsedCard card = CardParser.read(line + "\n");

        assertEquals(Optional.of(ItemType.BOTTOM), card.draft().type(), line);
        assertTrue(card.doubts().stream().noneMatch(doubt -> doubt.key().equals("type")), line);
    }

    @Test
    void boldAroundTheNameIsDropped() {
        assertEquals(Optional.of("Navy jeans"), CardParser.parse("- name: **Navy jeans**\n").name());
    }

    @Test
    void emphasisInsideAValueIsKept() {
        assertEquals(Optional.of("T-shirt *new* model"), CardParser.parse("name: T-shirt *new* model\n").name());
    }

    @Test
    void aListedKeyWeDidNotAskForIsStillSkipped() {
        assertEquals(CardDraft.unknown(), CardParser.parse("- note: anything\n"));
    }

    @Test
    void proseWithAColonIsStillSkipped() {
        assertEquals(CardDraft.unknown(), CardParser.parse("Sure! Note: I looked\n"));
    }

    @Test
    void aWholeCardAsAMarkdownListParsesToItsExpected() throws IOException {
        String fixture = "12-markdown-list-jeans";
        ParsedCard card = CardParser.read(resource(fixture + ".txt"));

        assertEquals(resource(fixture + ".expected"), render(card.draft()), fixture);
        assertEquals(0, card.doubts().size(), card.doubts().toString());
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

    private static String resource(String name) throws IOException {
        try (InputStream in = CardParserMarkdownTest.class.getResourceAsStream("/cards/" + name)) {
            assertNotNull(in, "missing fixture " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

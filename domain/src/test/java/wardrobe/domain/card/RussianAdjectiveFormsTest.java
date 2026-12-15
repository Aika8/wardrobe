package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Formality;
import wardrobe.domain.Pattern;

/** The adjective words of patterns and formality are read in every form, as colours are (AUTO-20261203-1). */
class RussianAdjectiveFormsTest {

    @Test
    void neuterPatternAndFormalityAreRead() {
        CardDraft draft = CardParser.parse("pattern: однотонное\nformality: повседневное");
        assertEquals(Pattern.PLAIN, draft.pattern());
        assertEquals(Optional.of(Formality.CASUAL), draft.formality());
    }

    @ParameterizedTest
    @ValueSource(strings = {"однотонный", "однотонная", "однотонное", "однотонные", "Однотонные "})
    void plainInEveryForm(String word) {
        assertEquals(Pattern.PLAIN, CardParser.parse("pattern: " + word).pattern(), word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"цветочный", "цветочная", "цветочное", "цветочные"})
    void floralInEveryForm(String word) {
        assertEquals(Pattern.FLORAL, CardParser.parse("pattern: " + word).pattern(), word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"спортивный", "спортивная", "спортивное", "спортивные"})
    void sportInEveryForm(String word) {
        assertFormality(Formality.SPORT, word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"повседневный", "повседневная", "повседневное", "повседневные"})
    void casualInEveryForm(String word) {
        assertFormality(Formality.CASUAL, word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"деловой", "деловая", "деловое", "деловые"})
    void businessInEveryForm(String word) {
        assertFormality(Formality.BUSINESS, word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"официальный", "официальная", "официальное", "официальные"})
    void formalInEveryForm(String word) {
        assertFormality(Formality.FORMAL, word);
    }

    @Test
    void wordsOutsideTheTableStayUnknown() {
        assertEquals(Pattern.UNKNOWN, CardParser.parse("pattern: в цветочек").pattern());
        assertEquals(Pattern.UNKNOWN, CardParser.parse("pattern: полоски").pattern());
        assertEquals(Optional.empty(), CardParser.parse("formality: нарядное").formality());
    }

    @Test
    void agreedAnswerLeavesNoDoubtOnPatternOrFormality() {
        ParsedCard read = CardParser.read("pattern: однотонные\nformality: повседневная");
        List<String> keys = read.doubts().stream().map(Doubt::key).toList();
        assertTrue(!keys.contains("pattern") && !keys.contains("formality"), keys.toString());
    }

    @Test
    void neuterCoatFixtureParses() throws IOException {
        String fixture = "11-russian-neuter-coat";
        assertEquals(resource(fixture + ".expected"), render(CardParser.parse(resource(fixture + ".txt"))));
    }

    private static void assertFormality(Formality expected, String word) {
        assertEquals(Optional.of(expected), CardParser.parse("formality: " + word).formality(), word);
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
        try (InputStream in = RussianAdjectiveFormsTest.class.getResourceAsStream("/cards/" + name)) {
            assertNotNull(in, "missing fixture " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}

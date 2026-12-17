package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.card.CardDraft;
import wardrobe.domain.card.CardParser;
import wardrobe.domain.card.ParsedCard;

/**
 * The word the card screen shows for a value ({@code client/src/labels.ts}) reads back as that value on a card
 * ({@link CardParser}, word table {@code RussianWords}), so a person or a model copying the app's own word is
 * understood (AUTO-20261204-9). Exceptions are listed here by name; {@code UNKNOWN} words are not values.
 */
class ClientLabelsReadBackTest {

    /** At least this many labels must be read, so a reader that finds nothing cannot pass. */
    private static final int MIN_LABELS = 40;

    /** «в цветочек» is kept unknown on purpose (AUTO-20261203-1). */
    private static final Set<String> EXCEPTIONS = Set.of("PATTERN_LABEL.FLORAL");

    /** The client table, the card key it labels and the enum it names. */
    private static final Map<String, Table> TABLES = Map.of(
            "TYPE_LABEL", new Table("type", ItemType.class),
            "COLOUR_LABEL", new Table("colour", Colour.class),
            "PATTERN_LABEL", new Table("pattern", wardrobe.domain.Pattern.class),
            "FABRIC_LABEL", new Table("fabric", Fabric.class),
            "SEASON_LABEL", new Table("seasons", Season.class),
            "FORMALITY_LABEL", new Table("formality", Formality.class));

    record Table(String key, Class<? extends Enum<?>> type) {}

    record Label(String table, String constant, String word) {
        @Override
        public String toString() {
            return table + "." + constant + " «" + word + "»";
        }
    }

    private static final Pattern BLOCK = Pattern.compile(
            "export const (\\w+): Record<[^>]*> = \\{(.*?)\\n};", Pattern.DOTALL);
    private static final Pattern ENTRY = Pattern.compile("^\\s*(\\w+): '([^']*)',\\s*$", Pattern.MULTILINE);

    static List<Label> labels() throws IOException {
        Path file = Path.of(System.getProperty("user.dir")).resolve("../client/src/labels.ts").normalize();
        assertTrue(Files.isRegularFile(file), () -> "client labels file not found: " + file);
        String source = Files.readString(file, StandardCharsets.UTF_8);
        List<Label> labels = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        Matcher block = BLOCK.matcher(source);
        while (block.find()) {
            String table = block.group(1);
            if (!TABLES.containsKey(table)) {
                continue;
            }
            seen.add(table);
            Matcher entry = ENTRY.matcher(block.group(2));
            while (entry.find()) {
                String constant = entry.group(1);
                if (!constant.equals("UNKNOWN") && !EXCEPTIONS.contains(table + "." + constant)) {
                    labels.add(new Label(table, constant, entry.group(2)));
                }
            }
        }
        assertEquals(TABLES.keySet(), seen, "every client table must be found in " + file);
        return labels;
    }

    @Test
    void enoughLabelsAreRead() throws IOException {
        int read = labels().size();
        assertTrue(read >= MIN_LABELS, () -> "only " + read + " labels read from client/src/labels.ts");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("labels")
    void theShownWordReadsBackAsItsValue(Label label) {
        Table table = TABLES.get(label.table());
        ParsedCard card = CardParser.read(table.key() + ": " + label.word());

        assertEquals(Optional.of(constant(table.type(), label.constant())), value(card.draft(), table.key()),
                () -> label + " read as " + card);
        assertTrue(card.doubts().stream().noneMatch(d -> d.key().equals(table.key())),
                () -> label + " left a doubt: " + card.doubts());
    }

    @ParameterizedTest
    @ValueSource(strings = {"торжественная", "торжественное", "торжественные"})
    void everyFormOfTheFormalWordReadsAsFormal(String word) {
        ParsedCard card = CardParser.read("formality: " + word);

        assertEquals(Optional.of(Formality.FORMAL), card.draft().formality());
        assertTrue(card.doubts().stream().noneMatch(d -> d.key().equals("formality")), card.doubts()::toString);
    }

    private static Enum<?> constant(Class<? extends Enum<?>> type, String name) {
        for (Enum<?> value : type.getEnumConstants()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        throw new AssertionError("no constant " + name + " in " + type.getSimpleName());
    }

    private static Optional<?> value(CardDraft draft, String key) {
        return switch (key) {
            case "type" -> draft.type();
            case "colour" -> known(draft.colour(), Colour.UNKNOWN);
            case "pattern" -> known(draft.pattern(), wardrobe.domain.Pattern.UNKNOWN);
            case "fabric" -> known(draft.fabric(), Fabric.UNKNOWN);
            case "seasons" -> draft.seasons().size() == 1
                    ? Optional.of(draft.seasons().iterator().next()) : Optional.empty();
            case "formality" -> draft.formality();
            default -> throw new AssertionError("no card key " + key);
        };
    }

    private static Optional<?> known(Enum<?> value, Enum<?> unknown) {
        return value == unknown ? Optional.empty() : Optional.of(value);
    }
}

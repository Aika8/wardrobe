package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemType;
import wardrobe.domain.card.CardParser;
import wardrobe.domain.card.Doubt;
import wardrobe.domain.card.ParsedCard;

/**
 * The «Garment words» section of {@code docs/cards.md} is the specification of WR-114. This test reads every word of
 * its table and of its «Ambiguous words stay unknown» list from the document itself and runs each through
 * {@link CardParser#read}, so the document and the parser's word table cannot drift apart silently
 * (AUTO-20261204-7). It never edits the table: a word that fails is a finding, not a fix.
 */
class GarmentWordsDocTest {

    /** At least this many table words must be read, so a reader that finds nothing cannot pass. */
    private static final int MIN_WORDS = 80;

    /** One word of the table: as written, the enum of its row, and the row as written (for the failure message). */
    record Word(String word, ItemType type, String row) {}

    private static final Pattern TYPE_CELL = Pattern.compile("`([A-Z_]+)`");
    private static final Pattern EXAMPLE =
            Pattern.compile("[\"«]([^\"»]+)[\"»]\\s*→\\s*[^→]+?→\\s*(?:`([A-Z_]+)`|(unknown))");

    @Test
    void everyTableWordReadsAsTheTypeOfItsRow() throws IOException {
        List<Word> words = tableWords(section());
        assertTrue(words.size() >= MIN_WORDS,
                () -> "expected at least " + MIN_WORDS + " words in the «Garment words» table of docs/cards.md, read "
                        + words.size());
        List<String> problems = new ArrayList<>();
        for (Word w : words) {
            for (String written : List.of(w.word(), capitalised(w.word()))) {
                ParsedCard card = CardParser.read("type: " + written);
                Optional<ItemType> type = card.draft().type();
                List<Doubt> typeDoubts = typeDoubts(card);
                if (!type.equals(Optional.of(w.type())) || !typeDoubts.isEmpty()) {
                    problems.add("'" + written + "' → " + type + " " + typeDoubts + ", expected " + w.type()
                            + " (row: " + w.row() + ")");
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> "docs/cards.md «Garment words»:\n" + String.join("\n", problems));
    }

    @Test
    void everyAmbiguousWordStaysUnknownWithADoubt() throws IOException {
        List<String> words = ambiguousWords(section());
        assertTrue(words.size() >= 5, () -> "expected the ambiguous word list in docs/cards.md, read " + words);
        List<String> problems = new ArrayList<>();
        for (String word : words) {
            for (String written : List.of(word, capitalised(word))) {
                ParsedCard card = CardParser.read("type: " + written);
                List<Doubt> typeDoubts = typeDoubts(card);
                boolean unreadable = typeDoubts.size() == 1 && typeDoubts.get(0).why() == Doubt.Why.UNREADABLE;
                if (card.draft().type().isPresent() || !unreadable) {
                    problems.add("'" + written + "' → " + card.draft().type() + " " + typeDoubts
                            + ", expected unknown with an UNREADABLE doubt (ambiguous list)");
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> "docs/cards.md «Ambiguous words stay unknown»:\n"
                + String.join("\n", problems));
    }

    @Test
    void theSeveralWordExamplesReadAsTheSectionSays() throws IOException {
        String section = section();
        List<String> problems = new ArrayList<>();
        Matcher m = EXAMPLE.matcher(section);
        List<String> seen = new ArrayList<>();
        while (m.find()) {
            String value = m.group(1);
            Optional<ItemType> expected = m.group(2) == null ? Optional.empty() : Optional.of(ItemType.valueOf(m.group(2)));
            seen.add(value);
            check(value, expected, problems);
        }
        assertEquals(List.of("ankle boots", "trench coat", "denim jumpsuit", "кожаные ботинки"), seen,
                "the arrow examples read from «Several words: the last word decides»");
        // «верхняя одежда» "still reads as one phrase": WR-013's Russian word for outerwear.
        assertTrue(section.contains("«верхняя одежда»"), "the section names «верхняя одежда»");
        check("верхняя одежда", Optional.of(ItemType.OUTERWEAR), problems);
        assertTrue(problems.isEmpty(), () -> "docs/cards.md «Several words»:\n" + String.join("\n", problems));
    }

    @Test
    void aTableRowIsSplitIntoItsWords() {
        List<Word> words = tableWords("""
                | Words (English) | Words (Russian) | `ItemType` |
                |---|---|---|
                | dress, dresses | платье, платья | `DRESS` |
                """);
        assertEquals(List.of("dress", "dresses", "платье", "платья"), words.stream().map(Word::word).toList());
        assertTrue(words.stream().allMatch(w -> w.type() == ItemType.DRESS));
    }

    private static void check(String value, Optional<ItemType> expected, List<String> problems) {
        ParsedCard card = CardParser.read("type: " + value);
        List<Doubt> typeDoubts = typeDoubts(card);
        boolean ok = expected.isPresent()
                ? card.draft().type().equals(expected) && typeDoubts.isEmpty()
                : card.draft().type().isEmpty() && !typeDoubts.isEmpty();
        if (!ok) {
            problems.add("'" + value + "' → " + card.draft().type() + " " + typeDoubts + ", expected "
                    + expected.map(Enum::name).orElse("unknown with a doubt"));
        }
    }

    private static List<Doubt> typeDoubts(ParsedCard card) {
        return card.doubts().stream().filter(d -> d.key().equals("type")).toList();
    }

    private static String capitalised(String word) {
        return word.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + word.substring(1);
    }

    /** The lines between {@code ## Garment words} and the next {@code ## } heading. */
    private static String section() throws IOException {
        Path doc = Path.of(System.getProperty("user.dir")).resolve("../docs/cards.md").normalize();
        assertTrue(Files.isRegularFile(doc), () -> "docs/cards.md not found at " + doc);
        List<String> lines = Files.readAllLines(doc, StandardCharsets.UTF_8);
        int start = lines.indexOf("## Garment words");
        assertTrue(start >= 0, "docs/cards.md has no '## Garment words' heading");
        StringBuilder out = new StringBuilder();
        for (int i = start + 1; i < lines.size() && !lines.get(i).startsWith("## "); i++) {
            out.append(lines.get(i)).append('\n');
        }
        return out.toString();
    }

    /** Every word of the first two cells of each table row, mapped to the row's third-cell enum. */
    private static List<Word> tableWords(String section) {
        List<Word> words = new ArrayList<>();
        for (String line : section.split("\n")) {
            String row = line.strip();
            if (!row.startsWith("|") || row.startsWith("|---")) {
                continue;
            }
            String[] cells = row.substring(1).split("\\|");
            if (cells.length < 3) {
                continue;
            }
            Matcher type = TYPE_CELL.matcher(cells[2].strip());
            if (!type.matches() || type.group(1).equals("ItemType")) {
                continue; // the header row
            }
            ItemType itemType = ItemType.valueOf(type.group(1));
            for (int c = 0; c < 2; c++) {
                for (String word : cells[c].split(",")) {
                    if (!word.isBlank()) {
                        words.add(new Word(word.strip(), itemType, row));
                    }
                }
            }
        }
        return words;
    }

    /** The comma list after the (last) colon of the {@code **Ambiguous words stay unknown**} paragraph, to its first stop. */
    private static List<String> ambiguousWords(String section) {
        int start = section.indexOf("**Ambiguous words stay unknown**");
        assertTrue(start >= 0, "docs/cards.md has no '**Ambiguous words stay unknown**' paragraph");
        // The paragraph has a colon inside (`type: ?`) too; the list follows the last colon before the full stop.
        int stop = section.indexOf('.', start);
        int colon = stop < 0 ? -1 : section.lastIndexOf(':', stop);
        assertTrue(colon >= 0 && stop > colon, "the ambiguous word list has no colon or full stop");
        List<String> words = new ArrayList<>();
        for (String word : section.substring(colon + 1, stop).split(",")) {
            if (!word.isBlank()) {
                words.add(word.strip());
            }
        }
        return words;
    }
}

package wardrobe.domain.card;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * Reads a model answer in the card format of {@code docs/cards.md} into a {@link CardDraft}: one {@code key: value}
 * per line, keys and values case-insensitive, whitespace trimmed, enum words in English or in the Russian of
 * {@link RussianWords}; {@code type} also as a garment word of that table ("skirt", «худи»), the last word deciding
 * a value of several words ("ankle boots").
 *
 * <p>A value that is not a word of its list, a key that is missing, or a key given twice with different values
 * leaves the field unknown — never guessed, never "the first one wins" (intent 01, invariant 5); {@link #read} says
 * which and why, as {@link Doubt}s (WR-014). Every line that
 * is not {@code key: value} with a key of the format is skipped: prose around the card, Markdown code fences, keys
 * we did not ask for ({@code brand:}, {@code size:}). Plain Java: no JSON library, no I/O.
 */
public final class CardParser {

    private static final String NAME = "name";
    private static final String TYPE = "type";
    private static final String COLOUR = "colour";
    private static final String PATTERN = "pattern";
    private static final String FABRIC = "fabric";
    private static final String SEASONS = "seasons";
    private static final String FORMALITY = "formality";
    private static final Set<String> KEYS = Set.of(NAME, TYPE, COLOUR, PATTERN, FABRIC, SEASONS, FORMALITY);
    /** One Markdown list marker at the start of a line, with the spaces after it. */
    private static final java.util.regex.Pattern LIST_MARKER = java.util.regex.Pattern.compile("^\\s*[-*\u2022]\\s+");
    /** Markdown emphasis characters at the start or the end of a key or a value. */
    private static final java.util.regex.Pattern EMPHASIS_AT_ENDS = java.util.regex.Pattern.compile("^[*_]+|[*_]+$");

    /**
     * Words that make a several-word {@code type} value hedged: a model that hesitates names two kinds ("top or
     * dress", «не платье», "maybe a dress"), and reading the last word would silently pick one for it (intent 01,
     * invariant 5). A hedged value is not read by its last word; the type stays unknown with a doubt.
     */
    private static final Set<String> HEDGE_WORDS = Set.of(
            "or", "and", "not", "no", "maybe", "perhaps", "possibly", "probably", "unsure", "either", "with",
            "или", "либо", "и", "не", "нет", "может", "возможно", "наверное", "похоже", "с");

    /** Characters that make a several-word {@code type} value hedged, for the same reason as {@link #HEDGE_WORDS}. */
    private static final String HEDGE_CHARACTERS = ",/;?(|&+";

    private CardParser() {
    }

    /** The card the answer describes; fields the answer does not give clearly stay unknown. */
    public static CardDraft parse(String answer) {
        return read(answer).draft();
    }

    /**
     * The card the answer describes and, for each field left unknown, a {@link Doubt} naming the key, the raw value
     * and why: {@code MISSING} (no line or no value), {@code UNREADABLE} (not a word of the list) or
     * {@code CONFLICTING} (given twice differently). Doubts come in the key order of {@code docs/cards.md}.
     */
    public static ParsedCard read(String answer) {
        Map<String, List<String>> values = valuesByKey(answer == null ? "" : answer);
        List<Doubt> doubts = new ArrayList<>();
        Optional<ItemType> type = field(values, TYPE, CardParser::type, doubts);
        Colour colour = field(values, COLOUR, word -> word(Colour.class, word), doubts).orElse(Colour.UNKNOWN);
        Pattern pattern = field(values, PATTERN, word -> word(Pattern.class, word), doubts).orElse(Pattern.UNKNOWN);
        Fabric fabric = field(values, FABRIC, word -> word(Fabric.class, word), doubts).orElse(Fabric.UNKNOWN);
        Set<Season> seasons = field(values, SEASONS, CardParser::seasons, doubts).orElse(Set.of());
        Optional<Formality> formality = field(values, FORMALITY, word -> word(Formality.class, word), doubts);
        Optional<String> name = field(values, NAME, Optional::of, doubts);
        return new ParsedCard(new CardDraft(name, type, colour, pattern, fabric, seasons, formality), doubts);
    }

    /**
     * Every trimmed value per known key, in the order the answer gives them. Markdown a chat model wraps the card in
     * is read through (AUTO-20261203-2, DECISIONS.md): one leading list marker ({@code - }, {@code * }, {@code • })
     * is dropped before the line is split, and {@code *} and {@code _} at both ends of the key and of the value
     * ({@code **Type:** bottom}, {@code __type__: bottom}, {@code name: **Navy jeans**}); nothing inside a value is
     * touched. The key must still be exactly one of {@link #KEYS}, so prose stays skipped.
     */
    private static Map<String, List<String>> valuesByKey(String answer) {
        Map<String, List<String>> values = new LinkedHashMap<>();
        for (String raw : answer.split("\\R")) {
            String line = LIST_MARKER.matcher(raw).replaceFirst("");
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = unemphasised(line.substring(0, colon)).toLowerCase(Locale.ROOT);
            if (KEYS.contains(key)) {
                values.computeIfAbsent(key, k -> new ArrayList<>()).add(unemphasised(line.substring(colon + 1)));
            }
        }
        return values;
    }

    /** The text trimmed, without Markdown emphasis ({@code *}, {@code _}) at either end, trimmed again. */
    private static String unemphasised(String text) {
        return EMPHASIS_AT_ENDS.matcher(text.strip()).replaceAll("").strip();
    }

    /**
     * The key's value read by {@code reader}, if the answer gives it once (or several times alike, ignoring case)
     * and the reader understands it; otherwise empty, with the reason added to {@code doubts}.
     */
    private static <T> Optional<T> field(Map<String, List<String>> values, String key,
            Function<String, Optional<T>> reader, List<Doubt> doubts) {
        List<String> given = values.getOrDefault(key, List.of());
        if (given.isEmpty()) {
            doubts.add(new Doubt(key, "", Doubt.Why.MISSING));
            return Optional.empty();
        }
        String first = given.getFirst();
        if (!given.stream().allMatch(value -> value.equalsIgnoreCase(first))) {
            doubts.add(new Doubt(key, String.join(Doubt.SEPARATOR, given), Doubt.Why.CONFLICTING));
            return Optional.empty();
        }
        if (first.isEmpty()) {
            doubts.add(new Doubt(key, "", Doubt.Why.MISSING));
            return Optional.empty();
        }
        Optional<T> read = reader.apply(first);
        if (read.isEmpty()) {
            doubts.add(new Doubt(key, first, Doubt.Why.UNREADABLE));
        }
        return read;
    }

    /**
     * The enum constant named by the word, ignoring case ({@code smart_casual} names {@code SMART_CASUAL}), or by its
     * Russian word in {@link RussianWords}; a word in neither language is empty. The constant {@code UNKNOWN} is never
     * named by a word: "unknown" leaves the field unknown with an {@code UNREADABLE} doubt, as any other unread word.
     */
    private static <E extends Enum<E>> Optional<E> word(Class<E> type, String word) {
        String wanted = word.strip().toUpperCase(Locale.ROOT);
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals("UNKNOWN")) {
                continue; // "unknown" is not a reading: the field stays unknown with a doubt (DECISIONS.md)
            }
            if (constant.name().equals(wanted)) {
                return Optional.of(constant);
            }
        }
        return RussianWords.lookup(type, word);
    }

    /**
     * The item type named by the whole value (an enum word, a Russian word or a garment word of {@code docs/cards.md});
     * if no table has the whole value and it has several words, by its last word alone ("ankle boots" → boots →
     * {@code SHOES}). The earlier words are never looked up; an ambiguous or unknown last word leaves the type unknown,
     * and so does a hedged value ({@link #HEDGE_WORDS}, {@link #HEDGE_CHARACTERS}) — it is not read by its last word.
     */
    private static Optional<ItemType> type(String value) {
        Optional<ItemType> whole = word(ItemType.class, value);
        if (whole.isPresent()) {
            return whole;
        }
        String[] words = value.strip().split("\\s+");
        if (words.length < 2 || hedged(value)) {
            return Optional.empty();
        }
        return word(ItemType.class, words[words.length - 1]);
    }

    /** Whether the value holds a hedge character or a hedge word, after lower-casing and «ё» → «е». */
    private static boolean hedged(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (char c : HEDGE_CHARACTERS.toCharArray()) {
            if (lower.indexOf(c) >= 0) {
                return true;
            }
        }
        for (String w : lower.strip().split("\\s+")) {
            if (HEDGE_WORDS.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** Comma-separated seasons; if any word is not a season, the seasons are unknown (empty), not partly guessed. */
    private static Optional<Set<Season>> seasons(String value) {
        EnumSet<Season> seasons = EnumSet.noneOf(Season.class);
        for (String part : value.split(",")) {
            Optional<Season> season = word(Season.class, part);
            if (season.isEmpty()) {
                return Optional.empty();
            }
            seasons.add(season.get());
        }
        return Optional.of(seasons);
    }
}

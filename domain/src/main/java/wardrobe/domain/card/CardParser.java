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
    /**
     * English spellings that name the same key or word as the card format (AUTO-20261203-3, DECISIONS.md): American
     * {@code color} is the key {@code colour}, {@code gray} is {@code GREY}, {@code fall} is {@code AUTUMN}. Not a
     * closest match: only these exact words. The only Russian table stays {@link RussianWords}. The fibres
     * {@code polyester}, {@code acrylic} and {@code nylon} are synthetic by definition, so they are {@code SYNTHETIC}
     * (AUTO-20261206-11); viscose and blends are not taken.
     */
    private static final Map<String, String> KEY_ALIASES = Map.of("color", COLOUR);
    private static final Map<String, Enum<?>> WORD_ALIASES = Map.of(
            "GRAY", Colour.GREY, "FALL", Season.AUTUMN,
            "POLYESTER", Fabric.SYNTHETIC, "ACRYLIC", Fabric.SYNTHETIC, "NYLON", Fabric.SYNTHETIC);
    /**
     * English phrases that name a set of seasons as the whole value (AUTO-20261206-9, DECISIONS.md), looked up
     * lower-cased before the comma split. The Russian ones are in {@link RussianWords#seasonPhrase}.
     */
    private static final Map<String, Set<Season>> SEASON_PHRASES = Map.of(
            "all", EnumSet.allOf(Season.class),
            "all seasons", EnumSet.allOf(Season.class),
            "all-season", EnumSet.allOf(Season.class),
            "year-round", EnumSet.allOf(Season.class));
    /** Spaces and hyphens between the words of a formality ({@code smart casual}, {@code Smart-casual}). */
    private static final java.util.regex.Pattern WORD_GAP = java.util.regex.Pattern.compile("[\\s-]+");
    /**
     * A key in Markdown emphasis at the start of a line, the colon inside ({@code **Type:** bottom}) or after it
     * ({@code **type**: bottom}, {@code __type__: bottom}, {@code **Type** : bottom}): the same run of {@code *}/{@code _}
     * on both sides of the key. Group 2 is the key, group 3 the rest of the line (the value).
     */
    private static final java.util.regex.Pattern EMPHASISED_KEY =
            java.util.regex.Pattern.compile("^\\s*([*_]+)([^*_:]+)(?::\\1|\\1\\s*:)(.*)$");
    /** A value made only of emphasis characters (and spaces): no value at all. */
    private static final java.util.regex.Pattern ONLY_EMPHASIS = java.util.regex.Pattern.compile("^[*_\\s]+$");
    /** A value wholly wrapped in one run of {@code *}/{@code _}: the same run at the start and at the end. */
    private static final java.util.regex.Pattern EMPHASIS_AROUND =
            java.util.regex.Pattern.compile("^([*_]+)([^*_](?:.*[^*_])?)\\1$");

    /** Opening quote marks; the closing mark of each is the character at the same place in {@link #QUOTE_CLOSINGS}. */
    private static final String QUOTE_OPENINGS = "\"'«“„";
    private static final String QUOTE_CLOSINGS = "\"'»”“";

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
     * is dropped before the line is split; a key in emphasis is recognised as a whole ({@code **Type:** bottom},
     * {@code **type**: bottom}, {@code __type__: bottom}); and emphasis wrapping the whole value is dropped
     * ({@code name: **Navy jeans**}). Emphasis on part of a value ({@code **Navy** jeans}, {@code Top *new*}) or a
     * lone {@code *}/{@code _} at one end ({@code snake_}) is kept as written (AUTO-20261215-13). The key must still
     * be exactly one of {@link #KEYS}, of {@link #KEY_ALIASES} or of the Russian keys of {@link RussianWords#key}
     * (AUTO-20261206-10), so prose stays skipped; a Russian key is collected under its English key ({@code цвет:} under
     * {@code colour}), and
     * a {@code color:} line is collected under {@code colour}, so {@code colour: grey} and {@code color: gray} conflict.
     * One pair of quotes wrapping the whole value is dropped after the emphasis ({@link #unquote}, AUTO-20261206-8).
     */
    private static Map<String, List<String>> valuesByKey(String answer) {
        Map<String, List<String>> values = new LinkedHashMap<>();
        for (String raw : answer.split("\\R")) {
            String line = LIST_MARKER.matcher(raw).replaceFirst("");
            String key;
            String value;
            java.util.regex.Matcher emphasisedKey = EMPHASISED_KEY.matcher(line);
            if (emphasisedKey.matches()) {
                key = emphasisedKey.group(2);
                value = emphasisedKey.group(3);
            } else {
                int colon = line.indexOf(':');
                if (colon < 0) {
                    continue;
                }
                key = line.substring(0, colon);
                value = line.substring(colon + 1);
            }
            String written = key.strip().toLowerCase(Locale.ROOT);
            key = KEY_ALIASES.getOrDefault(written, written);
            if (!KEYS.contains(key)) {
                key = RussianWords.key(written).orElse(key);
            }
            if (KEYS.contains(key)) {
                values.computeIfAbsent(key, k -> new ArrayList<>()).add(unquote(unemphasised(value)));
            }
        }
        return values;
    }

    /**
     * The value trimmed and, if one run of {@code *}/{@code _} wraps all of it (the same run at both ends, not inside),
     * without that run, trimmed again; otherwise the trimmed value as written. An intraword {@code _} (a letter or
     * digit on both sides, as in {@code smart_casual}) is never emphasis, so it does not count as the run inside.
     * A value made only of {@code *}/{@code _} ({@code **}) is empty, so the field stays unknown.
     */
    private static String unemphasised(String value) {
        String text = value.strip();
        if (ONLY_EMPHASIS.matcher(text).matches()) {
            return "";
        }
        java.util.regex.Matcher around = EMPHASIS_AROUND.matcher(text);
        if (around.matches() && !runInside(around.group(2), around.group(1))) {
            return around.group(2).strip();
        }
        return text;
    }

    /**
     * The value without one pair of quotes that wraps all of it ({@code "…"}, {@code '…'}, {@code «…»}, {@code “…”},
     * {@code „…“}), trimmed again; only when the first and last marks are a pair and no mark of that pair is inside
     * (AUTO-20261206-8, DECISIONS.md). Otherwise the value as given: {@code Пальто "Осень"}, {@code "Осень" и "Зима"}
     * and a lone {@code "} are kept as written.
     */
    private static String unquote(String value) {
        if (value.length() < 2) {
            return value;
        }
        char open = value.charAt(0);
        char close = value.charAt(value.length() - 1);
        int pair = QUOTE_OPENINGS.indexOf(open);
        if (pair < 0 || QUOTE_CLOSINGS.charAt(pair) != close) {
            return value;
        }
        String inner = value.substring(1, value.length() - 1);
        if (inner.indexOf(open) >= 0 || inner.indexOf(close) >= 0) {
            return value;
        }
        return inner.strip();
    }

    /** Whether {@code run} occurs in {@code inner} other than as an intraword {@code _} run. */
    private static boolean runInside(String inner, String run) {
        boolean underscores = run.chars().allMatch(c -> c == '_');
        for (int at = inner.indexOf(run); at >= 0; at = inner.indexOf(run, at + 1)) {
            int end = at + run.length();
            boolean intraword = underscores && at > 0 && end < inner.length()
                    && Character.isLetterOrDigit(inner.charAt(at - 1)) && Character.isLetterOrDigit(inner.charAt(end));
            if (!intraword) {
                return true;
            }
        }
        return false;
    }

    /**
     * The key's value read by {@code reader}, if the answer gives it once (or several times alike, ignoring case)
     * and the reader understands it; otherwise empty, with the reason added to {@code doubts}. For every key but
     * {@code name} (free text, kept as written) one trailing {@code .} is not part of the value: a model writing each
     * line as a sentence ({@code colour: white.}) is read as {@code white} (AUTO-20261208-8, DECISIONS.md). Only one,
     * only {@code .}: {@code white..}, {@code .} and {@code white!} stay unread. A doubt keeps the value as written.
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
        String value = !key.equals(NAME) && first.endsWith(".") ? first.substring(0, first.length() - 1) : first;
        Optional<T> read = reader.apply(value);
        if (read.isEmpty()) {
            doubts.add(new Doubt(key, first, Doubt.Why.UNREADABLE));
        }
        return read;
    }

    /**
     * The enum constant named by the word, ignoring case ({@code smart_casual} names {@code SMART_CASUAL}), or by its
     * Russian word in {@link RussianWords}; a word in neither language is empty. The constant {@code UNKNOWN} is never
     * named by a word: "unknown" leaves the field unknown with an {@code UNREADABLE} doubt, as any other unread word.
     * An English spelling of {@link #WORD_ALIASES} names its constant; in a formality, spaces and hyphens between
     * words read as {@code _} ({@code smart casual} names {@code SMART_CASUAL}).
     */
    private static <E extends Enum<E>> Optional<E> word(Class<E> type, String word) {
        String wanted = word.strip().toUpperCase(Locale.ROOT);
        if (type == Formality.class) {
            wanted = WORD_GAP.matcher(wanted).replaceAll("_");
        }
        Enum<?> alias = WORD_ALIASES.get(wanted);
        if (alias != null && type.isInstance(alias)) {
            return Optional.of(type.cast(alias));
        }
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

    /**
     * Comma-separated seasons; if any word is not a season, the seasons are unknown (empty), not partly guessed. An
     * empty part ({@code winter,}, {@code ,}) is not a season either (AUTO-20261216-2), so empty parts are kept.
     * A whole value that is a season phrase ({@code all seasons}, «демисезонный») is read as the seasons it names
     * (AUTO-20261206-9); a phrase never mixes with other words ({@code winter, all} stays unknown).
     */
    private static Optional<Set<Season>> seasons(String value) {
        Set<Season> phrase = SEASON_PHRASES.get(value.strip().toLowerCase(Locale.ROOT));
        if (phrase != null) {
            return Optional.of(EnumSet.copyOf(phrase));
        }
        Optional<Set<Season>> russian = RussianWords.seasonPhrase(value);
        if (russian.isPresent()) {
            return russian;
        }
        EnumSet<Season> seasons = EnumSet.noneOf(Season.class);
        for (String part : value.split(",", -1)) {
            Optional<Season> season = word(Season.class, part);
            if (season.isEmpty()) {
                return Optional.empty();
            }
            seasons.add(season.get());
        }
        return Optional.of(seasons);
    }
}

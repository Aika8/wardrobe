package wardrobe.domain;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Readable latin ids made from what a person typed ("Белая рубашка" → {@code belaya-rubashka}): the one slug rule
 * for new items and collections. Deterministic: the same name and the same taken ids always give the same id.
 */
public final class Slugs {
    /** Longest id, suffix included. */
    public static final int MAX_LENGTH = 40;
    /** The id of a name with nothing usable in it. */
    public static final String FALLBACK = "item";
    /**
     * Fixed route words that sit beside an {@code {id}} path in {@code api/openapi.yaml} ({@code /items/orphans}
     * beside {@code /items/{id}}): never given as an id, since the fixed route would always win.
     */
    public static final Set<String> RESERVED = Set.of("orphans");

    /** One transliteration table: Russian and Kazakh Cyrillic, lower case. A simple table, not a standard. */
    private static final Map<Character, String> CYRILLIC = Map.ofEntries(
            Map.entry('а', "a"), Map.entry('б', "b"), Map.entry('в', "v"), Map.entry('г', "g"),
            Map.entry('д', "d"), Map.entry('е', "e"), Map.entry('ё', "e"), Map.entry('ж', "zh"),
            Map.entry('з', "z"), Map.entry('и', "i"), Map.entry('й', "y"), Map.entry('к', "k"),
            Map.entry('л', "l"), Map.entry('м', "m"), Map.entry('н', "n"), Map.entry('о', "o"),
            Map.entry('п', "p"), Map.entry('р', "r"), Map.entry('с', "s"), Map.entry('т', "t"),
            Map.entry('у', "u"), Map.entry('ф', "f"), Map.entry('х', "kh"), Map.entry('ц', "ts"),
            Map.entry('ч', "ch"), Map.entry('ш', "sh"), Map.entry('щ', "shch"), Map.entry('ъ', ""),
            Map.entry('ы', "y"), Map.entry('ь', ""), Map.entry('э', "e"), Map.entry('ю', "yu"),
            Map.entry('я', "ya"),
            Map.entry('ә', "a"), Map.entry('ғ', "g"), Map.entry('қ', "k"), Map.entry('ң', "n"),
            Map.entry('ө', "o"), Map.entry('ұ', "u"), Map.entry('ү', "u"), Map.entry('һ', "h"),
            Map.entry('і', "i"));

    /** U+0306: и followed by it is «й». */
    private static final int COMBINING_BREVE = 0x0306;

    private Slugs() {
    }

    /**
     * The id for {@code name}: its slug, or, if that is taken, the slug with the first free suffix {@code -2},
     * {@code -3}, … (the base is cut so the whole id stays within {@value #MAX_LENGTH} characters). A word of
     * {@link #RESERVED} counts as taken.
     */
    public static String next(String name, Set<String> taken) {
        String base = slug(name);
        if (isFree(base, taken)) {
            return base;
        }
        for (int n = 2; ; n++) {
            String suffix = "-" + n;
            String candidate = cut(base, MAX_LENGTH - suffix.length()) + suffix;
            if (isFree(candidate, taken)) {
                return candidate;
            }
        }
    }

    private static boolean isFree(String id, Set<String> taken) {
        return !taken.contains(id) && !RESERVED.contains(id);
    }

    private static String slug(String name) {
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        int[] cps = lower.codePoints().toArray();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < cps.length; i++) {
            int cp = cps[i];
            if (isCombiningMark(cp)) {
                // A decomposed accent (text pasted in NFD) adds nothing to the id: skip it, not a hyphen.
                continue;
            }
            if (cp == 'и' && i + 1 < cps.length && cps[i + 1] == COMBINING_BREVE) {
                out.append(CYRILLIC.get('й'));
                i++;
                continue;
            }
            if ((cp >= 'a' && cp <= 'z') || (cp >= '0' && cp <= '9')) {
                out.append((char) cp);
                continue;
            }
            String latin = cp <= Character.MAX_VALUE ? CYRILLIC.get((char) cp) : null;
            if (latin != null) {
                out.append(latin);
            } else if (out.isEmpty() || out.charAt(out.length() - 1) != '-') {
                out.append('-');
            }
        }
        String slug = cut(trimHyphens(out.toString()), MAX_LENGTH);
        return slug.isEmpty() ? FALLBACK : slug;
    }

    /** Combining diacritical marks, U+0300–U+036F: «й» as и + U+0306, «ё» as е + U+0308, «i̇» of "İ" lower-cased. */
    private static boolean isCombiningMark(int cp) {
        return cp >= 0x0300 && cp <= 0x036F;
    }

    private static String cut(String s, int max) {
        return trimHyphens(s.length() <= max ? s : s.substring(0, max));
    }

    private static String trimHyphens(String s) {
        int from = 0;
        int to = s.length();
        while (from < to && s.charAt(from) == '-') {
            from++;
        }
        while (to > from && s.charAt(to - 1) == '-') {
            to--;
        }
        return s.substring(from, to);
    }
}

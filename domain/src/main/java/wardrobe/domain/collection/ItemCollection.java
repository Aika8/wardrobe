package wardrobe.domain.collection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import wardrobe.domain.ItemId;

/**
 * A named set of items («Офис — 17 вещей»). Immutable. The name is trimmed and 1–{@value #MAX_NAME} characters long;
 * the items keep the order they were added in and appear once. An item of any status may be in a collection, and an
 * item may be in many: a collection is not an outfit (intent 01, invariant 9: no limit on collections or items).
 */
public record ItemCollection(CollectionId id, String name, List<ItemId> items) {
    /** Longest name, in characters (code points), after composing «й»/«ё» and trimming. */
    public static final int MAX_NAME = 40;

    public ItemCollection {
        Objects.requireNonNull(id, "id");
        name = checkedName(name);
        Objects.requireNonNull(items, "items");
        var seen = new HashSet<ItemId>();
        for (var item : items) {
            Objects.requireNonNull(item, "item id");
            if (!seen.add(item)) {
                throw new IllegalArgumentException("collection " + id + ": item " + item + " is there twice");
            }
        }
        items = List.copyOf(items);
    }

    /** An empty collection. */
    public static ItemCollection empty(CollectionId id, String name) {
        return new ItemCollection(id, name, List.of());
    }

    /**
     * {@code name} with a decomposed «й», «Й», «ё», «Ё» (as iOS or pasted text may give: «и» + U+0306, «е» + U+0308)
     * composed into the single letter, so it clashes with the composed name and counts once against
     * {@link #MAX_NAME}; trimmed of whitespace, of no-break spaces (U+00A0, U+2007, U+202F) and of format characters
     * ({@link Character#FORMAT}, such as a zero-width space) at both ends, so names that look the same are the same;
     * spaces inside the name stay, and so do format characters inside it (a ZWJ in an emoji sequence, the tags of a
     * subdivision flag) and visible format characters at the edges (emoji tags, prepended concatenation marks such as
     * the Arabic number sign). Throws {@link IllegalArgumentException} when it is blank or too long, contains a control
     * character, contains an unpaired UTF-16 surrogate (it shows as «�», and two different ones would look the same
     * yet not clash), or has no visible character (only whitespace, format characters such as a zero-width space, or
     * controls): such a name would show as an empty-looking title that cannot be told apart.
     */
    public static String checkedName(String name) {
        String trimmed = trim(composeCyrillic(name == null ? "" : name));
        int length = trimmed.codePointCount(0, trimmed.length());
        if (length < 1 || length > MAX_NAME) {
            throw new IllegalArgumentException("a collection name has 1–" + MAX_NAME + " characters");
        }
        if (trimmed.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("a collection name has no control characters");
        }
        if (trimmed.codePoints().anyMatch(cp -> Character.getType(cp) == Character.SURROGATE)) {
            throw new IllegalArgumentException("a collection name has no unpaired surrogate");
        }
        if (trimmed.codePoints().allMatch(ItemCollection::invisible)) {
            throw new IllegalArgumentException("a collection name has at least one visible character");
        }
        return trimmed;
    }

    /**
     * «и»/«И» + combining breve (U+0306) and «е»/«Е» + combining diaeresis (U+0308) as the composed «й», «Й», «ё», «Ё».
     * Only these four: the domain may not use {@code java.text.Normalizer} (ArchUnit rule), so this is not full NFC.
     */
    private static String composeCyrillic(String name) {
        return name.replace("\u0438\u0306", "\u0439")
                .replace("\u0418\u0306", "\u0419")
                .replace("\u0435\u0308", "\u0451")
                .replace("\u0415\u0308", "\u0401");
    }

    /** Emoji tag characters (U+E0020–U+E007F): FORMAT, but part of a visible flag such as England's, so kept. */
    private static boolean emojiTag(int codePoint) {
        return codePoint >= 0xE0020 && codePoint <= 0xE007F;
    }

    /**
     * Prepended concatenation marks (Unicode property {@code Prepended_Concatenation_Mark}: U+0600–U+0605, U+06DD,
     * U+070F, U+0890–U+0891, U+08E2, U+110BD, U+110CD): FORMAT, but visible signs written before digits, so kept.
     */
    private static boolean prependedConcatenationMark(int codePoint) {
        return (codePoint >= 0x0600 && codePoint <= 0x0605)
                || codePoint == 0x06DD
                || codePoint == 0x070F
                || codePoint == 0x0890
                || codePoint == 0x0891
                || codePoint == 0x08E2
                || codePoint == 0x110BD
                || codePoint == 0x110CD;
    }

    private static boolean trimmable(int codePoint) {
        return Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint)
                || (Character.getType(codePoint) == Character.FORMAT
                        && !emojiTag(codePoint)
                        && !prependedConcatenationMark(codePoint));
    }

    private static String trim(String name) {
        int start = 0;
        int end = name.length();
        while (start < end && trimmable(name.codePointAt(start))) {
            start += Character.charCount(name.codePointAt(start));
        }
        while (end > start && trimmable(name.codePointBefore(end))) {
            end -= Character.charCount(name.codePointBefore(end));
        }
        return name.substring(start, end);
    }

    private static boolean invisible(int codePoint) {
        return Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint)
                || Character.getType(codePoint) == Character.FORMAT
                || Character.isISOControl(codePoint);
    }

    /** The key two names are compared by: they clash when their keys are equal (case is ignored). */
    public static String nameKey(String name) {
        return checkedName(name).toLowerCase(Locale.ROOT);
    }

    public boolean contains(ItemId item) {
        return items.contains(item);
    }

    /** The same collection under another name. */
    public ItemCollection renamed(String newName) {
        return new ItemCollection(id, newName, items);
    }

    /** The same collection with {@code item} added at the end; itself when the item is already there. */
    public ItemCollection with(ItemId item) {
        if (contains(item)) {
            return this;
        }
        var more = new ArrayList<>(items);
        more.add(item);
        return new ItemCollection(id, name, more);
    }

    /** The same collection without {@code item}; itself when the item is not there. */
    public ItemCollection without(ItemId item) {
        if (!contains(item)) {
            return this;
        }
        var fewer = new ArrayList<>(items);
        fewer.remove(item);
        return new ItemCollection(id, name, fewer);
    }
}

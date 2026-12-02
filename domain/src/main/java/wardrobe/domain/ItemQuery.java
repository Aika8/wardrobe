package wardrobe.domain;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * What the wardrobe screen searches and filters by. The one place that decides what a filter means; the REST layer
 * only reads query parameters into it.
 *
 * <p>An empty set does not filter; values within one field are alternatives (TOP or DRESS); different fields must all
 * hold. Seasons match when the item shares at least one season with the set. Text: trimmed, lower-cased with
 * {@link Locale#ROOT}, «ё» read as «е» on both sides; the item matches when every whitespace-separated word of the
 * text is a substring of its name. Null or blank text does not filter. No fuzzy matching, no transliteration.
 */
public record ItemQuery(Set<ItemType> types, Set<Colour> colours, Set<Season> seasons, Set<ItemStatus> statuses,
                        String text) {

    public ItemQuery {
        types = copy(types);
        colours = copy(colours);
        seasons = copy(seasons);
        statuses = copy(statuses);
    }

    /** The query that keeps every item. */
    public static ItemQuery all() {
        return new ItemQuery(Set.of(), Set.of(), Set.of(), Set.of(), null);
    }

    /** True when the item passes every filter of this query. */
    public boolean matches(Item item) {
        Objects.requireNonNull(item, "item");
        return (types.isEmpty() || types.contains(item.type()))
                && (colours.isEmpty() || colours.contains(item.colour()))
                && (seasons.isEmpty() || item.seasons().stream().anyMatch(seasons::contains))
                && (statuses.isEmpty() || statuses.contains(item.status()))
                && textMatches(item.name());
    }

    /** The items that match, in input order, as a new list; the input is not changed. */
    public List<Item> filter(List<Item> items) {
        return items.stream().filter(this::matches).toList();
    }

    private boolean textMatches(String name) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String haystack = normalise(name);
        return Arrays.stream(normalise(text).split("\\s+")).allMatch(haystack::contains);
    }

    private static String normalise(String value) {
        return value.strip().toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    private static <E extends Enum<E>> Set<E> copy(Set<E> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(EnumSet.copyOf(values));
    }
}

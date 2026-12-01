package wardrobe.domain.history;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Day;
import wardrobe.domain.Item;

/**
 * Items that have been in one status for a while: {@code known} with the day they entered it, longest first;
 * {@code sinceUnknown} for items in that status whose start is not known (never guessed).
 */
public record Stuck(List<Entry> known, List<Item> sinceUnknown) {
    public Stuck {
        known = List.copyOf(known);
        sinceUnknown = List.copyOf(sinceUnknown);
    }

    /** An item in the status since {@code since}, that is {@code days} days before the day asked about. */
    public record Entry(Item item, Day since, long days) {
        public Entry {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(since, "since");
            if (days < 0) {
                throw new IllegalArgumentException("days must not be negative: " + days);
            }
        }
    }
}

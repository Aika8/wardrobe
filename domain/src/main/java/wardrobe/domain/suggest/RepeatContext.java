package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.wear.WearEvent;

/**
 * What {@link RepeatCheck} needs: the catalogue to look worn ids up in, the wears, today (the domain has no clock)
 * and how many days back a wear still counts ({@code windowDays ≥ 0}; 0 turns the check off). Lists are copied.
 */
public record RepeatContext(List<Item> catalogue, List<WearEvent> wears, Day today, int windowDays) {
    public RepeatContext {
        catalogue = List.copyOf(Objects.requireNonNull(catalogue, "catalogue"));
        wears = List.copyOf(Objects.requireNonNull(wears, "wears"));
        Objects.requireNonNull(today, "today");
        if (windowDays < 0) {
            throw new IllegalArgumentException("windowDays must be >= 0: " + windowDays);
        }
    }
}

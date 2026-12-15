package wardrobe.domain.wear;

import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.Day;

/**
 * A period of days, the one place that says what "in the period" means for the wear log: both ends inclusive, an
 * absent end unbounded, a start after the end refused. {@code GET /wear} and {@link WearStats} both use it, so they
 * cannot disagree about the same period.
 *
 * @param from first day of the period; empty means no lower bound
 * @param to   last day of the period; empty means no upper bound
 */
public record Period(Optional<Day> from, Optional<Day> to) {

    /** @throws IllegalArgumentException if {@code from} is after {@code to} */
    public Period {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (from.isPresent() && to.isPresent() && from.get().compareTo(to.get()) > 0) {
            throw new IllegalArgumentException("period start " + from.get() + " is after its end " + to.get());
        }
    }

    /** Whether {@code day} lies in the period, both ends included. */
    public boolean contains(Day day) {
        Objects.requireNonNull(day, "day");
        return (from.isEmpty() || day.compareTo(from.get()) >= 0)
                && (to.isEmpty() || day.compareTo(to.get()) <= 0);
    }
}

package wardrobe.domain.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;

/**
 * Queries over status changes: since when an item is in its status, and which items have been in a status long.
 * Plain functions over a list of changes; no port calls. A start that the changes do not show is unknown, never
 * guessed (intent 01, invariant 5 in spirit): the seed items start in their status with no history.
 */
public final class StatusTimeline {
    private StatusTimeline() {
    }

    /**
     * The day of the last change of this item (in the order of {@code changes}), present only when that change
     * led to the item's current status.
     */
    public static Optional<Day> since(Item item, List<StatusChange> changes) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(changes, "changes");
        StatusChange last = null;
        for (StatusChange change : changes) {
            if (change.item().equals(item.id())) {
                last = change;
            }
        }
        if (last == null || last.to() != item.status()) {
            return Optional.empty();
        }
        return Optional.of(last.on());
    }

    /**
     * Items now in {@code status} for at least {@code days} days as of {@code asOf}, longest first (ties in
     * catalogue order, the order of {@code items}), and those in {@code status} whose start is unknown. A change
     * dated after {@code asOf} makes that item's start unknown for this question.
     */
    public static Stuck longIn(List<Item> items, List<StatusChange> changes, ItemStatus status, int days, Day asOf) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(changes, "changes");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(asOf, "asOf");
        if (days < 0) {
            throw new IllegalArgumentException("days must not be negative: " + days);
        }
        List<Stuck.Entry> known = new ArrayList<>();
        List<Item> sinceUnknown = new ArrayList<>();
        for (Item item : items) {
            if (item.status() != status) {
                continue;
            }
            Optional<Day> since = since(item, changes);
            if (since.isEmpty() || since.get().compareTo(asOf) > 0) {
                sinceUnknown.add(item);
                continue;
            }
            long length = since.get().daysUntil(asOf);
            if (length >= days) {
                known.add(new Stuck.Entry(item, since.get(), length));
            }
        }
        known.sort(Comparator.comparingLong(Stuck.Entry::days).reversed()); // stable: ties keep catalogue order
        return new Stuck(known, sinceUnknown);
    }
}

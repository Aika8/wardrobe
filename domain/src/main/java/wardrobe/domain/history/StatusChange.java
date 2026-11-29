package wardrobe.domain.history;

import java.util.Objects;
import wardrobe.domain.Day;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

/**
 * An item went from one status to another on this day. Whether the change is allowed is not checked here: that is
 * {@link ItemStatus#next()}, one rule in one place.
 */
public record StatusChange(ItemId item, ItemStatus from, ItemStatus to, Day on) {
    public StatusChange {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(on, "on");
        if (from == to) {
            throw new IllegalArgumentException("status change of " + item + " must change the status: " + from);
        }
    }
}

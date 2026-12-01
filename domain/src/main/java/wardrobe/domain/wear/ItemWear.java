package wardrobe.domain.wear;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import wardrobe.domain.Day;
import wardrobe.domain.Item;

/**
 * How one item was worn in a period ({@link WearStats}): on how many distinct days, the last of them, and how many
 * days lie between that day and the period's end. Never worn in the period: 0, empty, empty.
 */
public record ItemWear(Item item, int timesWorn, Optional<Day> lastWorn, OptionalLong daysSinceLastWorn) {
    public ItemWear {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(lastWorn, "lastWorn");
        Objects.requireNonNull(daysSinceLastWorn, "daysSinceLastWorn");
        if (timesWorn < 0) {
            throw new IllegalArgumentException("times worn must not be negative, was " + timesWorn);
        }
        if ((timesWorn == 0) != lastWorn.isEmpty() || lastWorn.isEmpty() != daysSinceLastWorn.isEmpty()) {
            throw new IllegalArgumentException(
                    "item " + item.id() + ": times worn, last worn and days since must all be set or all be unset");
        }
    }

    public boolean worn() {
        return timesWorn > 0;
    }
}

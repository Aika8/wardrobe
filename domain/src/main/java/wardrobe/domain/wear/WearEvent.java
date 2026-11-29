package wardrobe.domain.wear;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.Day;
import wardrobe.domain.ItemId;

/** These items were worn together on this day. Items: not empty, no id twice; the list is an immutable copy. */
public record WearEvent(Day on, List<ItemId> items) {
    public WearEvent {
        Objects.requireNonNull(on, "on");
        Objects.requireNonNull(items, "items");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("a wear event needs at least one item");
        }
        Set<ItemId> seen = new HashSet<>();
        for (ItemId id : items) {
            Objects.requireNonNull(id, "item id");
            if (!seen.add(id)) {
                throw new IllegalArgumentException("item worn twice in one event: " + id);
            }
        }
        items = List.copyOf(items);
    }
}

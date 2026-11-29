package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

/**
 * A clean item that goes into no outfit (intent 01: "things bought that go with nothing"): which kinds of partner it
 * has none of, and that in words.
 */
public record Orphan(Item item, List<ItemType> missing, String reason) {

    public Orphan {
        Objects.requireNonNull(item, "item");
        missing = List.copyOf(Objects.requireNonNull(missing, "missing"));
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("orphan " + item.id() + ": reason must not be blank");
        }
    }
}

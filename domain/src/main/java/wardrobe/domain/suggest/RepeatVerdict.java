package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.ItemId;

/** The answer of {@link RepeatCheck}: whether the outfit goes, why as a {@link Code} and in words, and the items. */
public record RepeatVerdict(boolean goes, Code code, List<ItemId> items, String reason) {

    /** Why, as a stable code; these names are part of the API contract (WR-049): do not rename them. */
    public enum Code {
        FRESH,
        REPEATS_OUTFIT
    }

    public RepeatVerdict {
        Objects.requireNonNull(code, "code");
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("a repeat verdict needs a reason (invariant 8)");
        }
    }
}

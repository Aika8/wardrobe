package wardrobe.domain.suggest;

import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.ItemId;

/**
 * What the generator is asked for: at most {@code limit} outfits (1…1000), optionally built around one item, and
 * whether every outfit must have outerwear.
 */
public record GenerateRequest(int limit, Optional<ItemId> anchor, boolean outerwearRequired) {

    public static final int MAX_LIMIT = 1000;

    public GenerateRequest {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be 1…" + MAX_LIMIT + ", was " + limit);
        }
        Objects.requireNonNull(anchor, "anchor");
    }
}

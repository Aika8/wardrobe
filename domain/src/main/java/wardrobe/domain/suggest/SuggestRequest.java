package wardrobe.domain.suggest;

import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.ItemId;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.weather.Weather;

/**
 * What {@link Suggest} is asked for: at most {@code limit} suggestions (1…{@value #MAX_LIMIT}), optionally around
 * one item, for an occasion, for a day's weather, and without repeating what was worn lately (empty → no repeat
 * check).
 */
public record SuggestRequest(int limit, Optional<ItemId> anchor, Optional<Occasion> occasion,
                             Optional<Weather> weather, Optional<RepeatContext> repeat) {

    public static final int MAX_LIMIT = 20;

    public SuggestRequest {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be 1…" + MAX_LIMIT + ", was " + limit);
        }
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(occasion, "occasion");
        Objects.requireNonNull(weather, "weather");
        Objects.requireNonNull(repeat, "repeat");
    }
}

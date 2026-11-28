package wardrobe.domain.weather;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.ItemId;

/**
 * One answer of {@link WeatherCheck}: which check, whether the outfit passes it, why as a {@link Code} and as words
 * that name the temperature, and the items the answer is about.
 */
public record WeatherVerdict(Check check, boolean goes, Code code, List<ItemId> items, String reason) {

    /** Which weather check gave the verdict, in the order {@link WeatherCheck#judge} returns them. */
    public enum Check {
        SEASON, OUTERWEAR, FABRIC, SHOES
    }

    /** Why, as a stable code; these names are part of the API contract (WR-049): do not rename them. */
    public enum Code {
        SEASON_FITS,
        WRONG_SEASON,
        OUTERWEAR_OK,
        OUTERWEAR_MISSING,
        OUTERWEAR_NOT_WANTED,
        FABRIC_OK,
        TOO_HEAVY_FOR_HEAT,
        TOO_LIGHT_FOR_COLD,
        UNKNOWN_FABRIC,
        SHOES_OK,
        SHOES_NOT_FOR_SNOW
    }

    public WeatherVerdict {
        Objects.requireNonNull(check, "check");
        Objects.requireNonNull(code, "code");
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("a weather verdict needs a reason (invariant 8)");
        }
    }
}

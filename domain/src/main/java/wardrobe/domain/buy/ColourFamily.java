package wardrobe.domain.buy;

import wardrobe.domain.Colour;

/**
 * A coarse grouping of colours, for "do I already own something like this?" (WR-068). The table is Aika's to tune
 * (DECISIONS.md, WR-068). {@code UNKNOWN} is for a colour we do not know: never similar to anything.
 */
public enum ColourFamily {
    DARK_NEUTRAL, LIGHT_NEUTRAL, WARM, COOL, UNKNOWN;

    /** The family of a colour. Exhaustive without {@code default}: a new colour does not compile until decided. */
    public static ColourFamily of(Colour colour) {
        return switch (colour) {
            case BLACK, NAVY, GREY, BROWN -> DARK_NEUTRAL;
            case WHITE, BEIGE -> LIGHT_NEUTRAL;
            case RED, PINK, ORANGE, YELLOW -> WARM;
            case GREEN, BLUE, PURPLE -> COOL;
            case UNKNOWN -> UNKNOWN;
        };
    }
}

package wardrobe.domain.wear;

/**
 * What an item cost, in whole tenge (₸). Version 1 has no tiyn: the minor unit is the whole tenge (DECISIONS.md).
 * 0 is allowed (a gift); the upper bound is 100 000 000 ₸. Integer only, never floating point.
 */
public record Price(long tenge) {
    public static final long MAX_TENGE = 100_000_000L;

    public Price {
        if (tenge < 0 || tenge > MAX_TENGE) {
            throw new IllegalArgumentException("price must be 0.." + MAX_TENGE + " tenge, was " + tenge);
        }
    }
}

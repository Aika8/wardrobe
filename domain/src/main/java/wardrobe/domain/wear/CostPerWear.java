package wardrobe.domain.wear;

import java.util.Objects;
import java.util.Optional;

/** Cost per wear: the price divided by the times worn. Who counts the wears is not this class's business. */
public final class CostPerWear {
    private CostPerWear() {}

    /**
     * Empty when never worn (the cost per wear is not defined yet — it is not "the full price"); otherwise
     * {@code price / timesWorn}, rounded half up in integer arithmetic.
     *
     * @throws IllegalArgumentException if {@code timesWorn} is negative
     */
    public static Optional<Price> of(Price price, int timesWorn) {
        Objects.requireNonNull(price, "price");
        if (timesWorn < 0) {
            throw new IllegalArgumentException("times worn must not be negative, was " + timesWorn);
        }
        if (timesWorn == 0) {
            return Optional.empty();
        }
        long times = timesWorn;
        return Optional.of(new Price((price.tenge() + times / 2) / times));
    }
}

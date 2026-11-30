package wardrobe.domain.wear;

import java.util.Optional;
import wardrobe.domain.ItemId;

/**
 * Port: the price of each item, kept beside {@code Item} rather than in it. An item with no price set has an
 * unknown price — empty, never 0 (intent 01, invariant 5 in spirit: unknown stays unknown).
 */
public interface PriceBook {
    Optional<Price> of(ItemId item);

    void set(ItemId item, Price price);
}

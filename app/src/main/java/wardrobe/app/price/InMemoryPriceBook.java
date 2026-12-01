package wardrobe.app.price;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;
import wardrobe.domain.ItemId;
import wardrobe.domain.wear.Price;
import wardrobe.domain.wear.PriceBook;

/**
 * Version 1's price book: memory only, starts empty (no seed, DECISIONS.md "Logs start empty in memory"); an item
 * with no entry has an unknown price, never 0. Safe for concurrent requests: one concurrent map, a later
 * {@link #set} replaces the earlier price.
 */
@Component
public class InMemoryPriceBook implements PriceBook {

    private final ConcurrentMap<ItemId, Price> prices = new ConcurrentHashMap<>();

    @Override
    public Optional<Price> of(ItemId item) {
        Objects.requireNonNull(item, "item");
        return Optional.ofNullable(prices.get(item));
    }

    @Override
    public void set(ItemId item, Price price) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(price, "price");
        prices.put(item, price);
    }
}

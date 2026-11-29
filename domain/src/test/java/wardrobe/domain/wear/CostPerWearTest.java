package wardrobe.domain.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemId;

/** WR-067: price of an item and cost per wear, in whole tenge. */
class CostPerWearTest {

    static Optional<Price> cpw(long tenge, int times) {
        return CostPerWear.of(new Price(tenge), times);
    }

    @Test
    void divides() {
        assertEquals(Optional.of(new Price(3_333)), cpw(10_000, 3));
    }

    @Test
    void roundsHalfUp() {
        assertEquals(Optional.of(new Price(1_667)), cpw(10_000, 6));
        assertEquals(Optional.of(new Price(3)), cpw(5, 2));
    }

    @Test
    void aGiftCostsNothingPerWear() {
        assertEquals(Optional.of(new Price(0)), cpw(0, 4));
    }

    @Test
    void neverWornHasNoCostPerWear() {
        assertTrue(cpw(10_000, 0).isEmpty());
    }

    @Test
    void negativeTimesWornIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> cpw(10_000, -1));
    }

    @Test
    void highestPriceWornMostTimesDoesNotOverflow() {
        assertEquals(Optional.of(new Price(0)), cpw(Price.MAX_TENGE, Integer.MAX_VALUE));
        assertEquals(Optional.of(new Price(Price.MAX_TENGE)), cpw(Price.MAX_TENGE, 1));
    }

    @Test
    void priceBounds() {
        assertThrows(IllegalArgumentException.class, () -> new Price(-1));
        assertEquals(0, new Price(0).tenge());
        assertEquals(100_000_000, new Price(100_000_000).tenge());
        assertThrows(IllegalArgumentException.class, () -> new Price(100_000_001));
    }

    @Test
    void anItemWithoutAPriceHasAnUnknownPriceNotZero() {
        PriceBook book = new MapPriceBook();
        ItemId coat = new ItemId("coat");
        assertTrue(book.of(coat).isEmpty());
        book.set(coat, new Price(0));
        assertEquals(Optional.of(new Price(0)), book.of(coat));
    }

    @Test
    void noFloatingPointInTheMoneyTypes() {
        for (Class<?> c : new Class<?>[] {Price.class, CostPerWear.class}) {
            for (var f : c.getDeclaredFields()) {
                assertTrue(f.getType() != double.class && f.getType() != float.class, c + "." + f.getName());
            }
            for (var m : c.getDeclaredMethods()) {
                assertTrue(m.getReturnType() != double.class && m.getReturnType() != float.class, c + "." + m);
            }
        }
    }

    static final class MapPriceBook implements PriceBook {
        private final Map<ItemId, Price> prices = new HashMap<>();

        @Override
        public Optional<Price> of(ItemId item) {
            return Optional.ofNullable(prices.get(item));
        }

        @Override
        public void set(ItemId item, Price price) {
            prices.put(item, price);
        }
    }
}

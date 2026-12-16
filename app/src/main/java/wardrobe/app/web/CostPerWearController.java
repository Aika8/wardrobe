package wardrobe.app.web;

import java.util.List;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.app.Today;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.wear.CostPerWear;
import wardrobe.domain.wear.ItemWear;
import wardrobe.domain.wear.Price;
import wardrobe.domain.wear.PriceBook;
import wardrobe.domain.wear.WearLog;
import wardrobe.domain.wear.WearStats;

/**
 * REST adapter: what each item cost per time worn (contract: {@code api/openapi.yaml}, {@code GET /stats/cost-per-wear}).
 * The wears are counted by {@link WearStats#of} (distinct days, no lower bound, up to {@code to}) and the division is
 * {@link CostPerWear#of}'s; the controller only joins them with the {@link PriceBook}. An unknown price stays unknown:
 * {@code tenge} and {@code perWear} are null, never 0. {@code to} defaults to today from the server's {@link Today}
 * and is read by {@link Day#parse}; a bad one is a 400 {@code BAD_REQUEST} (in {@link ApiErrors}).
 */
@RestController
public class CostPerWearController {

    private final ItemCatalog catalog;
    private final WearLog wearLog;
    private final PriceBook prices;
    private final Today today;

    public CostPerWearController(ItemCatalog catalog, WearLog wearLog, PriceBook prices, Today today) {
        this.catalog = catalog;
        this.wearLog = wearLog;
        this.prices = prices;
        this.today = today;
    }

    @GetMapping("/stats/cost-per-wear")
    public CostPerWearView costPerWear(@RequestParam(required = false) String to) {
        Day end = to == null ? today.day() : day(to);
        WearStats stats = WearStats.of(catalog.all(), wearLog.all(), Optional.empty(), end);
        return new CostPerWearView(end.toString(), stats.items().stream().map(this::view).toList());
    }

    private ItemCostPerWearView view(ItemWear wear) {
        Optional<Price> price = prices.of(wear.item().id());
        Optional<Price> perWear = price.flatMap(p -> CostPerWear.of(p, wear.timesWorn()));
        return new ItemCostPerWearView(wear.item().id().value(), price.map(Price::tenge).orElse(null),
                wear.timesWorn(), perWear.map(Price::tenge).orElse(null));
    }

    private static Day day(String text) {
        try {
            return Day.parse(text);
        } catch (IllegalArgumentException e) {
            throw new StatusController.BadRequest("the parameter to must be a real day as YYYY-MM-DD: " + e.getMessage());
        }
    }

    /** Schema {@code CostPerWear}. */
    public record CostPerWearView(String to, List<ItemCostPerWearView> items) {
    }

    /** Schema {@code ItemCostPerWear}; {@code tenge} and {@code perWear} are null when unknown. */
    public record ItemCostPerWearView(String itemId, Long tenge, int timesWorn, Long perWear) {
    }
}

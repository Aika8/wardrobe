package wardrobe.app.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.wear.ItemWear;
import wardrobe.domain.wear.WearLog;
import wardrobe.domain.wear.WearStats;

/**
 * REST adapter: how often and how recently each item was worn (contract: {@code api/openapi.yaml},
 * {@code GET /stats/wear}). Hands the catalogue, the {@link WearLog} and the period to {@link WearStats#of} and maps
 * the answer; it counts nothing itself. {@code to} defaults to today from the server's {@link Clock}. The dates are
 * read by {@link Day#parse} (strict {@code YYYY-MM-DD}); a bad date, or a {@code from} after {@code to} (refused by
 * {@link WearStats#of}), is a 400 {@code BAD_REQUEST} naming the problem.
 */
@RestController
public class WearStatsController {

    private final ItemCatalog catalog;
    private final WearLog wearLog;
    private final Clock clock;

    public WearStatsController(ItemCatalog catalog, WearLog wearLog, Clock clock) {
        this.catalog = catalog;
        this.wearLog = wearLog;
        this.clock = clock;
    }

    @GetMapping("/stats/wear")
    public WearStatsView wear(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        Optional<Day> start = from == null ? Optional.empty() : Optional.of(day("from", from));
        Day end = to == null ? new Day(LocalDate.now(clock).toEpochDay()) : day("to", to);
        WearStats stats;
        try {
            stats = WearStats.of(catalog.all(), wearLog.all(), start, end);
        } catch (IllegalArgumentException e) {
            throw new BadPeriod("the parameter from must not be after to: " + e.getMessage());
        }
        return new WearStatsView(start.map(Day::toString).orElse(null), end.toString(),
                stats.items().stream().map(ItemWearView::of).toList());
    }

    private static Day day(String name, String text) {
        try {
            return Day.parse(text);
        } catch (IllegalArgumentException e) {
            throw new BadPeriod("the parameter " + name + " must be a real day as YYYY-MM-DD: " + e.getMessage());
        }
    }

    @ExceptionHandler(BadPeriod.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badPeriod(BadPeriod e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    /** A {@code from} or {@code to} that is not a day, or a period that ends before it starts. */
    static final class BadPeriod extends RuntimeException {
        BadPeriod(String message) {
            super(message);
        }
    }

    /** Schema {@code WearStats}; {@code from} is null when the period has no lower bound. */
    public record WearStatsView(String from, String to, List<ItemWearView> items) {
    }

    /** Schema {@code ItemWear}; {@code lastWorn} and {@code daysSinceLastWorn} are null for a never-worn item. */
    public record ItemWearView(ItemView item, int timesWorn, String lastWorn, Long daysSinceLastWorn) {
        static ItemWearView of(ItemWear wear) {
            return new ItemWearView(ItemView.of(wear.item()), wear.timesWorn(),
                    wear.lastWorn().map(Day::toString).orElse(null),
                    wear.daysSinceLastWorn().isPresent() ? wear.daysSinceLastWorn().getAsLong() : null);
        }
    }
}

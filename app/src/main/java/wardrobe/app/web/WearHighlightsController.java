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
import wardrobe.app.web.WearStatsController.ItemWearView;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemType;
import wardrobe.domain.wear.WearLog;
import wardrobe.domain.wear.WearStats;

/**
 * REST adapter: the forgotten items and the most worn item of each type (contract: {@code api/openapi.yaml},
 * {@code GET /stats/forgotten} and {@code GET /stats/most-worn}). Hands the catalogue, the {@link WearLog} and the
 * period to {@link WearStats} and maps its answer in its order; which item is forgotten or most worn is decided there,
 * not here. {@code to} defaults to today from the server's {@link Clock}; dates are read by {@link Day#parse}. A bad
 * date, a {@code days} that is not a whole number or is negative (refused by {@link WearStats#forgotten}), or a
 * {@code from} after {@code to} (refused by {@link WearStats#of}) is a 400 {@code BAD_REQUEST} naming the problem.
 */
@RestController
public class WearHighlightsController {

    static final int DEFAULT_DAYS = 30;

    private final ItemCatalog catalog;
    private final WearLog wearLog;
    private final Clock clock;

    public WearHighlightsController(ItemCatalog catalog, WearLog wearLog, Clock clock) {
        this.catalog = catalog;
        this.wearLog = wearLog;
        this.clock = clock;
    }

    @GetMapping("/stats/forgotten")
    public ForgottenView forgotten(@RequestParam(required = false) String days,
            @RequestParam(required = false) String to) {
        int threshold = days == null ? DEFAULT_DAYS : wholeNumber("days", days);
        Day end = end(to);
        WearStats stats = WearStats.of(catalog.all(), wearLog.all(), Optional.empty(), end);
        List<ItemWearView> items;
        try {
            items = stats.forgotten(threshold).stream().map(ItemWearView::of).toList();
        } catch (IllegalArgumentException e) {
            throw new BadQuery("the parameter days must not be negative: " + e.getMessage());
        }
        return new ForgottenView(end.toString(), threshold, items);
    }

    @GetMapping("/stats/most-worn")
    public MostWornView mostWorn(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        Optional<Day> start = from == null ? Optional.empty() : Optional.of(day("from", from));
        Day end = end(to);
        WearStats stats;
        try {
            stats = WearStats.of(catalog.all(), wearLog.all(), start, end);
        } catch (IllegalArgumentException e) {
            throw new BadQuery("the parameter from must not be after to: " + e.getMessage());
        }
        // An EnumMap: its entries come in the enum's order.
        List<TypeMostWornView> types = stats.mostWornPerType().entrySet().stream()
                .map(e -> new TypeMostWornView(e.getKey(), ItemWearView.of(e.getValue())))
                .toList();
        return new MostWornView(end.toString(), types);
    }

    private Day end(String to) {
        return to == null ? new Day(LocalDate.now(clock).toEpochDay()) : day("to", to);
    }

    private static Day day(String name, String text) {
        try {
            return Day.parse(text);
        } catch (IllegalArgumentException e) {
            throw new BadQuery("the parameter " + name + " must be a real day as YYYY-MM-DD: " + e.getMessage());
        }
    }

    /** Digits with an optional minus sign, as an {@code int}; the sign is left for the domain to judge. */
    private static int wholeNumber(String name, String text) {
        if (!text.matches("-?[0-9]+")) {
            throw new BadQuery("the parameter " + name + " must be a whole number of days, was '" + text + "'");
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new BadQuery("the parameter " + name + " is too large: " + text);
        }
    }

    @ExceptionHandler(BadQuery.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badQuery(BadQuery e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    /** A query parameter that is not of its type, or a period or threshold the domain refuses. */
    static final class BadQuery extends RuntimeException {
        BadQuery(String message) {
            super(message);
        }
    }

    /** Schema {@code ForgottenItems}. */
    public record ForgottenView(String to, int days, List<ItemWearView> items) {
    }

    /** Schema {@code MostWorn}. */
    public record MostWornView(String to, List<TypeMostWornView> types) {
    }

    /** Schema {@code TypeMostWorn}. */
    public record TypeMostWornView(ItemType type, ItemWearView item) {
    }
}

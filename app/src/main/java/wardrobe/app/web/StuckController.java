package wardrobe.app.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.history.StatusHistory;
import wardrobe.domain.history.StatusTimeline;
import wardrobe.domain.history.Stuck;

/**
 * REST adapter: items that have been in one status for at least N days (contract: {@code api/openapi.yaml},
 * {@code GET /stats/stuck}). Hands the catalogue, the {@link StatusHistory} and the question to
 * {@link StatusTimeline#longIn} and maps the answer; it decides nothing itself. {@code status} defaults to
 * {@code IN_WASH}, {@code days} to 3, {@code asOf} to today from the server's {@link Clock}. The parameters are read
 * here as text, so a bad one is a 400 {@code BAD_REQUEST} naming it: a status not of the four, a {@code days} that is
 * not a whole number of at least 0, an {@code asOf} that {@link Day#parse} (strict {@code YYYY-MM-DD}) refuses.
 */
@RestController
public class StuckController {

    static final ItemStatus DEFAULT_STATUS = ItemStatus.IN_WASH;
    static final int DEFAULT_DAYS = 3;

    private final ItemCatalog catalog;
    private final StatusHistory history;
    private final Clock clock;

    public StuckController(ItemCatalog catalog, StatusHistory history, Clock clock) {
        this.catalog = catalog;
        this.history = history;
        this.clock = clock;
    }

    @GetMapping("/stats/stuck")
    public StuckView stuck(@RequestParam(required = false) String status, @RequestParam(required = false) String days,
            @RequestParam(required = false) String asOf) {
        ItemStatus inStatus = status == null ? DEFAULT_STATUS : status(status);
        int atLeast = days == null ? DEFAULT_DAYS : days(days);
        Day day = asOf == null ? new Day(LocalDate.now(clock).toEpochDay()) : day(asOf);
        Stuck stuck = StatusTimeline.longIn(catalog.all(), history.all(), inStatus, atLeast, day);
        return new StuckView(inStatus, atLeast, day.toString(),
                stuck.known().stream().map(StuckItemView::of).toList(),
                stuck.sinceUnknown().stream().map(ItemView::of).toList());
    }

    private static ItemStatus status(String text) {
        for (ItemStatus s : ItemStatus.values()) {
            if (s.name().equals(text)) {
                return s;
            }
        }
        throw new BadQuery("the parameter status must be one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP: " + text);
    }

    private static int days(String text) {
        if (!text.matches("[0-9]{1,9}")) {
            throw new BadQuery("the parameter days must be a whole number of at least 0: " + text);
        }
        return Integer.parseInt(text);
    }

    private static Day day(String text) {
        try {
            return Day.parse(text);
        } catch (IllegalArgumentException e) {
            throw new BadQuery("the parameter asOf must be a real day as YYYY-MM-DD: " + e.getMessage());
        }
    }

    @ExceptionHandler(BadQuery.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badQuery(BadQuery e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    /** A {@code status}, {@code days} or {@code asOf} that the contract does not allow. */
    static final class BadQuery extends RuntimeException {
        BadQuery(String message) {
            super(message);
        }
    }

    /** Schema {@code Stuck}. */
    public record StuckView(ItemStatus status, int days, String asOf, List<StuckItemView> known,
            List<ItemView> sinceUnknown) {
    }

    /** Schema {@code StuckItem}. */
    public record StuckItemView(ItemView item, String since, long days) {
        static StuckItemView of(Stuck.Entry entry) {
            return new StuckItemView(ItemView.of(entry.item()), entry.since().toString(), entry.days());
        }
    }
}

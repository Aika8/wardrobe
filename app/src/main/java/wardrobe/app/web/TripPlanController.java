package wardrobe.app.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.Season;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.trip.PackTrip;
import wardrobe.domain.trip.PackingList;
import wardrobe.domain.trip.Trip;

/**
 * REST adapter: what to pack for a trip (contract: {@code api/openapi.yaml}, {@code POST /trips/plan}, WR-089). Reads
 * the body into a {@link Trip}, calls {@link PackTrip#pack} over the whole catalogue with the combination rule bean
 * ({@link wardrobe.app.MatchConfig}: {@code Combination.standard()}) and maps the {@link PackingList}. It chooses
 * nothing itself and changes nothing (no status change). A bad field is a 400 naming it: a missing field or a wrong
 * type is worded here, an out-of-range value by {@link Trip}'s own message.
 */
@RestController
public class TripPlanController {

    /**
     * Request body, schema {@code TripRequest}. Read untyped, as in {@link FitController.WeatherBody}, so that a missing
     * field is told apart from 0 or {@code false} and Jackson's coercion cannot turn {@code 2.5} or {@code "4"} into a
     * value the person never sent.
     */
    public record TripRequest(Object days, Object minTemp, Object maxTemp, Object laundry) {}

    /** Schema {@code TripSlot}. */
    public record SlotView(String type, int needed, List<ItemView> items) {}

    /** Schema {@code TripShortage}. */
    public record ShortageView(String type, int needed, int found, String message) {
        static ShortageView of(PackingList.Shortage s) {
            return new ShortageView(s.slot().name(), s.needed(), s.found(), s.message());
        }
    }

    /** Answer, schema {@code TripPlan}; seasons in {@link Season} order, slots and shortages in item-type order. */
    public record TripPlanView(List<String> seasons, List<SlotView> slots, List<ShortageView> shortages) {
        static TripPlanView of(PackingList list) {
            List<String> seasons = list.needs().seasons().stream().map(Season::name).toList();
            List<SlotView> slots = list.chosen().entrySet().stream()
                    .map(e -> new SlotView(e.getKey().name(), list.needs().counts().get(e.getKey()),
                            e.getValue().stream().map(ItemView::of).toList()))
                    .toList();
            return new TripPlanView(seasons, slots, list.shortages().stream().map(ShortageView::of).toList());
        }
    }

    private final ItemCatalog catalog;
    private final CombinationRule combination;

    public TripPlanController(ItemCatalog catalog, CombinationRule combination) {
        this.catalog = catalog;
        this.combination = combination;
    }

    @PostMapping("/trips/plan")
    public TripPlanView plan(@RequestBody TripRequest body) {
        int days = whole("days", body.days());
        int minTemp = whole("minTemp", body.minTemp());
        int maxTemp = whole("maxTemp", body.maxTemp());
        if (!(body.laundry() instanceof Boolean laundry)) {
            throw new StatusController.BadRequest(body.laundry() == null
                    ? "laundry: is required, true or false"
                    : "laundry: " + body.laundry() + " must be true or false");
        }
        Trip trip;
        try {
            trip = new Trip(days, minTemp, maxTemp, laundry);
        } catch (IllegalArgumentException outOfRange) { // Trip's range checks; each message starts with the field
            throw new StatusController.BadRequest(outOfRange.getMessage());
        }
        return TripPlanView.of(PackTrip.pack(trip, catalog.all(), combination));
    }

    /** An unreadable or missing body; {@link ApiErrors}' own wording is about statuses. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"days\": 4, \"minTemp\": -5,"
                + " \"maxTemp\": 8, \"laundry\": false} with whole days and whole degrees Celsius");
    }

    private static int whole(String field, Object value) {
        if (value == null) {
            throw new StatusController.BadRequest(field + ": is required, a whole number");
        }
        if (!(value instanceof Integer number)) {
            throw new StatusController.BadRequest(field + ": " + value + " must be a whole number");
        }
        return number;
    }
}

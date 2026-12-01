package wardrobe.app.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.wear.LogWear;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * REST adapter: log a wear and read the wear log (contract: {@code api/openapi.yaml}, {@code /wear}). Logging is
 * {@link LogWear}'s: it refuses a day after today, an empty list or an id twice ({@code WearRefused}, 400 in
 * {@link WearErrors}) and an unknown id ({@code UnknownItem}, 404 in {@link ApiErrors}), always before anything is
 * appended. "Today" is the server's {@link Clock}. Days are read with {@link Day#parse} and written with
 * {@link Day#toString}; the controller only turns text into ids and days.
 */
@RestController
public class WearController {

    /** Request body, schema {@code WearRequest}. */
    public record WearRequest(String on, List<String> items) {}

    /** Schema {@code WearEvent}. */
    public record WearEventView(String on, List<String> items) {
        static WearEventView of(WearEvent e) {
            return new WearEventView(e.on().toString(), e.items().stream().map(ItemId::value).toList());
        }
    }

    private final LogWear logWear;
    private final WearLog wearLog;
    private final Clock clock;

    public WearController(ItemCatalog catalog, WearLog wearLog, Clock clock) {
        this.logWear = new LogWear(catalog, wearLog);
        this.wearLog = wearLog;
        this.clock = clock;
    }

    @PostMapping("/wear")
    @ResponseStatus(HttpStatus.CREATED)
    public WearEventView log(@RequestBody WearRequest body) {
        Day today = new Day(LocalDate.now(clock).toEpochDay());
        Day on = body.on() == null ? today : day("on", body.on());
        if (body.items() == null) {
            throw new StatusController.BadRequest("items: the body must list at least one item id");
        }
        List<ItemId> ids = new ArrayList<>();
        for (int i = 0; i < body.items().size(); i++) {
            String id = body.items().get(i);
            if (id == null || id.isBlank()) {
                throw new StatusController.BadRequest("items[" + i + "]: every item id must be a non-blank string");
            }
            ids.add(new ItemId(id));
        }
        return WearEventView.of(logWear.log(on, ids, today));
    }

    @GetMapping("/wear")
    public List<WearEventView> list(@RequestParam(required = false) String from,
                                    @RequestParam(required = false) String to) {
        Optional<Day> first = Optional.ofNullable(from).map(text -> day("from", text));
        Optional<Day> last = Optional.ofNullable(to).map(text -> day("to", text));
        if (first.isPresent() && last.isPresent() && first.get().compareTo(last.get()) > 0) {
            throw new StatusController.BadRequest("from " + first.get() + " is after to " + last.get());
        }
        return wearLog.all().stream()
                .filter(e -> first.isEmpty() || e.on().compareTo(first.get()) >= 0)
                .filter(e -> last.isEmpty() || e.on().compareTo(last.get()) <= 0)
                .map(WearEventView::of)
                .toList();
    }

    private static Day day(String name, String text) {
        try {
            return Day.parse(text);
        } catch (IllegalArgumentException e) {
            throw new StatusController.BadRequest(name + ": " + e.getMessage());
        }
    }
}

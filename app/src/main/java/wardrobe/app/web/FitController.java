package wardrobe.app.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.outfit.Explain;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.OutfitCheck;
import wardrobe.domain.suggest.CheckLine;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.weather.Weather;

/**
 * REST adapter: does this outfit do for this occasion and weather (contract: {@code api/openapi.yaml}, {@code POST
 * /outfits/fit}, WR-055). Reads the body into an {@link Outfit}, an optional {@link Occasion} and an optional
 * {@link Weather}, and calls the domain: {@link Suggest#checks} (no repeat context) for the check lines,
 * {@link Explain#outfit} for the why lines and {@link OutfitCheck#check} for the problems. It decides nothing itself:
 * {@code ok} is "every line says yes and there is no problem". Body errors are answered by {@link FitErrors}; a key
 * the contract does not name ({@code FitRequest} and {@code Weather} have {@code additionalProperties: false}) is
 * refused here with 400 naming it in {@code fields} (DECISIONS.md, AUTO-20261213-7).
 */
@RestController
public class FitController {

    /** Request body, schema {@code FitRequest}; the occasion is read by name so that a bad one is a clear 400. */
    public record FitRequest(List<String> items, String occasion, WeatherBody weather) {}

    /**
     * Schema {@code Weather}. The fields are read untyped so that a missing field is told apart from {@code false} or
     * 0, and so that Jackson's coercion cannot turn {@code -0.9}, {@code "5"} or {@code 0} into a value the person
     * never sent: each field must be exactly a JSON whole number or a JSON boolean, else 400.
     */
    public record WeatherBody(Object celsius, Object rain, Object snow) {}

    /**
     * A body key the contract does not name; {@code field} is what goes to {@code fields}: the key's path, e.g.
     * {@code weather.wind}, or for an empty key name the object holding it ({@code weather}) or nothing at the top
     * level, since {@code Error.fields} items have {@code minLength: 1} (AUTO-20261213-12).
     */
    static final class UnknownKey extends RuntimeException {
        final List<String> fields;

        private UnknownKey(String message, List<String> fields) {
            super(message);
            this.fields = fields;
        }

        /** {@code parent} is {@code ""} at the top level, else the holding object's name, e.g. {@code weather}. */
        static UnknownKey of(String parent, String key, List<String> known) {
            String fieldsAre = "; the fields are " + String.join(", ", known);
            if (key.isEmpty()) {
                return parent.isEmpty()
                        ? new UnknownKey("an empty key is not a field of this request" + fieldsAre, List.of())
                        : new UnknownKey(parent + ": an empty key is not a field of " + parent + fieldsAre,
                                List.of(parent));
            }
            String path = parent.isEmpty() ? key : parent + "." + key;
            return new UnknownKey(path + ": not a field of this request" + fieldsAre, List.of(path));
        }
    }

    /** Schema {@code CheckLine}. */
    public record CheckLineView(String check, boolean goes, String code, List<String> items, String reason) {
        static CheckLineView of(CheckLine l) {
            return new CheckLineView(l.check(), l.goes(), l.code(), l.items().stream().map(ItemId::value).toList(),
                    l.reason());
        }
    }

    /** Answer, schema {@code FitAnswer}. */
    public record FitAnswer(boolean ok, List<CheckLineView> checks, List<OutfitCheckController.WhyLineView> why) {}

    private static final List<String> KNOWN = List.of("items", "occasion", "weather");
    private static final List<String> KNOWN_WEATHER = List.of("celsius", "rain", "snow");

    private final ItemCatalog catalog;
    private final CombinationRule combination;
    private final JsonMapper json;

    public FitController(ItemCatalog catalog, CombinationRule combination, JsonMapper json) {
        this.catalog = catalog;
        this.combination = combination;
        this.json = json;
    }

    /**
     * The body is taken as a tree first so that its key names can be checked in body order (a record's
     * {@code @JsonAnySetter} map loses that order), then read into {@link FitRequest} as before.
     */
    @PostMapping("/outfits/fit")
    public FitAnswer fit(@RequestBody JsonNode raw, HttpServletRequest request) {
        refuseUnknownKeys(raw);
        FitRequest body = read(raw, request);
        if (body.items() == null || body.items().isEmpty()) {
            throw new StatusController.BadRequest("items: the body must list at least one item id");
        }
        Optional<Occasion> occasion = occasion(body.occasion());
        Optional<Weather> weather = weather(body.weather());
        List<Item> picked = new ArrayList<>();
        for (int i = 0; i < body.items().size(); i++) {
            String id = body.items().get(i);
            if (id == null || id.isBlank()) {
                throw new StatusController.BadRequest("items[" + i + "]: every item id must be a non-blank string");
            }
            ItemId itemId = new ItemId(id);
            picked.add(catalog.find(itemId).orElseThrow(() -> new UnknownItem(itemId)));
        }
        Outfit outfit = new Outfit(picked);
        List<CheckLine> lines = Suggest.checks(outfit, occasion, weather, Optional.empty());
        List<CheckLineView> checks = lines.stream().map(CheckLineView::of).toList();
        List<OutfitCheckController.WhyLineView> why =
                Explain.outfit(outfit).stream().map(OutfitCheckController.WhyLineView::of).toList();
        boolean ok = checks.stream().allMatch(CheckLineView::goes)
                && why.stream().allMatch(OutfitCheckController.WhyLineView::goes)
                && OutfitCheck.check(outfit, combination).isEmpty();
        return new FitAnswer(ok, checks, why);
    }

    @ExceptionHandler(UnknownKey.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unknownKey(UnknownKey e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), e.fields);
    }

    /**
     * Top-level keys first, then the weather's (when it is an object): the first unknown one, in body order within its
     * level, is refused. A body that is not an object is left to {@link #read}.
     */
    private static void refuseUnknownKeys(JsonNode raw) {
        if (!raw.isObject()) {
            return;
        }
        for (String key : raw.propertyNames()) {
            if (!KNOWN.contains(key)) {
                throw UnknownKey.of("", key, KNOWN);
            }
        }
        JsonNode weather = raw.get("weather");
        if (weather != null && weather.isObject()) {
            for (String key : weather.propertyNames()) {
                if (!KNOWN_WEATHER.contains(key)) {
                    throw UnknownKey.of("weather", key, KNOWN_WEATHER);
                }
            }
        }
    }

    /** Reads the tree as the converter would have; what does not fit is unreadable, answered by {@link FitErrors}. */
    private FitRequest read(JsonNode raw, HttpServletRequest request) {
        try {
            if (raw.isObject()) {
                return json.treeToValue(raw, FitRequest.class);
            }
        } catch (JacksonException e) {
            throw new HttpMessageNotReadableException(e.getOriginalMessage(), e, new ServletServerHttpRequest(request));
        }
        throw new HttpMessageNotReadableException("the body must be a JSON object",
                new ServletServerHttpRequest(request));
    }

    private static Optional<Occasion> occasion(String name) {
        if (name == null) {
            return Optional.empty();
        }
        for (Occasion o : Occasion.values()) {
            if (o.name().equals(name)) {
                return Optional.of(o);
            }
        }
        throw new StatusController.BadRequest("occasion: " + name + " is not one of OFFICE, WEEKEND, EVENING, SPORT");
    }

    private static Optional<Weather> weather(WeatherBody w) {
        if (w == null) {
            return Optional.empty();
        }
        if (w.celsius() == null || w.rain() == null || w.snow() == null) {
            throw new StatusController.BadRequest(
                    "weather: celsius (whole degrees), rain and snow (true or false) are all required");
        }
        if (!(w.celsius() instanceof Integer celsius)) {
            throw new StatusController.BadRequest(
                    "weather.celsius: " + w.celsius() + " must be a whole number of degrees");
        }
        boolean rain = flag("weather.rain", w.rain());
        boolean snow = flag("weather.snow", w.snow());
        try {
            return Optional.of(new Weather(celsius, rain, snow));
        } catch (IllegalArgumentException outOfRange) { // the domain's range check, message "celsius: …"
            throw new StatusController.BadRequest("weather." + outOfRange.getMessage());
        }
    }

    private static boolean flag(String field, Object value) {
        if (!(value instanceof Boolean b)) {
            throw new StatusController.BadRequest(field + ": " + value + " must be true or false");
        }
        return b;
    }
}

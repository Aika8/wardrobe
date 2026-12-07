package wardrobe.app.web;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import wardrobe.domain.Colour;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemQuery;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;

/**
 * REST adapter: the item list (contract: {@code api/openapi.yaml}, {@code GET /items}), optionally filtered by
 * {@code status}, repeatable {@code type}, {@code colour}, {@code season}, and the words {@code q}. It only reads the
 * parameters into an {@link ItemQuery}; what a filter means is decided there.
 *
 * <p>The repeatable parameters are read raw from the query map, not bound as a list: Spring's list
 * binding splits on commas, and the contract says repeat the parameter, so {@code ?type=TOP,DRESS} is one unknown
 * value (a 400), as {@code ?status=CLEAN,IN_WASH} is. An empty or blank value is ignored, as an
 * empty {@code status} is. A value that is not one of its names, or {@code q} over 100 characters, is a 400
 * {@code BAD_REQUEST} naming the parameter in {@code fields}.
 */
@RestController
public class ItemsController {

    /** Longest {@code q} accepted, in characters (Unicode code points), as in the contract. */
    static final int MAX_TEXT = 100;

    private final ItemCatalog catalog;

    public ItemsController(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/items")
    public List<ItemView> items(@RequestParam(name = "status", required = false) ItemStatus status,
            @RequestParam(name = "q", required = false) String text,
            @RequestParam MultiValueMap<String, String> parameters) {
        if (text != null && text.codePointCount(0, text.length()) > MAX_TEXT) {
            throw new BadQuery("q", "the parameter q must be at most " + MAX_TEXT + " characters");
        }
        ItemQuery query = new ItemQuery(
                names("type", parameters.get("type"), ItemType.class),
                names("colour", parameters.get("colour"), Colour.class),
                names("season", parameters.get("season"), Season.class),
                status == null ? Set.of() : Set.of(status),
                text);
        return query.filter(catalog.all()).stream().map(ItemView::of).toList();
    }

    @ExceptionHandler(BadQuery.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badQuery(BadQuery e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), List.of(e.parameter));
    }

    /** A {@code status} that is not one of the four: the same 400 as before, now also naming the parameter. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badParameter(MethodArgumentTypeMismatchException e) {
        Class<?> type = e.getRequiredType();
        String allowed = type != null && type.isEnum() ? " must be one of " + oneOf(type) : " is not valid";
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getName() + allowed, List.of(e.getName()));
    }

    private static <E extends Enum<E>> Set<E> names(String parameter, List<String> values, Class<E> type) {
        if (values == null) {
            return Set.of();
        }
        Set<E> found = EnumSet.noneOf(type);
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            try {
                found.add(Enum.valueOf(type, value));
            } catch (IllegalArgumentException e) {
                throw new BadQuery(parameter, "the parameter " + parameter + " must be one of " + oneOf(type)
                        + " (repeat it for more than one)");
            }
        }
        return found;
    }

    private static String oneOf(Class<?> type) {
        return Arrays.stream(type.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "));
    }

    /** A query parameter the list cannot take; {@link #badQuery} answers it with 400. */
    static final class BadQuery extends RuntimeException {
        final String parameter;

        BadQuery(String parameter, String message) {
            super(message);
            this.parameter = parameter;
        }
    }
}

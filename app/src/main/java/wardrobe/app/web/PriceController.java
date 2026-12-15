package wardrobe.app.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.wear.Price;
import wardrobe.domain.wear.PriceBook;

/**
 * REST adapter: set and read one item's price (contract: {@code api/openapi.yaml}, {@code /items/{id}/price}). The id
 * is checked against the {@link ItemCatalog} first ({@link UnknownItem}, 404 in {@link ApiErrors}); the range of a
 * price is {@link Price}'s own (0..100 000 000 ₸), so the controller only checks that {@code tenge} is a whole number
 * at all. The body is read as a tree on purpose: a record with a {@code Long} would let JSON reading round
 * {@code 12.5} to {@code 12}, and a fraction must be a 400. Because of that the global unknown-key rule
 * ({@code StrictJson}) does not reach this body, so a key other than {@code tenge} is refused here, named, before the
 * price is read: {@code {"tenge": 100, "currency": "USD"}} must not be stored as 100 ₸. A price never set reads as
 * {@code tenge: null}, never 0.
 */
@RestController
public class PriceController {

    /** The only field of schema {@code PriceRequest} ({@code additionalProperties: false}). */
    private static final String TENGE = "tenge";

    /** Schema {@code ItemPrice}; {@code tenge} is null when the price is unknown. */
    public record ItemPriceView(String itemId, Long tenge) {}

    private final ItemCatalog catalog;
    private final PriceBook prices;

    public PriceController(ItemCatalog catalog, PriceBook prices) {
        this.catalog = catalog;
        this.prices = prices;
    }

    @GetMapping("/items/{id}/price")
    public ItemPriceView read(@PathVariable String id) {
        ItemId item = known(id);
        return view(item);
    }

    @PutMapping("/items/{id}/price")
    public ItemPriceView set(@PathVariable String id, @RequestBody JsonNode body) {
        ItemId item = known(id);
        prices.set(item, price(body));
        return view(item);
    }

    /** An unreadable or missing body on this path, answered with an example rather than {@link ApiErrors}'s status one. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"tenge\": 12000} with whole tenge");
    }

    private ItemId known(String id) {
        if (id.isBlank()) {
            throw new StatusController.BadRequest("the item id must not be blank");
        }
        ItemId item = new ItemId(id);
        if (catalog.find(item).isEmpty()) {
            throw new UnknownItem(item);
        }
        return item;
    }

    private static Price price(JsonNode body) {
        if (body != null && body.isObject()) {
            for (String key : body.propertyNames()) {
                if (!TENGE.equals(key)) {
                    throw new StatusController.BadRequest(
                            key + ": not a field of this request; the only field is " + TENGE);
                }
            }
        }
        JsonNode tenge = body == null || !body.isObject() ? null : body.get(TENGE);
        if (tenge == null || tenge.isNull()) {
            throw new StatusController.BadRequest("tenge: the body must give the price, like {\"tenge\": 12000}");
        }
        if (!tenge.isIntegralNumber()) {
            throw new StatusController.BadRequest("tenge: must be a whole number of tenge, was " + tenge);
        }
        if (!tenge.canConvertToLong()) {
            throw new StatusController.BadRequest("tenge: must be 0.." + Price.MAX_TENGE + ", was " + tenge);
        }
        try {
            return new Price(tenge.longValue());
        } catch (IllegalArgumentException e) {
            throw new StatusController.BadRequest("tenge: " + e.getMessage());
        }
    }

    private ItemPriceView view(ItemId item) {
        return new ItemPriceView(item.value(), prices.of(item).map(Price::tenge).orElse(null));
    }
}

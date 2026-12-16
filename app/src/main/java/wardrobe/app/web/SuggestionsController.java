package wardrobe.app.web;

import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.suggest.SuggestRequest;
import wardrobe.domain.weather.Weather;

/**
 * REST adapter: suggested outfits, and outfits built around one item (contract: {@code api/openapi.yaml},
 * {@code GET /outfits/suggestions} and {@code GET /items/{id}/outfits}). Reads the parameters into a
 * {@link SuggestRequest} and calls the server's {@link Suggest} bean (built
 * from the one combination rule bean, {@code MatchConfig}) with no repeat context; {@link SuggestionViews} shapes
 * the answer. It decides nothing itself: the limit's range is {@link SuggestRequest}'s, the celsius range is
 * {@link Weather}'s, and whether an item may anchor an outfit is {@link Suggest}'s ({@code ItemNotClean}). Errors are
 * mapped in {@link SuggestionErrors} and {@link ApiErrors}.
 */
@RestController
public class SuggestionsController {

    static final int DEFAULT_LIMIT = 10;

    private final ItemCatalog catalog;
    private final Suggest suggest;

    public SuggestionsController(ItemCatalog catalog, Suggest suggest) {
        this.catalog = catalog;
        this.suggest = suggest;
    }

    @GetMapping("/outfits/suggestions")
    public SuggestionViews.SuggestResultView suggestions(
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Occasion occasion,
            @RequestParam(required = false) Integer celsius,
            @RequestParam(required = false) Boolean rain,
            @RequestParam(required = false) Boolean snow) {
        SuggestRequest request = request(limit, Optional.empty(), occasion, celsius, rain, snow);
        return SuggestionViews.of(suggest.suggest(catalog.all(), request));
    }

    @GetMapping("/items/{id}/outfits")
    public SuggestionViews.SuggestResultView around(
            @PathVariable String id,
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) Occasion occasion,
            @RequestParam(required = false) Integer celsius,
            @RequestParam(required = false) Boolean rain,
            @RequestParam(required = false) Boolean snow) {
        if (id == null || id.isBlank()) {
            throw new StatusController.BadRequest("id: the item id must not be blank");
        }
        ItemId itemId = new ItemId(id);
        SuggestRequest request = request(limit, Optional.of(itemId), occasion, celsius, rain, snow);
        catalog.find(itemId).orElseThrow(() -> new UnknownItem(itemId));
        return SuggestionViews.of(suggest.suggest(catalog.all(), request));
    }

    /** The domain's request; a value the domain refuses becomes a 400 naming the parameter. */
    private static SuggestRequest request(Integer limit, Optional<ItemId> anchor, Occasion occasion, Integer celsius,
                                          Boolean rain, Boolean snow) {
        if (celsius == null && (rain != null || snow != null)) {
            throw new StatusController.BadRequest("the parameters rain and snow need celsius");
        }
        Optional<Weather> weather;
        try {
            weather = celsius == null
                    ? Optional.empty()
                    : Optional.of(new Weather(celsius, Boolean.TRUE.equals(rain), Boolean.TRUE.equals(snow)));
        } catch (IllegalArgumentException e) {
            throw new StatusController.BadRequest("the parameter " + e.getMessage());
        }
        try {
            return new SuggestRequest(limit == null ? DEFAULT_LIMIT : limit, anchor, Optional.ofNullable(occasion),
                    weather, Optional.empty());
        } catch (IllegalArgumentException e) {
            throw new StatusController.BadRequest("the parameter " + e.getMessage());
        }
    }
}

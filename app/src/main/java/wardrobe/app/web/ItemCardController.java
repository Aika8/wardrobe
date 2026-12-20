package wardrobe.app.web;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.card.Corrections;
import wardrobe.domain.card.EditCard;
import wardrobe.domain.card.IncompleteCard;

/**
 * REST adapter: replace the card of one item (contract: {@code api/openapi.yaml}, {@code PUT /items/{id}/card},
 * schema {@code CardFields}). All seven fields are required: a missing or null one (or a null inside
 * {@code seasons}) is a 400 {@code BAD_REQUEST} naming the keys, refused here before the domain is called. The body
 * then goes to {@link EditCard#replace} only; whether the card is complete is decided by the domain's
 * {@code ConfirmCard}, and its {@link IncompleteCard} becomes a 400 {@code INCOMPLETE_CARD} naming the keys. The item
 * keeps its id and status. An unknown id is a 404 {@code UNKNOWN_ITEM} ({@link ApiErrors}). Unknown keys and words
 * that are not enum names fail JSON reading ({@link StrictJson}) and are a 400 {@code BAD_REQUEST}.
 */
@RestController
public class ItemCardController {

    /** Request body, schema {@code CardFields}. */
    public record CardFields(String name, ItemType type, Colour colour, Pattern pattern, Fabric fabric,
            List<Season> seasons, Formality formality) {}

    private final EditCard editCard;

    public ItemCardController(ItemCatalog catalog) {
        this.editCard = new EditCard(catalog);
    }

    @PutMapping("/items/{id}/card")
    public ItemView edit(@PathVariable String id, @RequestBody CardFields body) {
        if (id.isBlank()) {
            throw new MissingFields("the item id must not be blank", List.of());
        }
        return ItemView.of(editCard.replace(new ItemId(id), corrections(body)));
    }

    private static Corrections corrections(CardFields body) {
        List<String> missing = new ArrayList<>();
        if (body.name() == null) {
            missing.add("name");
        }
        if (body.type() == null) {
            missing.add("type");
        }
        if (body.colour() == null) {
            missing.add("colour");
        }
        if (body.pattern() == null) {
            missing.add("pattern");
        }
        if (body.fabric() == null) {
            missing.add("fabric");
        }
        if (body.seasons() == null || body.seasons().contains(null)) {
            missing.add("seasons");
        }
        if (body.formality() == null) {
            missing.add("formality");
        }
        if (!missing.isEmpty()) {
            throw new MissingFields("every card field is required and not null; missing: "
                    + String.join(", ", missing), missing);
        }
        Set<Season> seasons = EnumSet.noneOf(Season.class);
        seasons.addAll(body.seasons());
        return new Corrections(Optional.of(body.name()), Optional.of(body.type()), Optional.of(body.colour()),
                Optional.of(body.pattern()), Optional.of(body.fabric()), seasons, Optional.of(body.formality()));
    }

    @ExceptionHandler(IncompleteCard.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView incomplete(IncompleteCard e) {
        return new ErrorView(AddItemController.INCOMPLETE_CARD, "the card is not complete; still unknown: "
                + String.join(", ", e.keys()), e.keys());
    }

    @ExceptionHandler(MissingFields.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView missing(MissingFields e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), e.keys);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON with all seven card fields, like"
                + " {\"name\": \"Blue shirt\", \"type\": \"TOP\", \"colour\": \"BLUE\", \"pattern\": \"PLAIN\","
                + " \"fabric\": \"COTTON\", \"seasons\": [\"SUMMER\"], \"formality\": \"CASUAL\"}, enums as their"
                + " exact names and no other keys");
    }

    /** A body or id the contract does not accept, found after JSON reading. */
    static final class MissingFields extends RuntimeException {
        final List<String> keys;

        MissingFields(String message, List<String> keys) {
            super(message);
            this.keys = List.copyOf(keys);
        }
    }
}

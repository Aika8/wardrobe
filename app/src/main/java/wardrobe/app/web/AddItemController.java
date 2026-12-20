package wardrobe.app.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.net.URI;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.card.AddItem;
import wardrobe.domain.card.CardDraft;
import wardrobe.domain.card.Corrections;
import wardrobe.domain.card.IncompleteCard;

/**
 * REST adapter: add an item from a card the person confirmed (contract: {@code api/openapi.yaml}, {@code POST /items},
 * schema {@code NewItem}). The body becomes {@link Corrections} over {@link CardDraft#unknown()} and goes to
 * {@link AddItem}; what makes a card complete is decided only by the domain's {@code ConfirmCard}, and its
 * {@link IncompleteCard} becomes a 400 {@code INCOMPLETE_CARD} naming the keys. A value that is not one of its enum's
 * names, or a {@code null} inside {@code seasons}, is a 400 {@code BAD_REQUEST} naming the keys; it is refused, not
 * read as unknown or dropped. A key the schema does not declare ({@code additionalProperties: false}) is a 400
 * {@code BAD_REQUEST} naming it; it is never silently dropped. A name {@code ConfirmCard} refuses (longer than
 * {@code ConfirmCard.MAX_NAME} characters, or with a line break inside) is a 400 {@code BAD_REQUEST} with
 * {@code fields: ["name"]}, checked after the card is complete; nothing is added.
 */
@RestController
public class AddItemController {

    static final String INCOMPLETE_CARD = "INCOMPLETE_CARD";

    private final AddItem addItem;

    public AddItemController(AddItem addItem) {
        this.addItem = addItem;
    }

    /**
     * Request body, schema {@code NewItem}: every field optional, enums as their names. Every key the schema does not
     * declare (Jackson 3 ignores unknown keys by default) is collected by {@link #other}, in the order of the body, so
     * the card can be refused for it. A class, not a record: a record component holding those keys would itself be
     * bound as a JSON key and let that key through.
     */
    public static final class NewItem {
        public String name;
        public String type;
        public String colour;
        public String pattern;
        public String fabric;
        public List<String> seasons;
        public String formality;
        private final Map<String, Object> others = new LinkedHashMap<>();

        @JsonAnySetter
        public void other(String key, Object value) {
            others.put(key, value);
        }

        List<String> undeclared() {
            return List.copyOf(others.keySet());
        }
    }

    @PostMapping("/items")
    public ResponseEntity<ItemView> add(@RequestBody NewItem body) {
        if (!body.undeclared().isEmpty()) {
            throw new UnknownKeys(body.undeclared());
        }
        Corrections corrections = corrections(body);
        Item item;
        try {
            item = addItem.add(CardDraft.unknown(), corrections);
        } catch (IllegalArgumentException e) { // ConfirmCard's name check; its message starts with the field
            if (e.getMessage() != null && e.getMessage().startsWith("name:")) {
                throw new BadName(e.getMessage());
            }
            throw e;
        }
        return ResponseEntity.created(URI.create("/items/" + item.id().value())).body(ItemView.of(item));
    }

    private static Corrections corrections(NewItem body) {
        List<String> bad = new ArrayList<>();
        Optional<ItemType> type = word(ItemType.class, body.type, "type", bad);
        Optional<Colour> colour = word(Colour.class, body.colour, "colour", bad);
        Optional<Pattern> pattern = word(Pattern.class, body.pattern, "pattern", bad);
        Optional<Fabric> fabric = word(Fabric.class, body.fabric, "fabric", bad);
        Set<Season> seasons = EnumSet.noneOf(Season.class);
        if (body.seasons != null) {
            if (body.seasons.contains(null)) {
                bad.add("seasons");
            }
            body.seasons.forEach(s -> word(Season.class, s, "seasons", bad).ifPresent(seasons::add));
        }
        Optional<Formality> formality = word(Formality.class, body.formality, "formality", bad);
        if (!bad.isEmpty()) {
            throw new BadValues(bad);
        }
        return new Corrections(Optional.ofNullable(body.name), type, colour, pattern, fabric, seasons, formality);
    }

    /** The enum constant named exactly {@code value}; empty for null; a wrong name adds {@code key} to {@code bad}. */
    private static <E extends Enum<E>> Optional<E> word(Class<E> type, String value, String key, List<String> bad) {
        if (value == null) {
            return Optional.empty();
        }
        for (E e : type.getEnumConstants()) {
            if (e.name().equals(value)) {
                return Optional.of(e);
            }
        }
        if (!bad.contains(key)) {
            bad.add(key);
        }
        return Optional.empty();
    }

    @ExceptionHandler(IncompleteCard.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView incomplete(IncompleteCard e) {
        return new ErrorView(INCOMPLETE_CARD, "the card is not complete; still unknown: "
                + String.join(", ", e.keys()), e.keys());
    }

    @ExceptionHandler(BadValues.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badValues(BadValues e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), e.keys);
    }

    @ExceptionHandler(BadName.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badName(BadName e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), List.of("name"));
    }

    @ExceptionHandler(UnknownKeys.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unknownKeys(UnknownKeys e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage(), e.keys);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"name\": \"Blue shirt\", \"type\":"
                + " \"TOP\", \"seasons\": [\"SUMMER\"], ...} with every value a string and seasons a list");
    }

    /** Some values are not one of their enum's names (exact upper-case names only). */
    static final class BadValues extends RuntimeException {
        final List<String> keys;

        BadValues(List<String> keys) {
            super("not one of its names (exact upper-case names, as in GET /items): "
                    + String.join(", ", keys));
            this.keys = List.copyOf(keys);
        }
    }

    /** A name the domain's {@code ConfirmCard} refuses; the message is the domain's, starting with {@code name:}. */
    static final class BadName extends RuntimeException {
        BadName(String message) {
            super(message);
        }
    }

    /** Keys the {@code NewItem} schema does not declare. */
    static final class UnknownKeys extends RuntimeException {
        final List<String> keys;

        UnknownKeys(List<String> keys) {
            super(String.join(", ", keys) + ": not a key of the card (name, type, colour, pattern, fabric, seasons,"
                    + " formality)");
            this.keys = keys;
        }
    }
}

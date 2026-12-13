package wardrobe.domain.buy;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * An item the person is thinking of buying, described by herself (WR-068): no shop, no product catalogue, no model
 * call. She is looking at it, so an {@code UNKNOWN} colour, pattern or fabric is refused rather than kept unknown.
 */
public record Candidate(Optional<String> name, ItemType type, Colour colour, Pattern pattern, Fabric fabric,
                        Set<Season> seasons, Formality formality) {

    /** The id of a candidate judged as an item; no owned item has it. */
    public static final ItemId ID = new ItemId("candidate:new");

    /** The name of a candidate judged as an item when she gave none. */
    public static final String DEFAULT_NAME = "Candidate";

    public Candidate {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(colour, "colour");
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(fabric, "fabric");
        Objects.requireNonNull(formality, "formality");
        if (name.isPresent() && name.get().isBlank()) {
            throw new IllegalArgumentException("candidate: name, when given, must not be blank");
        }
        if (colour == Colour.UNKNOWN) {
            throw new IllegalArgumentException("candidate: colour must be known");
        }
        if (pattern == Pattern.UNKNOWN) {
            throw new IllegalArgumentException("candidate: pattern must be known");
        }
        if (fabric == Fabric.UNKNOWN) {
            throw new IllegalArgumentException("candidate: fabric must be known");
        }
        if (seasons == null || seasons.isEmpty()) {
            throw new IllegalArgumentException("candidate: seasons must name at least one season");
        }
        seasons = Set.copyOf(EnumSet.copyOf(seasons));
    }

    /**
     * The card of an owned item as a candidate (WR-157: «у тебя уже есть N похожих» after adding it). An item whose
     * colour, pattern or fabric is {@code UNKNOWN} gives {@link Optional#empty()}: a candidate refuses unknown fields,
     * and we never guess them (intent 01, invariant 5). The item's status and cut play no part.
     */
    public static Optional<Candidate> of(Item item) {
        Objects.requireNonNull(item, "item");
        if (item.colour() == Colour.UNKNOWN || item.pattern() == Pattern.UNKNOWN || item.fabric() == Fabric.UNKNOWN) {
            return Optional.empty();
        }
        return Optional.of(new Candidate(Optional.of(item.name()), item.type(), item.colour(), item.pattern(),
                item.fabric(), item.seasons(), item.formality()));
    }

    /** The card as a clean {@link Item}, so the existing rules judge it without a second copy of any rule. */
    public Item asItem() {
        return new Item(ID, name.orElse(DEFAULT_NAME), type, colour, pattern, fabric, seasons, formality,
                ItemStatus.CLEAN);
    }
}

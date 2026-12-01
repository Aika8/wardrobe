package wardrobe.domain.buy;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Item;

/**
 * What I already own that is like a candidate (WR-068): same type, same {@link ColourFamily} and same formality.
 * Every owned item counts, whatever its status (an item in the wash is still owned). An owned item whose family is
 * {@code UNKNOWN} is never similar: we cannot vouch for its colour.
 */
public final class Similar {
    private Similar() {
    }

    /** The owned items like {@code candidate}, in the order of {@code owned} (catalogue order). */
    public static List<Item> to(Candidate candidate, List<Item> owned) {
        Objects.requireNonNull(candidate, "candidate");
        Objects.requireNonNull(owned, "owned");
        ColourFamily family = ColourFamily.of(candidate.colour());
        return owned.stream()
                .filter(item -> item.type() == candidate.type())
                .filter(item -> item.formality() == candidate.formality())
                .filter(item -> ColourFamily.of(item.colour()) != ColourFamily.UNKNOWN)
                .filter(item -> ColourFamily.of(item.colour()) == family)
                .toList();
    }
}

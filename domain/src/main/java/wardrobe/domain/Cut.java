package wardrobe.domain;

import java.util.Objects;

/**
 * How an item is cut, within its type: what its drawing shows (ADR-0005). The rules read only the {@link ItemType};
 * the cut is the look. {@link #UNKNOWN} when nobody said: never guessed from the name (intent 01, invariant 5).
 */
public enum Cut {
    TEE(ItemType.TOP),
    SHIRT(ItemType.TOP),
    KNIT(ItemType.TOP),
    UNKNOWN(null);

    private final ItemType type;

    Cut(ItemType type) {
        this.type = type;
    }

    /** Whether an item of this type may have this cut; {@link #UNKNOWN} fits every type. */
    public boolean fits(ItemType itemType) {
        Objects.requireNonNull(itemType, "itemType");
        return this == UNKNOWN || type == itemType;
    }

    /** This cut if it fits the type, else {@link #UNKNOWN} (an edit that changes the type drops the cut). */
    public Cut keptFor(ItemType itemType) {
        return fits(itemType) ? this : UNKNOWN;
    }
}

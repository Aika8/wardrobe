package wardrobe.domain.buy;

import java.util.Objects;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

/**
 * A kind of item the wardrobe lacks: no owned item of {@code slot} goes with items of {@code formality}, shown by one
 * owned {@code example} that is left without that partner.
 */
public record Gap(ItemType slot, Formality formality, Item example) {

    public Gap {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(formality, "formality");
        Objects.requireNonNull(example, "example");
    }

    /** "no SHOES that go with BUSINESS (e.g. White shirt)". */
    public String message() {
        return "no " + slot + " that go with " + formality + " (e.g. " + example.name() + ")";
    }
}

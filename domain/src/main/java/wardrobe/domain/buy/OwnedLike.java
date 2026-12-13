package wardrobe.domain.buy;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;

/**
 * What else I own that is like one of my items (WR-157), right after adding it: «у тебя уже есть N похожих». The
 * rule of «similar» is {@link Similar#to} (WR-068) and only that; the item itself is never counted.
 */
public final class OwnedLike {
    private OwnedLike() {
    }

    /**
     * The items of {@code catalogue} other than {@code id} that are like it, in catalogue order; empty when the
     * item's card has an unknown colour, pattern or fabric ({@link Candidate#of}). An id the catalogue does not hold
     * throws {@link IllegalArgumentException}.
     */
    public static Optional<List<Item>> of(ItemId id, List<Item> catalogue) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(catalogue, "catalogue");
        Item item = catalogue.stream().filter(i -> i.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no item with id " + id.value()));
        List<Item> others = catalogue.stream().filter(i -> !i.id().equals(id)).toList();
        return Candidate.of(item).map(candidate -> Similar.to(candidate, others));
    }
}

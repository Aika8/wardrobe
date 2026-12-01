package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.ItemId;

/**
 * One line of the checks of an outfit, whatever check gave it: the check and the code are the enum names of the
 * source verdict (names as in {@code api/openapi.yaml}, WR-049); {@code OCCASION} for the occasion check and
 * {@code REPEAT} for the repeat check.
 */
public record CheckLine(String check, boolean goes, String code, List<ItemId> items, String reason) {
    public CheckLine {
        if (check == null || check.isBlank()) {
            throw new IllegalArgumentException("check must not be blank");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("a check line needs a reason (invariant 8)");
        }
    }
}

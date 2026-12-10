package wardrobe.app.web;

import java.util.List;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.Season;

/**
 * JSON shape of an item, as in {@code api/openapi.yaml} (schema {@code Item}). Seasons in calendar order; {@code next}
 * is {@link wardrobe.domain.ItemStatus#next()} in enum order, so the client never re-implements the status table;
 * {@code wearable} is {@link Item#availableForOutfit()}, so the client never derives it from {@code status};
 * {@code cut} is the item's {@link wardrobe.domain.Cut} (ADR-0005).
 */
public record ItemView(String id, String name, String type, String colour, String pattern, String fabric,
                       List<String> seasons, String formality, String status, List<String> next,
                       boolean wearable, String cut) {

    static ItemView of(Item item) {
        return new ItemView(item.id().value(), item.name(), item.type().name(), item.colour().name(),
                item.pattern().name(), item.fabric().name(),
                item.seasons().stream().sorted().map(Season::name).toList(),
                item.formality().name(), item.status().name(),
                item.status().next().stream().sorted().map(ItemStatus::name).toList(),
                item.availableForOutfit(), item.cut().name());
    }

    /**
     * An archived item: the same fields as {@link #of}, but {@code next} is empty and {@code wearable} is false.
     * Archiving takes the item out of every view of the catalogue (no outfit offers it, {@code PUT
     * /items/{id}/status} answers 404 for it), so nothing may be done to it but restore; its {@code status} is kept
     * as it was. Used by {@link ArchiveController} for the archive answer and {@code GET /archive}.
     */
    static ItemView archived(Item item) {
        ItemView view = of(item);
        return new ItemView(view.id(), view.name(), view.type(), view.colour(), view.pattern(), view.fabric(),
                view.seasons(), view.formality(), view.status(), List.of(), false, view.cut());
    }
}

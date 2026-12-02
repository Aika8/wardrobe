package wardrobe.app.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;
import wardrobe.domain.history.StatusTimeline;

/**
 * REST adapter: one item's status history (contract: {@code api/openapi.yaml}, {@code GET /items/{id}/history}).
 * The changes are the {@link StatusHistory}'s in the order recorded; {@code since} is {@link StatusTimeline#since},
 * null when unknown. An unknown id is {@link UnknownItem}, 404 in {@link ApiErrors}.
 */
@RestController
public class StatusHistoryController {

    /** Schema {@code StatusHistory}. */
    public record StatusHistoryView(ItemView item, String since, List<ChangeView> changes) {}

    /** Schema {@code StatusHistoryChange}. */
    public record ChangeView(ItemStatus from, ItemStatus to, String on) {
        static ChangeView of(StatusChange c) {
            return new ChangeView(c.from(), c.to(), c.on().toString());
        }
    }

    private final ItemCatalog catalog;
    private final StatusHistory history;

    public StatusHistoryController(ItemCatalog catalog, StatusHistory history) {
        this.catalog = catalog;
        this.history = history;
    }

    @GetMapping("/items/{id}/history")
    public StatusHistoryView history(@PathVariable String id) {
        if (id.isBlank()) {
            throw new StatusController.BadRequest("the item id must not be blank");
        }
        ItemId itemId = new ItemId(id);
        Item item = catalog.find(itemId).orElseThrow(() -> new UnknownItem(itemId));
        List<StatusChange> changes = history.of(itemId);
        String since = StatusTimeline.since(item, changes).map(Day::toString).orElse(null);
        return new StatusHistoryView(ItemView.of(item), since, changes.stream().map(ChangeView::of).toList());
    }
}

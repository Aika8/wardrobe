package wardrobe.app.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;

/**
 * REST adapter: archive and restore items (contract: {@code api/openapi.yaml}, {@code POST /items/{id}/archive},
 * {@code GET /archive}, {@code POST /archive/{id}/restore}). Items are never deleted; what archiving means is the
 * catalogue port's ({@link ItemCatalog#archive}, {@link ItemCatalog#restore}). An unknown id is {@link UnknownItem},
 * 404 in {@link ApiErrors}; a blank id is a 400 there, as for {@code GET /items/{id}}. An archived item is sent as
 * {@link ItemView#archived} (not wearable, no status moves); a restored one as {@link ItemView#of} again.
 */
@RestController
public class ArchiveController {

    private final ItemCatalog catalog;

    public ArchiveController(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @PostMapping("/items/{id}/archive")
    public ItemView archive(@PathVariable String id) {
        return ItemView.archived(catalog.archive(itemId(id)));
    }

    @GetMapping("/archive")
    public List<ItemView> archived() {
        return catalog.archived().stream().map(ItemView::archived).toList();
    }

    @PostMapping("/archive/{id}/restore")
    public ItemView restore(@PathVariable String id) {
        return ItemView.of(catalog.restore(itemId(id)));
    }

    private static ItemId itemId(String id) {
        if (id.isBlank()) {
            throw new StatusController.BadRequest("the item id must not be blank");
        }
        return new ItemId(id);
    }
}

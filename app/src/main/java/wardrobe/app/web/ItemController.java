package wardrobe.app.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;

/**
 * REST adapter: one item by id (contract: {@code api/openapi.yaml}, {@code GET /items/{id}}), the same
 * {@link ItemView} as in {@code GET /items}. An unknown id is {@link UnknownItem}, 404 in {@link ApiErrors}; a blank
 * id is a 400 there, as for {@code GET /items/{id}/history}. The fixed path {@code /items/orphans} wins over this one.
 */
@RestController
public class ItemController {

    private final ItemCatalog catalog;

    public ItemController(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/items/{id}")
    public ItemView item(@PathVariable String id) {
        if (id.isBlank()) {
            throw new StatusController.BadRequest("the item id must not be blank");
        }
        ItemId itemId = new ItemId(id);
        return ItemView.of(catalog.find(itemId).orElseThrow(() -> new UnknownItem(itemId)));
    }
}

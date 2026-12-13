package wardrobe.app.web;

import java.util.List;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.buy.OwnedLike;

/**
 * REST adapter: the other owned items like one item (contract: {@code api/openapi.yaml},
 * {@code GET /items/{id}/similar}, WR-157), for «у тебя уже есть N похожих» right after adding it. The domain's
 * {@link OwnedLike} decides over one snapshot of the catalogue; this class only maps its answer and never decides.
 * A path of its own rather than a field of the {@code POST /items} answer, so the {@code Item} body stays as it is
 * (DECISIONS.md, WR-157).
 */
@RestController
public class SimilarController {

    /** The answer, schema {@code OwnedLike}. */
    public record OwnedLikeView(boolean known, int count, List<ItemView> items) {}

    private final ItemCatalog catalog;

    public SimilarController(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/items/{id}/similar")
    public OwnedLikeView similar(@PathVariable String id) {
        if (id.isBlank()) {
            throw new StatusController.BadRequest("the item id must not be blank");
        }
        ItemId itemId = new ItemId(id);
        List<Item> all = catalog.all();
        if (all.stream().noneMatch(i -> i.id().equals(itemId))) {
            throw new UnknownItem(itemId); // checked on the same snapshot the domain is given
        }
        Optional<List<Item>> like = OwnedLike.of(itemId, all);
        return like.map(items -> new OwnedLikeView(true, items.size(), items.stream().map(ItemView::of).toList()))
                .orElseGet(() -> new OwnedLikeView(false, 0, List.of()));
    }
}

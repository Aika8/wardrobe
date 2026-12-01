package wardrobe.app.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.suggest.Orphan;
import wardrobe.domain.suggest.Orphans;

/**
 * REST adapter: the clean items that go into no outfit (contract: {@code api/openapi.yaml}, {@code GET /items/orphans}).
 * The domain's {@link Orphans} decides which items they are, what they lack and why, with the server's combination
 * rule (see {@link wardrobe.app.MatchConfig}: {@code Combination.standard()}); this class only maps the answer.
 */
@RestController
public class OrphansController {

    /** One orphan, schema {@code Orphan}. */
    public record OrphanView(ItemView item, List<String> missing, String reason) {

        static OrphanView of(Orphan orphan) {
            return new OrphanView(ItemView.of(orphan.item()),
                    orphan.missing().stream().map(ItemType::name).toList(), orphan.reason());
        }
    }

    private final ItemCatalog catalog;
    private final Orphans orphans;

    public OrphansController(ItemCatalog catalog, CombinationRule combination) {
        this.catalog = catalog;
        this.orphans = new Orphans(combination);
    }

    @GetMapping("/items/orphans")
    public List<OrphanView> orphans() {
        return orphans.find(catalog.all()).stream().map(OrphanView::of).toList();
    }
}

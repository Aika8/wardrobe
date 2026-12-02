package wardrobe.app.web;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemType;
import wardrobe.domain.buy.Gap;
import wardrobe.domain.buy.Gaps;

/**
 * REST adapter: what the wardrobe lacks to complete an outfit (contract: {@code api/openapi.yaml},
 * {@code GET /wardrobe/gaps}). The domain's {@link Gaps#find} decides the gaps, their examples and their order over
 * the whole catalogue; this class only maps the answer.
 */
@RestController
public class GapsController {

    /** Schema {@code Gaps}. */
    public record GapsView(List<GapView> gaps) {
    }

    /** Schema {@code Gap}. */
    public record GapView(ItemType slot, Formality formality, ItemView example, String message) {

        static GapView of(Gap gap) {
            return new GapView(gap.slot(), gap.formality(), ItemView.of(gap.example()), gap.message());
        }
    }

    private final ItemCatalog catalog;

    public GapsController(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/wardrobe/gaps")
    public GapsView gaps() {
        return new GapsView(Gaps.find(catalog.all()).stream().map(GapView::of).toList());
    }
}

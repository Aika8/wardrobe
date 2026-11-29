package wardrobe.app.web;

import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Formality;
import wardrobe.domain.occasion.Occasion;

/**
 * REST adapter: every occasion and the formality range it allows (contract: {@code api/openapi.yaml},
 * {@code GET /occasions}). It only reads the domain table {@link Occasion}, so the client never keeps a copy of it.
 */
@RestController
public class OccasionsController {

    /** One entry of the answer, schema {@code OccasionRange}. */
    public record OccasionRange(Occasion occasion, Formality min, Formality max) {}

    @GetMapping("/occasions")
    public List<OccasionRange> list() {
        return Arrays.stream(Occasion.values())
                .map(o -> new OccasionRange(o, o.min(), o.max()))
                .toList();
    }
}

package wardrobe.app.web;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.buy.BuyVerdict;
import wardrobe.domain.buy.Candidate;
import wardrobe.domain.buy.Gap;
import wardrobe.domain.buy.Gaps;
import wardrobe.domain.buy.Opens;
import wardrobe.domain.buy.ShouldBuy;
import wardrobe.domain.buy.Similar;
import wardrobe.domain.match.CombinationRule;

/**
 * REST adapter: "should I buy this?" (contract: {@code api/openapi.yaml}, {@code POST /buy/check}, WR-092). Reads the
 * body into a {@link Candidate} and composes the domain over the whole catalogue: {@link Similar#to}, {@link Opens#with}
 * with the combination rule bean ({@link wardrobe.app.MatchConfig}: {@code Combination.standard()}), {@link Gaps#find},
 * then {@link ShouldBuy#judge}. It decides nothing itself and stores nothing: the candidate never joins the catalogue.
 * A missing field is worded here; an UNKNOWN colour, pattern or fabric, a blank name or no season by
 * {@link Candidate}'s own message.
 */
@RestController
public class ShouldBuyController {

    /** Request body, schema {@code BuyCandidate}. */
    public record CandidateBody(String name, ItemType type, Colour colour, Pattern pattern, Fabric fabric,
                                List<Season> seasons, Formality formality) {}

    /** Schema {@code BuyReason}. */
    public record ReasonView(String code, String text) {
        static ReasonView of(BuyVerdict.BuyReason reason) {
            return new ReasonView(reason.code().name(), reason.text());
        }
    }

    /** Schema {@code BuyPair}. */
    public record PairView(ItemView item, String reason) {
        static PairView of(Opens.Pair pair) {
            return new PairView(ItemView.of(pair.item()), pair.reason());
        }
    }

    /** Answer, schema {@code BuyCheck}. */
    public record BuyCheckView(String answer, List<ReasonView> reasons, List<ItemView> similar, List<PairView> pairs,
                               Integer outfits, List<List<String>> outfitExamples,
                               List<GapsController.GapView> fills) {}

    private final ItemCatalog catalog;
    private final CombinationRule combination;

    public ShouldBuyController(ItemCatalog catalog, CombinationRule combination) {
        this.catalog = catalog;
        this.combination = combination;
    }

    @PostMapping("/buy/check")
    public BuyCheckView check(@RequestBody CandidateBody body) {
        Candidate candidate = candidate(body);
        List<Item> owned = catalog.all();
        List<Item> similar = Similar.to(candidate, owned);
        Opens opens = Opens.with(candidate, owned, combination);
        List<Gap> gaps = Gaps.find(owned);
        BuyVerdict verdict = ShouldBuy.judge(candidate, similar, opens.pairs().size(), gaps);
        return new BuyCheckView(
                verdict.answer().name(),
                verdict.reasons().stream().map(ReasonView::of).toList(),
                similar.stream().map(ItemView::of).toList(),
                opens.pairs().stream().map(PairView::of).toList(),
                opens.outfits().isPresent() ? opens.outfits().getAsInt() : null,
                opens.outfitExamples().stream()
                        .map(outfit -> outfit.stream().map(item -> item.id().value()).toList())
                        .toList(),
                verdict.fills().stream().map(GapsController.GapView::of).toList());
    }

    /** An unreadable or missing body, or a value outside an enum; {@link ApiErrors}' own wording is about statuses. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"type\": \"SHOES\", \"colour\": \"BLACK\","
                + " \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"seasons\": [\"AUTUMN\"], \"formality\": \"BUSINESS\"}"
                + " with values as in an item");
    }

    private static Candidate candidate(CandidateBody body) {
        required("type", body.type());
        required("colour", body.colour());
        required("pattern", body.pattern());
        required("fabric", body.fabric());
        required("seasons", body.seasons());
        required("formality", body.formality());
        if (body.seasons().contains(null)) {
            throw new StatusController.BadRequest("seasons: must not contain null");
        }
        if (!body.seasons().isEmpty() && EnumSet.copyOf(body.seasons()).size() != body.seasons().size()) {
            throw new StatusController.BadRequest("seasons: " + body.seasons() + " names a season twice");
        }
        try {
            return new Candidate(Optional.ofNullable(body.name()), body.type(), body.colour(), body.pattern(),
                    body.fabric(), Set.copyOf(body.seasons()), body.formality());
        } catch (IllegalArgumentException refused) { // Candidate's checks; each message names the field
            throw new StatusController.BadRequest(refused.getMessage());
        }
    }

    private static void required(String field, Object value) {
        if (value == null) {
            throw new StatusController.BadRequest(field + ": is required");
        }
    }
}

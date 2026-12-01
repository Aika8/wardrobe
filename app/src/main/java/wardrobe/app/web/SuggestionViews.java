package wardrobe.app.web;

import java.util.List;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.outfit.Explain;
import wardrobe.domain.suggest.CheckLine;
import wardrobe.domain.suggest.Rejection;
import wardrobe.domain.suggest.ScoreLine;
import wardrobe.domain.suggest.SuggestResult;
import wardrobe.domain.suggest.Suggestion;

/**
 * JSON shapes of the suggestion answers, as in {@code api/openapi.yaml} ({@code SuggestResult}, {@code Suggestion},
 * {@code ScoreLine}, {@code CheckLine}, {@code Rejection}). Pure mapping of the domain's {@link SuggestResult}, in
 * its order; a suggestion's {@code why} is {@link Explain#outfit} through the {@code WhyLine} view of
 * {@link OutfitCheckController.WhyLineView}, and an item is an {@link ItemView}.
 */
public final class SuggestionViews {

    private SuggestionViews() {
    }

    /** Schema {@code SuggestResult}. */
    public record SuggestResultView(List<SuggestionView> suggestions, int candidatesTried,
                                    List<RejectionView> rejections, List<String> missing) {}

    /** Schema {@code Suggestion}. */
    public record SuggestionView(List<ItemView> items, int score, List<ScoreLineView> scoreLines,
                                 List<CheckLineView> checks, List<OutfitCheckController.WhyLineView> why) {}

    /** Schema {@code ScoreLine}. */
    public record ScoreLineView(String criterion, boolean earned, int points, String reason) {}

    /** Schema {@code CheckLine}. */
    public record CheckLineView(String check, boolean goes, String code, List<String> items, String reason) {}

    /** Schema {@code Rejection}. */
    public record RejectionView(String check, String code, int count) {}

    static SuggestResultView of(SuggestResult r) {
        return new SuggestResultView(
                r.suggestions().stream().map(SuggestionViews::suggestion).toList(),
                r.candidatesTried(),
                r.rejections().stream().map(SuggestionViews::rejection).toList(),
                r.missing().stream().map(ItemType::name).toList());
    }

    static SuggestionView suggestion(Suggestion s) {
        return new SuggestionView(
                s.outfit().items().stream().map(ItemView::of).toList(),
                s.score(),
                s.scoreLines().stream().map(SuggestionViews::scoreLine).toList(),
                s.checks().stream().map(SuggestionViews::checkLine).toList(),
                Explain.outfit(s.outfit()).stream().map(OutfitCheckController.WhyLineView::of).toList());
    }

    static ScoreLineView scoreLine(ScoreLine l) {
        return new ScoreLineView(l.criterion().name(), l.earned(), l.points(), l.reason());
    }

    static CheckLineView checkLine(CheckLine l) {
        return new CheckLineView(l.check(), l.goes(), l.code(), l.items().stream().map(ItemId::value).toList(),
                l.reason());
    }

    static RejectionView rejection(Rejection r) {
        return new RejectionView(r.check(), r.code(), r.count());
    }
}

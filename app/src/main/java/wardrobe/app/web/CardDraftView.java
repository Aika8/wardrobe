package wardrobe.app.web;

import java.util.List;
import wardrobe.domain.Season;
import wardrobe.domain.card.CardDraft;
import wardrobe.domain.card.Doubt;
import wardrobe.domain.card.ParsedCard;

/**
 * JSON shapes of {@code POST /cards/parse} ({@code api/openapi.yaml}: schemas {@code ParsedCard}, {@code CardDraft},
 * {@code Doubt}). A plain mapping of the domain's {@link ParsedCard}: an empty {@code Optional} becomes {@code null},
 * an enum its name, seasons stay in enum order. It decides nothing.
 */
public final class CardDraftView {

    private CardDraftView() {
    }

    /** Schema {@code ParsedCard}. */
    public record ParsedCardView(DraftView draft, List<DoubtView> doubts) {
        static ParsedCardView of(ParsedCard parsed) {
            return new ParsedCardView(DraftView.of(parsed.draft()),
                    parsed.doubts().stream().map(DoubtView::of).toList());
        }
    }

    /** Schema {@code CardDraft}; {@code null} for an unknown name, type or formality. */
    public record DraftView(String name, String type, String colour, String pattern, String fabric,
            List<String> seasons, String formality) {
        static DraftView of(CardDraft d) {
            return new DraftView(
                    d.name().orElse(null),
                    d.type().map(Enum::name).orElse(null),
                    d.colour().name(),
                    d.pattern().name(),
                    d.fabric().name(),
                    d.seasons().stream().sorted().map(Season::name).toList(),
                    d.formality().map(Enum::name).orElse(null));
        }
    }

    /** Schema {@code Doubt}. */
    public record DoubtView(String key, String raw, String why) {
        static DoubtView of(Doubt d) {
            return new DoubtView(d.key(), d.raw(), d.why().name());
        }
    }
}

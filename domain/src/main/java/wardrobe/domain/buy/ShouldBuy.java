package wardrobe.domain.buy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import wardrobe.domain.Item;
import wardrobe.domain.buy.BuyVerdict.Answer;
import wardrobe.domain.buy.BuyVerdict.BuyReason;
import wardrobe.domain.buy.BuyVerdict.BuyReason.Code;
import wardrobe.domain.match.FormalityRule;

/**
 * "Should I buy it?" (WR-081): a verdict from what is already known about the candidate. The similar items come from
 * {@link Similar#to}, the pair count from {@code Opens}, the gaps from {@link Gaps#find}; nothing is recomputed here.
 * Whether a candidate goes with a gap's example is asked of {@link FormalityRule}. The thresholds are Aika's to tune
 * (DECISIONS.md, WR-081).
 */
public final class ShouldBuy {

    /** Fewer clean pairs than this → SKIP, before anything else. */
    static final int MIN_PAIRS = 1;

    /** This many similar owned items or more → SKIP, unless the candidate fills a gap. */
    static final int TOO_MANY_SIMILAR = 2;

    private ShouldBuy() {
    }

    /**
     * Rules, in order: no pairs → SKIP; fills a gap → BUY; too many similar → SKIP; otherwise THINK. Reasons, in
     * order: one about similar items, one about pairs, one per filled gap (or one saying it fills none).
     */
    public static BuyVerdict judge(Candidate c, List<Item> similar, int pairs, List<Gap> gaps) {
        Objects.requireNonNull(c, "candidate");
        Objects.requireNonNull(similar, "similar");
        Objects.requireNonNull(gaps, "gaps");
        if (pairs < 0) {
            throw new IllegalArgumentException("should buy: pairs must not be negative, was " + pairs);
        }
        List<Gap> fills = fills(c, gaps);
        return new BuyVerdict(answer(similar.size(), pairs, fills), fills, reasons(similar, pairs, fills));
    }

    private static List<Gap> fills(Candidate c, List<Gap> gaps) {
        FormalityRule formality = new FormalityRule();
        Item asItem = c.asItem();
        return gaps.stream()
                .filter(gap -> gap.slot() == c.type())
                .filter(gap -> formality.judge(asItem, gap.example()).goes())
                .toList();
    }

    private static Answer answer(int similar, int pairs, List<Gap> fills) {
        if (pairs < MIN_PAIRS) {
            return Answer.SKIP;
        }
        if (!fills.isEmpty()) {
            return Answer.BUY;
        }
        if (similar >= TOO_MANY_SIMILAR) {
            return Answer.SKIP;
        }
        return Answer.THINK;
    }

    private static List<BuyReason> reasons(List<Item> similar, int pairs, List<Gap> fills) {
        List<BuyReason> reasons = new ArrayList<>();
        if (similar.isEmpty()) {
            reasons.add(new BuyReason(Code.NO_SIMILAR, "nothing similar in the wardrobe"));
        } else {
            String names = similar.stream().map(Item::name).collect(Collectors.joining(", "));
            reasons.add(new BuyReason(Code.ALREADY_HAVE_SIMILAR,
                    "already have " + similar.size() + " similar: " + names));
        }
        if (pairs == 0) {
            reasons.add(new BuyReason(Code.OPENS_NO_PAIRS, "nothing clean to wear it with"));
        } else {
            reasons.add(new BuyReason(Code.OPENS_PAIRS, "opens " + pairs + " pair(s) with clean items"));
        }
        if (fills.isEmpty()) {
            reasons.add(new BuyReason(Code.FILLS_NO_GAP, "fills no gap in the wardrobe"));
        } else {
            fills.forEach(gap -> reasons.add(new BuyReason(Code.FILLS_GAP, "fills a gap: " + gap.message())));
        }
        return reasons;
    }
}

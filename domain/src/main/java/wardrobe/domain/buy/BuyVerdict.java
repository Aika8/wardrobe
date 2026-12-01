package wardrobe.domain.buy;

import java.util.List;
import java.util.Objects;

/**
 * The answer to "should I buy it?" (WR-081), with the gaps the candidate fills and its reasons. There is no verdict
 * without reasons (intent 01, invariant 8).
 */
public record BuyVerdict(Answer answer, List<Gap> fills, List<BuyReason> reasons) {

    public BuyVerdict {
        Objects.requireNonNull(answer, "answer");
        fills = List.copyOf(fills);
        reasons = List.copyOf(reasons);
        if (reasons.isEmpty()) {
            throw new IllegalArgumentException("buy verdict: at least one reason is required");
        }
    }

    /** What to do with the candidate. */
    public enum Answer {
        BUY, THINK, SKIP
    }

    /** One reason behind a verdict: a stable code for the client and a text for the person. */
    public record BuyReason(Code code, String text) {

        public BuyReason {
            Objects.requireNonNull(code, "code");
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("buy reason " + code + ": text must not be blank");
            }
        }

        /** What the reason is about: similar items, pairs, gaps. */
        public enum Code {
            NO_SIMILAR, ALREADY_HAVE_SIMILAR, OPENS_PAIRS, OPENS_NO_PAIRS, FILLS_GAP, FILLS_NO_GAP
        }
    }
}

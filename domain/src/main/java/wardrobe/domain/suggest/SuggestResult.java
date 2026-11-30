package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.ItemType;

/**
 * The answer of {@link Suggest}: the suggestions (best first, may be empty), how many candidates were built and
 * checked, what turned candidates down (by count descending, then check order, then code) and which item types the
 * pool lacks (in {@link ItemType} order). An empty answer says why through the last two.
 */
public record SuggestResult(List<Suggestion> suggestions, int candidatesTried, List<Rejection> rejections,
                            List<ItemType> missing) {
    public SuggestResult {
        suggestions = List.copyOf(Objects.requireNonNull(suggestions, "suggestions"));
        if (candidatesTried < 0) {
            throw new IllegalArgumentException("candidatesTried must not be negative: " + candidatesTried);
        }
        rejections = List.copyOf(Objects.requireNonNull(rejections, "rejections"));
        missing = List.copyOf(Objects.requireNonNull(missing, "missing"));
    }
}

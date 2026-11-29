package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.outfit.Outfit;

/** An outfit with its score: one line per {@link RankCriterion} in enum order; the score is their sum. */
public record Ranked(Outfit outfit, int score, List<ScoreLine> lines) {
    public Ranked {
        Objects.requireNonNull(outfit, "outfit");
        lines = List.copyOf(lines);
        int sum = lines.stream().mapToInt(ScoreLine::points).sum();
        if (score != sum) {
            throw new IllegalArgumentException("score " + score + " is not the sum of the lines " + sum);
        }
    }
}

package wardrobe.domain.suggest;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.outfit.Outfit;

/** One suggested outfit: its score with the lines of {@link Ranking}, and every check it passed. */
public record Suggestion(Outfit outfit, int score, List<ScoreLine> scoreLines, List<CheckLine> checks) {
    public Suggestion {
        Objects.requireNonNull(outfit, "outfit");
        scoreLines = List.copyOf(Objects.requireNonNull(scoreLines, "scoreLines"));
        checks = List.copyOf(Objects.requireNonNull(checks, "checks"));
    }
}

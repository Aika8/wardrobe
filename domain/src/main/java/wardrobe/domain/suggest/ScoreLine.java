package wardrobe.domain.suggest;

import java.util.Objects;

/** One criterion applied to one outfit: whether it was earned, the points it gave, and why. */
public record ScoreLine(RankCriterion criterion, boolean earned, int points, String reason) {
    public ScoreLine {
        Objects.requireNonNull(criterion, "criterion");
        if (points != (earned ? criterion.points() : 0)) {
            throw new IllegalArgumentException(criterion + ": points " + points + " do not match earned=" + earned);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(criterion + ": reason must not be blank");
        }
    }

    static ScoreLine of(RankCriterion criterion, boolean earned, String reason) {
        return new ScoreLine(criterion, earned, earned ? criterion.points() : 0, reason);
    }
}

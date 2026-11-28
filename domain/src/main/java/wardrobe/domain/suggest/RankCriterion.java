package wardrobe.domain.suggest;

/**
 * What earns an outfit points in {@link Ranking}. The points are Aika's to tune (DECISIONS.md, WR-047). The names
 * go into the API contract: do not rename.
 */
public enum RankCriterion {
    /** All items but accessories have the same formality. */
    SAME_FORMALITY(2),
    /** At most one distinct non-neutral colour over all items, and no item of unknown colour. */
    AT_MOST_ONE_ACCENT(1),
    /** One season is shared by every item. */
    COMMON_SEASON(1),
    /** Exactly one item has a pattern other than plain, and no item's pattern is unknown. */
    ONE_STATEMENT_PATTERN(1);

    private final int points;

    RankCriterion(int points) {
        this.points = points;
    }

    /** The points an outfit earns when it meets this criterion. */
    public int points() {
        return points;
    }
}

package wardrobe.domain.trip;

import java.util.List;

/**
 * A trip move {@link TripMoves} does not make because some items cannot move: one problem per item, naming it and
 * its status. When this is thrown, no item has moved.
 */
public final class TripRefused extends RuntimeException {
    private final List<String> problems;

    public TripRefused(List<String> problems) {
        super(String.join("; ", problems));
        if (problems.isEmpty()) {
            throw new IllegalArgumentException("a refusal names at least one problem");
        }
        this.problems = List.copyOf(problems);
    }

    /** One line per item that cannot move, in input order. */
    public List<String> problems() {
        return problems;
    }
}

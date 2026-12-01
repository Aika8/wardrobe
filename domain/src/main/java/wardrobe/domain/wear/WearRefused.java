package wardrobe.domain.wear;

/** A wear log {@link LogWear} does not take: a day after today, no items, or an item twice in one event. */
public final class WearRefused extends RuntimeException {
    public WearRefused(String message) {
        super(message);
    }

    public WearRefused(String message, Throwable cause) {
        super(message, cause);
    }
}

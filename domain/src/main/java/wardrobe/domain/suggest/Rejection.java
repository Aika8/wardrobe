package wardrobe.domain.suggest;

/** How many candidates (or items, for {@code PREFILTER}) one check turned down, and with which code. */
public record Rejection(String check, String code, int count) {
    public Rejection {
        if (check == null || check.isBlank()) {
            throw new IllegalArgumentException("check must not be blank");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1: " + count);
        }
    }
}

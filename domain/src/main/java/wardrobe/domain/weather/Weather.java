package wardrobe.domain.weather;

/**
 * The weather of a day as the caller passes it in: no weather service, no clock (WR-041). {@code celsius} is a whole
 * degree in {@value #MIN_CELSIUS}…{@value #MAX_CELSIUS} inclusive.
 */
public record Weather(int celsius, boolean rain, boolean snow) {

    public static final int MIN_CELSIUS = -60;
    public static final int MAX_CELSIUS = 60;

    public Weather {
        if (celsius < MIN_CELSIUS || celsius > MAX_CELSIUS) {
            throw new IllegalArgumentException("celsius: " + celsius + " is outside " + MIN_CELSIUS + "…"
                    + MAX_CELSIUS);
        }
    }
}

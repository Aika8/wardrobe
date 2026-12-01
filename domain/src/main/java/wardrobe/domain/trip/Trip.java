package wardrobe.domain.trip;

/**
 * A trip as the caller describes it (WR-070): how many days, the expected lowest and highest temperature of the whole
 * trip in whole degrees Celsius, and whether there is a chance to do laundry on the way.
 *
 * <p>{@code days} is {@value #MIN_DAYS}…{@value #MAX_DAYS}; {@value #MIN_TEMP} ≤ {@code minTemp} ≤ {@code maxTemp} ≤
 * {@value #MAX_TEMP}.
 */
public record Trip(int days, int minTemp, int maxTemp, boolean laundry) {

    public static final int MIN_DAYS = 1;
    public static final int MAX_DAYS = 60;
    public static final int MIN_TEMP = -50;
    public static final int MAX_TEMP = 50;

    public Trip {
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new IllegalArgumentException("days: " + days + " is outside " + MIN_DAYS + "…" + MAX_DAYS);
        }
        if (minTemp < MIN_TEMP || minTemp > MAX_TEMP) {
            throw new IllegalArgumentException("minTemp: " + minTemp + " is outside " + MIN_TEMP + "…" + MAX_TEMP);
        }
        if (maxTemp < MIN_TEMP || maxTemp > MAX_TEMP) {
            throw new IllegalArgumentException("maxTemp: " + maxTemp + " is outside " + MIN_TEMP + "…" + MAX_TEMP);
        }
        if (minTemp > maxTemp) {
            throw new IllegalArgumentException("minTemp: " + minTemp + " is above maxTemp: " + maxTemp);
        }
    }
}

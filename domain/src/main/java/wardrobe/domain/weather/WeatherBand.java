package wardrobe.domain.weather;

import java.util.EnumSet;
import java.util.Set;
import wardrobe.domain.Season;

/**
 * A temperature band: which seasons of item suit it and whether it asks for outerwear. Each band states both as
 * constructor arguments, so a band cannot be added without deciding them. The bounds are inclusive; the table is
 * Aika's to tune (DECISIONS.md, WR-041).
 */
public enum WeatherBand {
    FREEZING(Integer.MIN_VALUE, 0, EnumSet.of(Season.WINTER), Outerwear.REQUIRED),
    COLD(1, 10, EnumSet.of(Season.AUTUMN, Season.WINTER, Season.SPRING), Outerwear.REQUIRED),
    MILD(11, 18, EnumSet.of(Season.SPRING, Season.AUTUMN), Outerwear.OPTIONAL),
    WARM(19, 25, EnumSet.of(Season.SPRING, Season.SUMMER), Outerwear.OPTIONAL),
    HOT(26, Integer.MAX_VALUE, EnumSet.of(Season.SUMMER), Outerwear.NOT_WANTED);

    private final int lowest;
    private final int highest;
    private final Set<Season> seasons;
    private final Outerwear outerwear;

    WeatherBand(int lowest, int highest, Set<Season> seasons, Outerwear outerwear) {
        this.lowest = lowest;
        this.highest = highest;
        this.seasons = Set.copyOf(seasons);
        this.outerwear = outerwear;
    }

    /** The band this temperature falls into; every int falls into exactly one. */
    public static WeatherBand of(int celsius) {
        for (WeatherBand band : values()) {
            if (celsius >= band.lowest && celsius <= band.highest) {
                return band;
            }
        }
        throw new IllegalStateException("no band for " + celsius + " °C");
    }

    /** The seasons of item that suit this band. */
    public Set<Season> seasons() {
        return seasons;
    }

    /** Whether this band, without rain or snow, asks for outerwear. */
    public Outerwear outerwear() {
        return outerwear;
    }
}

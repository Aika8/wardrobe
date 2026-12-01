package wardrobe.domain.trip;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;

/**
 * What a trip asks to pack (WR-070): the seasons its temperatures cover, the seasons of its coldest day (outerwear must
 * suit that day) and how many items of each kind. No items are chosen here.
 *
 * <p>The temperature bands and the counts are a starting table for Aika to tune (DECISIONS.md, WR-070). The bands are
 * deliberately separate from {@code WeatherBand} (decision of 26 November). DRESS and ACCESSORY are not planned in
 * version 1, so they are absent from {@code counts}.
 */
public record TripNeeds(Set<Season> seasons, Set<Season> coldestSeasons, Map<ItemType, Integer> counts) {

    /** Warmest whole degree of the cold band (WINTER). */
    static final int COLD_MAX = 0;
    /** Warmest whole degree of the mild band (SPRING and AUTUMN); from one degree above it the band is SUMMER. */
    static final int MILD_MAX = 15;
    /** Tops packed at most when laundry is possible. */
    static final int TOPS_WITH_LAUNDRY = 4;
    /** One bottom per this many days, rounded up. */
    static final int DAYS_PER_BOTTOM = 3;
    /** Bottoms packed at most when laundry is possible. */
    static final int BOTTOMS_WITH_LAUNDRY = 2;
    /** Pairs of shoes for any trip. */
    static final int SHOES = 1;
    /** Outerwear is packed when the coldest day is at or below this degree. */
    static final int OUTERWEAR_AT_OR_BELOW = MILD_MAX;

    public TripNeeds {
        seasons = inOrder(seasons);
        coldestSeasons = inOrder(coldestSeasons);
        Map<ItemType, Integer> ordered = new EnumMap<>(ItemType.class);
        ordered.putAll(counts);
        counts = Collections.unmodifiableMap(ordered);
    }

    public static TripNeeds of(Trip trip) {
        Set<Season> seasons = EnumSet.noneOf(Season.class);
        for (int t = trip.minTemp(); t <= trip.maxTemp(); t++) {
            seasons.addAll(seasonsAt(t));
        }
        Map<ItemType, Integer> counts = new EnumMap<>(ItemType.class);
        int bottoms = (trip.days() + DAYS_PER_BOTTOM - 1) / DAYS_PER_BOTTOM;
        counts.put(ItemType.TOP, trip.laundry() ? Math.min(trip.days(), TOPS_WITH_LAUNDRY) : trip.days());
        counts.put(ItemType.BOTTOM, trip.laundry() ? Math.min(bottoms, BOTTOMS_WITH_LAUNDRY) : bottoms);
        counts.put(ItemType.OUTERWEAR, trip.minTemp() <= OUTERWEAR_AT_OR_BELOW ? 1 : 0);
        counts.put(ItemType.SHOES, SHOES);
        return new TripNeeds(seasons, seasonsAt(trip.minTemp()), counts);
    }

    private static Set<Season> inOrder(Set<Season> seasons) {
        Set<Season> ordered = EnumSet.noneOf(Season.class);
        ordered.addAll(seasons);
        return Collections.unmodifiableSet(ordered);
    }

    /** The one table of trip bands: t ≤ 0 → WINTER; 1…15 → SPRING and AUTUMN; t ≥ 16 → SUMMER. */
    static Set<Season> seasonsAt(int celsius) {
        if (celsius <= COLD_MAX) {
            return EnumSet.of(Season.WINTER);
        }
        if (celsius <= MILD_MAX) {
            return EnumSet.of(Season.SPRING, Season.AUTUMN);
        }
        return EnumSet.of(Season.SUMMER);
    }
}

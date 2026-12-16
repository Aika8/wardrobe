package wardrobe.domain.weather;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import wardrobe.domain.FabricWeight;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.weather.WeatherVerdict.Check;
import wardrobe.domain.weather.WeatherVerdict.Code;

/**
 * Judges a list of items against a day's weather: season, outerwear, fabric weight and shoes, always four verdicts in
 * that order. Fabric weight comes from {@link wardrobe.domain.Fabric#weight()} (the one table, WR-037); an unknown
 * weight is never vouched for (intent 01, invariant 5).
 */
public final class WeatherCheck {

    /** The types whose fabric is judged in the heat; shoes and accessories never are. */
    static final Set<ItemType> JUDGED_IN_HEAT =
            EnumSet.of(ItemType.TOP, ItemType.BOTTOM, ItemType.DRESS, ItemType.OUTERWEAR);
    /** The types whose fabric is judged in the freezing cold. */
    static final Set<ItemType> JUDGED_IN_FREEZING = EnumSet.of(ItemType.OUTERWEAR);

    private WeatherCheck() {
    }

    public static List<WeatherVerdict> judge(List<Item> items, Weather weather) {
        Objects.requireNonNull(items, "items");
        WeatherNeeds needs = WeatherNeeds.of(weather);
        return List.of(season(items, needs), outerwear(items, weather, needs), fabric(items, needs),
                shoes(items, needs));
    }

    private static WeatherVerdict season(List<Item> items, WeatherNeeds needs) {
        List<Item> wrong = only(items, item -> !needs.allowsSeason(item));
        if (wrong.isEmpty()) {
            return new WeatherVerdict(Check.SEASON, true, Code.SEASON_FITS, List.of(),
                    "every item suits " + at(needs));
        }
        return new WeatherVerdict(Check.SEASON, false, Code.WRONG_SEASON, ids(wrong),
                join(wrong) + " not for " + at(needs) + " (" + seasonWords(needs.seasons()) + ")");
    }

    private static WeatherVerdict outerwear(List<Item> items, Weather weather, WeatherNeeds needs) {
        List<Item> outer = only(items, item -> item.type() == ItemType.OUTERWEAR);
        if (needs.outerwear() == Outerwear.REQUIRED && outer.isEmpty()) {
            return new WeatherVerdict(Check.OUTERWEAR, false, Code.OUTERWEAR_MISSING, List.of(),
                    "outerwear is needed " + whyOuterwear(weather, needs));
        }
        if (needs.outerwear() == Outerwear.NOT_WANTED && !outer.isEmpty()) {
            return new WeatherVerdict(Check.OUTERWEAR, false, Code.OUTERWEAR_NOT_WANTED, ids(outer),
                    join(outer) + " too warm to wear on top at " + degrees(needs));
        }
        String why = switch (needs.outerwear()) {
            case REQUIRED -> "outerwear is there, needed " + whyOuterwear(weather, needs);
            case OPTIONAL -> "outerwear is up to you at " + degrees(needs);
            case NOT_WANTED -> "no outerwear, right for " + degrees(needs);
        };
        return new WeatherVerdict(Check.OUTERWEAR, true, Code.OUTERWEAR_OK, ids(outer), why);
    }

    private static WeatherVerdict fabric(List<Item> items, WeatherNeeds needs) {
        Set<ItemType> judged;
        FabricWeight wrongWeight;
        Code wrongCode;
        String wrongWords;
        switch (needs.band()) {
            case HOT -> {
                judged = JUDGED_IN_HEAT;
                wrongWeight = FabricWeight.HEAVY;
                wrongCode = Code.TOO_HEAVY_FOR_HEAT;
                wrongWords = " too heavy for " + degrees(needs);
            }
            case FREEZING -> {
                judged = JUDGED_IN_FREEZING;
                wrongWeight = FabricWeight.LIGHT;
                wrongCode = Code.TOO_LIGHT_FOR_COLD;
                wrongWords = " too light for " + degrees(needs);
            }
            default -> {
                return new WeatherVerdict(Check.FABRIC, true, Code.FABRIC_OK, List.of(),
                        "fabric weight is not judged at " + degrees(needs));
            }
        }
        List<Item> wrong = only(items, item -> judged.contains(item.type())
                && item.fabric().weight() == wrongWeight);
        if (!wrong.isEmpty()) {
            return new WeatherVerdict(Check.FABRIC, false, wrongCode, ids(wrong), join(wrong) + wrongWords);
        }
        List<Item> unknown = only(items, item -> judged.contains(item.type()) && !item.fabric().weight().known());
        if (!unknown.isEmpty()) {
            return new WeatherVerdict(Check.FABRIC, false, Code.UNKNOWN_FABRIC, ids(unknown),
                    "the fabric of " + names(unknown) + " is not known, so it cannot be judged for "
                            + degrees(needs));
        }
        return new WeatherVerdict(Check.FABRIC, true, Code.FABRIC_OK, List.of(),
                "the fabrics suit " + degrees(needs));
    }

    private static WeatherVerdict shoes(List<Item> items, WeatherNeeds needs) {
        List<ItemId> shoes = ids(only(items, item -> item.type() == ItemType.SHOES));
        if (!needs.snowShoes()) {
            return new WeatherVerdict(Check.SHOES, true, Code.SHOES_OK, shoes, "no snow at " + degrees(needs));
        }
        if (shoes.isEmpty()) {
            return new WeatherVerdict(Check.SHOES, true, Code.SHOES_OK, List.of(),
                    "snow at " + degrees(needs) + ", but no shoes in the list");
        }
        List<Item> notWinter = only(items, item -> item.type() == ItemType.SHOES
                && !item.seasons().contains(Season.WINTER));
        if (!notWinter.isEmpty()) {
            return new WeatherVerdict(Check.SHOES, false, Code.SHOES_NOT_FOR_SNOW, ids(notWinter),
                    join(notWinter) + " not winter shoes, and it snows at " + degrees(needs));
        }
        return new WeatherVerdict(Check.SHOES, true, Code.SHOES_OK, shoes,
                "winter shoes for the snow at " + degrees(needs));
    }

    private static String whyOuterwear(Weather weather, WeatherNeeds needs) {
        String fall = weather.rain() && weather.snow() ? "rain and snow"
                : weather.rain() ? "rain" : weather.snow() ? "snow" : null;
        boolean cold = needs.band().outerwear() == Outerwear.REQUIRED;
        if (fall == null) {
            return "at " + degrees(needs);
        }
        return (cold ? "at " + degrees(needs) + " and for the " : "for the ") + fall
                + (cold ? "" : " at " + degrees(needs));
    }

    private static List<Item> only(List<Item> items, Predicate<Item> which) {
        return items.stream().filter(which).toList();
    }

    /** The ids for a verdict's {@code items}; the reason's text uses {@link #names}. */
    private static List<ItemId> ids(List<Item> items) {
        return items.stream().map(Item::id).toList();
    }

    /** One item as a person reads it: "White sneakers (white-sneakers)". */
    private static String name(Item item) {
        return item.name() + " (" + item.id().value() + ")";
    }

    private static String at(WeatherNeeds needs) {
        return needs.band().name().toLowerCase(Locale.ROOT) + " weather, " + degrees(needs);
    }

    private static String degrees(WeatherNeeds needs) {
        return needs.celsius() + " °C";
    }

    private static String seasonWords(Set<Season> seasons) {
        return EnumSet.copyOf(seasons).stream().map(s -> s.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(", "));
    }

    /** The items with "is" or "are": "A (a), B (b) are". */
    private static String join(List<Item> items) {
        return names(items) + (items.size() == 1 ? " is" : " are");
    }

    private static String names(List<Item> items) {
        return items.stream().map(WeatherCheck::name).collect(Collectors.joining(", "));
    }
}

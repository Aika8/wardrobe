package wardrobe.domain;

import java.util.List;
import java.util.Set;

/** Invented items for {@link ItemQueryTest} (no real brands, no real person's things). */
public final class QueryItems {
    public static final Item NAVY_TROUSERS = item("q1", "Тёмно-синие брюки", ItemType.BOTTOM, Colour.NAVY,
            Set.of(Season.AUTUMN, Season.WINTER, Season.SPRING), ItemStatus.CLEAN);
    public static final Item STRIPED_TSHIRT = item("q2", "Striped T-shirt", ItemType.TOP, Colour.WHITE,
            Set.of(Season.SUMMER), ItemStatus.CLEAN);
    public static final Item WHITE_SHIRT = item("q3", "Белая рубашка", ItemType.TOP, Colour.WHITE,
            Set.of(Season.SPRING, Season.SUMMER, Season.AUTUMN), ItemStatus.IN_WASH);
    public static final Item RED_DRESS = item("q4", "Красное платье", ItemType.DRESS, Colour.RED,
            Set.of(Season.SUMMER), ItemStatus.CLEAN);
    public static final Item WINTER_COAT = item("q5", "Тёплое пальто", ItemType.OUTERWEAR, Colour.GREY,
            Set.of(Season.WINTER, Season.SPRING), ItemStatus.IN_REPAIR);
    public static final Item BLACK_BOOTS = item("q6", "Чёрные ботинки", ItemType.SHOES, Colour.BLACK,
            Set.of(Season.AUTUMN, Season.WINTER), ItemStatus.CLEAN);
    public static final Item BLUE_JEANS = item("q7", "Blue jeans", ItemType.BOTTOM, Colour.BLUE,
            Set.of(Season.SPRING, Season.AUTUMN), ItemStatus.ON_TRIP);
    public static final Item SILK_SCARF = item("q8", "Шёлковый платок", ItemType.ACCESSORY, Colour.RED,
            Set.of(Season.SPRING), ItemStatus.CLEAN);
    public static final Item GREEN_SWEATER = item("q9", "Зелёный свитер", ItemType.TOP, Colour.GREEN,
            Set.of(Season.WINTER), ItemStatus.CLEAN);

    private QueryItems() {
    }

    /** All the items above, in a fixed order. */
    public static List<Item> all() {
        return List.of(NAVY_TROUSERS, STRIPED_TSHIRT, WHITE_SHIRT, RED_DRESS, WINTER_COAT, BLACK_BOOTS, BLUE_JEANS,
                SILK_SCARF, GREEN_SWEATER);
    }

    private static Item item(String id, String name, ItemType type, Colour colour, Set<Season> seasons,
                             ItemStatus status) {
        return new Item(new ItemId(id), name, type, colour, Pattern.PLAIN, Fabric.COTTON, seasons, Formality.CASUAL,
                status);
    }
}

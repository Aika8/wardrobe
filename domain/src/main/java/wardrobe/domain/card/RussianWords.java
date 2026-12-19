package wardrobe.domain.card;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * The one table of Russian words a model answer may give instead of the English enum words of {@code docs/cards.md}
 * (WR-013; its scope is written in {@code DECISIONS.md}). Exact words only, after trimming, lower-casing and reading
 * «ё» as «е»: a word not in the table stays unknown — never the closest match (intent 01, invariant 5).
 *
 * <p>Colours, and the adjective words of patterns and formality («однотонный», «повседневный»), are listed in the
 * four forms an adjective takes (masculine, feminine, neuter, plural), since a model may agree the word with the
 * item («синяя рубашка», «однотонное пальто»). Phrases («в полоску», «смарт-кэжуал») do not change. A word belongs to one enum only: {@link Map#ofEntries}
 * refuses a duplicate key, so the table cannot quietly read one word two ways.
 *
 * <p>The table also holds the garment words of {@code docs/cards.md} («Garment words», WR-114), English and Russian
 * («skirt», «худи» → {@link ItemType}): one word table for the card, not a second one. The ambiguous garment words
 * («jumpsuit», «костюм») are in no reading and stay unknown; {@link #AMBIGUOUS} names them so nobody adds them.
 */
final class RussianWords {

    private static final Map<String, Enum<?>> WORDS = Map.ofEntries(
            // ItemType
            Map.entry("верх", ItemType.TOP),
            Map.entry("низ", ItemType.BOTTOM),
            Map.entry("платье", ItemType.DRESS),
            Map.entry("верхняя одежда", ItemType.OUTERWEAR),
            Map.entry("обувь", ItemType.SHOES),
            Map.entry("аксессуар", ItemType.ACCESSORY),
            // ItemType: garment words of docs/cards.md («платье» is above; "dress", "shoes" are enum words)
            Map.entry("shirt", ItemType.TOP), Map.entry("shirts", ItemType.TOP),
            Map.entry("blouse", ItemType.TOP), Map.entry("blouses", ItemType.TOP),
            Map.entry("t-shirt", ItemType.TOP), Map.entry("t-shirts", ItemType.TOP),
            Map.entry("sweater", ItemType.TOP), Map.entry("sweaters", ItemType.TOP),
            Map.entry("jumper", ItemType.TOP), Map.entry("jumpers", ItemType.TOP),
            Map.entry("hoodie", ItemType.TOP), Map.entry("hoodies", ItemType.TOP),
            Map.entry("cardigan", ItemType.TOP), Map.entry("cardigans", ItemType.TOP),
            Map.entry("рубашка", ItemType.TOP), Map.entry("рубашки", ItemType.TOP),
            Map.entry("блузка", ItemType.TOP), Map.entry("блузки", ItemType.TOP),
            Map.entry("футболка", ItemType.TOP), Map.entry("футболки", ItemType.TOP),
            Map.entry("свитер", ItemType.TOP), Map.entry("свитера", ItemType.TOP),
            Map.entry("джемпер", ItemType.TOP), Map.entry("джемперы", ItemType.TOP),
            Map.entry("худи", ItemType.TOP),
            Map.entry("кардиган", ItemType.TOP), Map.entry("кардиганы", ItemType.TOP),
            // AUTO-20261208-5: more garment words a model uses for ordinary items
            Map.entry("tops", ItemType.TOP),
            Map.entry("tee", ItemType.TOP), Map.entry("tees", ItemType.TOP),
            Map.entry("turtleneck", ItemType.TOP), Map.entry("turtlenecks", ItemType.TOP),
            Map.entry("топ", ItemType.TOP), Map.entry("топы", ItemType.TOP),
            Map.entry("водолазка", ItemType.TOP), Map.entry("водолазки", ItemType.TOP),
            Map.entry("trousers", ItemType.BOTTOM), Map.entry("jeans", ItemType.BOTTOM),
            Map.entry("skirt", ItemType.BOTTOM), Map.entry("skirts", ItemType.BOTTOM),
            Map.entry("shorts", ItemType.BOTTOM),
            Map.entry("брюки", ItemType.BOTTOM), Map.entry("джинсы", ItemType.BOTTOM),
            Map.entry("юбка", ItemType.BOTTOM), Map.entry("юбки", ItemType.BOTTOM),
            Map.entry("шорты", ItemType.BOTTOM),
            Map.entry("leggings", ItemType.BOTTOM), Map.entry("joggers", ItemType.BOTTOM),
            Map.entry("леггинсы", ItemType.BOTTOM), Map.entry("лосины", ItemType.BOTTOM),
            Map.entry("dresses", ItemType.DRESS),
            Map.entry("платья", ItemType.DRESS),
            Map.entry("coat", ItemType.OUTERWEAR), Map.entry("coats", ItemType.OUTERWEAR),
            Map.entry("jacket", ItemType.OUTERWEAR), Map.entry("jackets", ItemType.OUTERWEAR),
            Map.entry("trench", ItemType.OUTERWEAR), Map.entry("trenches", ItemType.OUTERWEAR),
            Map.entry("raincoat", ItemType.OUTERWEAR), Map.entry("raincoats", ItemType.OUTERWEAR),
            Map.entry("пальто", ItemType.OUTERWEAR),
            Map.entry("куртка", ItemType.OUTERWEAR), Map.entry("куртки", ItemType.OUTERWEAR),
            Map.entry("тренч", ItemType.OUTERWEAR), Map.entry("тренчи", ItemType.OUTERWEAR),
            Map.entry("плащ", ItemType.OUTERWEAR), Map.entry("плащи", ItemType.OUTERWEAR),
            Map.entry("blazer", ItemType.OUTERWEAR), Map.entry("blazers", ItemType.OUTERWEAR),
            Map.entry("puffer", ItemType.OUTERWEAR), Map.entry("puffers", ItemType.OUTERWEAR),
            Map.entry("parka", ItemType.OUTERWEAR), Map.entry("parkas", ItemType.OUTERWEAR),
            Map.entry("пиджак", ItemType.OUTERWEAR), Map.entry("пиджаки", ItemType.OUTERWEAR),
            Map.entry("жакет", ItemType.OUTERWEAR), Map.entry("жакеты", ItemType.OUTERWEAR),
            Map.entry("блейзер", ItemType.OUTERWEAR), Map.entry("блейзеры", ItemType.OUTERWEAR),
            Map.entry("пуховик", ItemType.OUTERWEAR), Map.entry("пуховики", ItemType.OUTERWEAR),
            Map.entry("шуба", ItemType.OUTERWEAR), Map.entry("шубы", ItemType.OUTERWEAR),
            Map.entry("shoe", ItemType.SHOES),
            Map.entry("boot", ItemType.SHOES), Map.entry("boots", ItemType.SHOES),
            Map.entry("sneaker", ItemType.SHOES), Map.entry("sneakers", ItemType.SHOES),
            Map.entry("sandal", ItemType.SHOES), Map.entry("sandals", ItemType.SHOES),
            Map.entry("туфля", ItemType.SHOES), Map.entry("туфли", ItemType.SHOES),
            Map.entry("ботинок", ItemType.SHOES), Map.entry("ботинки", ItemType.SHOES),
            Map.entry("кроссовка", ItemType.SHOES), Map.entry("кроссовки", ItemType.SHOES),
            Map.entry("кроссовок", ItemType.SHOES),
            Map.entry("сапог", ItemType.SHOES), Map.entry("сапоги", ItemType.SHOES),
            Map.entry("trainers", ItemType.SHOES),
            Map.entry("heel", ItemType.SHOES), Map.entry("heels", ItemType.SHOES),
            Map.entry("loafer", ItemType.SHOES), Map.entry("loafers", ItemType.SHOES),
            Map.entry("лоферы", ItemType.SHOES), Map.entry("кеды", ItemType.SHOES),
            Map.entry("bag", ItemType.ACCESSORY), Map.entry("bags", ItemType.ACCESSORY),
            Map.entry("scarf", ItemType.ACCESSORY), Map.entry("scarves", ItemType.ACCESSORY),
            Map.entry("belt", ItemType.ACCESSORY), Map.entry("belts", ItemType.ACCESSORY),
            Map.entry("hat", ItemType.ACCESSORY), Map.entry("hats", ItemType.ACCESSORY),
            Map.entry("сумка", ItemType.ACCESSORY), Map.entry("сумки", ItemType.ACCESSORY),
            Map.entry("шарф", ItemType.ACCESSORY), Map.entry("шарфы", ItemType.ACCESSORY),
            Map.entry("ремень", ItemType.ACCESSORY), Map.entry("ремни", ItemType.ACCESSORY),
            Map.entry("шапка", ItemType.ACCESSORY), Map.entry("шапки", ItemType.ACCESSORY),
            Map.entry("tote", ItemType.ACCESSORY), Map.entry("totes", ItemType.ACCESSORY),
            Map.entry("clutch", ItemType.ACCESSORY), Map.entry("clutches", ItemType.ACCESSORY),
            Map.entry("cap", ItemType.ACCESSORY), Map.entry("caps", ItemType.ACCESSORY),
            Map.entry("beanie", ItemType.ACCESSORY), Map.entry("beanies", ItemType.ACCESSORY),
            Map.entry("glove", ItemType.ACCESSORY), Map.entry("gloves", ItemType.ACCESSORY),
            Map.entry("клатч", ItemType.ACCESSORY), Map.entry("клатчи", ItemType.ACCESSORY),
            Map.entry("кепка", ItemType.ACCESSORY), Map.entry("кепки", ItemType.ACCESSORY),
            Map.entry("перчатки", ItemType.ACCESSORY),
            // Colour
            Map.entry("черный", Colour.BLACK), Map.entry("черная", Colour.BLACK),
            Map.entry("черное", Colour.BLACK), Map.entry("черные", Colour.BLACK),
            Map.entry("белый", Colour.WHITE), Map.entry("белая", Colour.WHITE),
            Map.entry("белое", Colour.WHITE), Map.entry("белые", Colour.WHITE),
            Map.entry("серый", Colour.GREY), Map.entry("серая", Colour.GREY),
            Map.entry("серое", Colour.GREY), Map.entry("серые", Colour.GREY),
            Map.entry("темно-синий", Colour.NAVY), Map.entry("темно-синяя", Colour.NAVY),
            Map.entry("темно-синее", Colour.NAVY), Map.entry("темно-синие", Colour.NAVY),
            Map.entry("бежевый", Colour.BEIGE), Map.entry("бежевая", Colour.BEIGE),
            Map.entry("бежевое", Colour.BEIGE), Map.entry("бежевые", Colour.BEIGE),
            Map.entry("коричневый", Colour.BROWN), Map.entry("коричневая", Colour.BROWN),
            Map.entry("коричневое", Colour.BROWN), Map.entry("коричневые", Colour.BROWN),
            Map.entry("красный", Colour.RED), Map.entry("красная", Colour.RED),
            Map.entry("красное", Colour.RED), Map.entry("красные", Colour.RED),
            Map.entry("розовый", Colour.PINK), Map.entry("розовая", Colour.PINK),
            Map.entry("розовое", Colour.PINK), Map.entry("розовые", Colour.PINK),
            Map.entry("оранжевый", Colour.ORANGE), Map.entry("оранжевая", Colour.ORANGE),
            Map.entry("оранжевое", Colour.ORANGE), Map.entry("оранжевые", Colour.ORANGE),
            Map.entry("желтый", Colour.YELLOW), Map.entry("желтая", Colour.YELLOW),
            Map.entry("желтое", Colour.YELLOW), Map.entry("желтые", Colour.YELLOW),
            Map.entry("зеленый", Colour.GREEN), Map.entry("зеленая", Colour.GREEN),
            Map.entry("зеленое", Colour.GREEN), Map.entry("зеленые", Colour.GREEN),
            Map.entry("синий", Colour.BLUE), Map.entry("синяя", Colour.BLUE),
            Map.entry("синее", Colour.BLUE), Map.entry("синие", Colour.BLUE),
            Map.entry("фиолетовый", Colour.PURPLE), Map.entry("фиолетовая", Colour.PURPLE),
            Map.entry("фиолетовое", Colour.PURPLE), Map.entry("фиолетовые", Colour.PURPLE),
            // Pattern
            Map.entry("однотонный", Pattern.PLAIN), Map.entry("однотонная", Pattern.PLAIN),
            Map.entry("однотонное", Pattern.PLAIN), Map.entry("однотонные", Pattern.PLAIN),
            Map.entry("в полоску", Pattern.STRIPED),
            Map.entry("в клетку", Pattern.CHECKED),
            Map.entry("цветочный", Pattern.FLORAL), Map.entry("цветочная", Pattern.FLORAL),
            Map.entry("цветочное", Pattern.FLORAL), Map.entry("цветочные", Pattern.FLORAL),
            Map.entry("в горошек", Pattern.DOTTED),
            Map.entry("с принтом", Pattern.PRINTED),
            // Pattern: the nouns a model writes instead of the adjective of docs/cards.md (AUTO-20261208-6),
            // whole values only («полоски», «в цветочек» stay unknown, AUTO-20261203-1)
            Map.entry("stripes", Pattern.STRIPED), Map.entry("stripe", Pattern.STRIPED),
            Map.entry("solid", Pattern.PLAIN),
            Map.entry("plaid", Pattern.CHECKED), Map.entry("check", Pattern.CHECKED),
            Map.entry("checks", Pattern.CHECKED), Map.entry("checkered", Pattern.CHECKED),
            Map.entry("chequered", Pattern.CHECKED),
            Map.entry("polka dot", Pattern.DOTTED), Map.entry("polka dots", Pattern.DOTTED),
            Map.entry("dots", Pattern.DOTTED),
            Map.entry("print", Pattern.PRINTED), Map.entry("принт", Pattern.PRINTED),
            // Fabric
            Map.entry("хлопок", Fabric.COTTON),
            Map.entry("лен", Fabric.LINEN),
            Map.entry("шерсть", Fabric.WOOL),
            Map.entry("шелк", Fabric.SILK),
            Map.entry("деним", Fabric.DENIM),
            Map.entry("джинса", Fabric.DENIM), // the client's own word for DENIM (client/src/labels.ts)
            Map.entry("кожа", Fabric.LEATHER),
            Map.entry("трикотаж", Fabric.KNIT),
            Map.entry("синтетика", Fabric.SYNTHETIC),
            // fibres that are synthetic by definition (AUTO-20261206-11)
            Map.entry("полиэстер", Fabric.SYNTHETIC),
            Map.entry("акрил", Fabric.SYNTHETIC),
            Map.entry("нейлон", Fabric.SYNTHETIC),
            // Season
            Map.entry("зима", Season.WINTER),
            Map.entry("весна", Season.SPRING),
            Map.entry("лето", Season.SUMMER),
            Map.entry("осень", Season.AUTUMN),
            // Formality
            Map.entry("спортивный", Formality.SPORT), Map.entry("спортивная", Formality.SPORT),
            Map.entry("спортивное", Formality.SPORT), Map.entry("спортивные", Formality.SPORT),
            Map.entry("повседневный", Formality.CASUAL), Map.entry("повседневная", Formality.CASUAL),
            Map.entry("повседневное", Formality.CASUAL), Map.entry("повседневные", Formality.CASUAL),
            Map.entry("смарт-кэжуал", Formality.SMART_CASUAL),
            Map.entry("деловой", Formality.BUSINESS), Map.entry("деловая", Formality.BUSINESS),
            Map.entry("деловое", Formality.BUSINESS), Map.entry("деловые", Formality.BUSINESS),
            Map.entry("официальный", Formality.FORMAL), Map.entry("официальная", Formality.FORMAL),
            Map.entry("официальное", Formality.FORMAL), Map.entry("официальные", Formality.FORMAL),
            // the client's own word for FORMAL (client/src/labels.ts), in every form
            Map.entry("торжественный", Formality.FORMAL), Map.entry("торжественная", Formality.FORMAL),
            Map.entry("торжественное", Formality.FORMAL), Map.entry("торжественные", Formality.FORMAL));

    /**
     * Garment words that may name one item or two (a top and a bottom): never read, so {@code type} stays unknown
     * and the parser reports the raw value as a doubt ({@code docs/cards.md}, «Garment words»).
     */
    static final Set<String> AMBIGUOUS = Set.of(
            "jumpsuit", "jumpsuits", "overalls", "set", "sets", "комбинезон", "комбинезоны", "костюм", "костюмы");

    /**
     * Russian keys of the card format (AUTO-20261206-10, DECISIONS.md): each to the English key it is collected under,
     * so {@code цвет: белый} and {@code colour: black} conflict. Not taken: «стиль» (style or formality?), «имя».
     */
    private static final Map<String, String> KEYS = Map.ofEntries(
            Map.entry("тип", "type"),
            Map.entry("цвет", "colour"),
            Map.entry("узор", "pattern"), Map.entry("рисунок", "pattern"),
            Map.entry("ткань", "fabric"), Map.entry("материал", "fabric"),
            Map.entry("сезон", "seasons"), Map.entry("сезоны", "seasons"),
            Map.entry("формальность", "formality"),
            Map.entry("название", "name"));

    /**
     * Russian phrases that name a set of seasons as the whole {@code seasons} value (AUTO-20261206-9, DECISIONS.md):
     * a separate table, since one word of {@link #WORDS} names one constant and these name several.
     */
    private static final Map<String, Set<Season>> SEASON_PHRASES = Map.ofEntries(
            Map.entry("круглый год", EnumSet.allOf(Season.class)),
            Map.entry("все сезоны", EnumSet.allOf(Season.class)),
            Map.entry("всесезонный", EnumSet.allOf(Season.class)),
            Map.entry("всесезонная", EnumSet.allOf(Season.class)),
            Map.entry("всесезонное", EnumSet.allOf(Season.class)),
            Map.entry("всесезонные", EnumSet.allOf(Season.class)),
            Map.entry("демисезонный", EnumSet.of(Season.SPRING, Season.AUTUMN)),
            Map.entry("демисезонная", EnumSet.of(Season.SPRING, Season.AUTUMN)),
            Map.entry("демисезонное", EnumSet.of(Season.SPRING, Season.AUTUMN)),
            Map.entry("демисезонные", EnumSet.of(Season.SPRING, Season.AUTUMN)));

    private RussianWords() {
    }

    /** The English card key the Russian key names, if the table has exactly this word (normalised like a value). */
    static Optional<String> key(String word) {
        return Optional.ofNullable(KEYS.get(normalised(word)));
    }

    private static String normalised(String word) {
        return word.strip().toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    /** The constant of {@code type} the word names, if the table has exactly this word for that enum. */
    static <E extends Enum<E>> Optional<E> lookup(Class<E> type, String word) {
        String key = normalised(word);
        if (AMBIGUOUS.contains(key)) {
            return Optional.empty();
        }
        Enum<?> found = WORDS.get(key);
        return type.isInstance(found) ? Optional.of(type.cast(found)) : Optional.empty();
    }

    /** The seasons the whole value names, if the phrase table has exactly this value (normalised as in {@link #lookup}). */
    static Optional<Set<Season>> seasonPhrase(String value) {
        Set<Season> found = SEASON_PHRASES.get(value.strip().toLowerCase(Locale.ROOT).replace('ё', 'е'));
        return found == null ? Optional.empty() : Optional.of(EnumSet.copyOf(found));
    }
}

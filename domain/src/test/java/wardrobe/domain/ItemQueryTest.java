package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.QueryItems.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ItemQueryTest {

    private static final List<Item> ITEMS = QueryItems.all();

    private static ItemQuery types(ItemType... values) {
        return new ItemQuery(Set.of(values), Set.of(), Set.of(), Set.of(), null);
    }

    private static ItemQuery colours(Colour... values) {
        return new ItemQuery(Set.of(), Set.of(values), Set.of(), Set.of(), null);
    }

    private static ItemQuery seasons(Season... values) {
        return new ItemQuery(Set.of(), Set.of(), Set.of(values), Set.of(), null);
    }

    private static ItemQuery statuses(ItemStatus... values) {
        return new ItemQuery(Set.of(), Set.of(), Set.of(), Set.of(values), null);
    }

    private static ItemQuery text(String value) {
        return new ItemQuery(Set.of(), Set.of(), Set.of(), Set.of(), value);
    }

    @Test
    void allKeepsEveryItemInOrder() {
        List<Item> result = ItemQuery.all().filter(ITEMS);
        assertEquals(ITEMS, result);
        assertNotSame(ITEMS, result);
    }

    @Test
    void nullSetsMeanNoFilter() {
        assertEquals(ITEMS, new ItemQuery(null, null, null, null, null).filter(ITEMS));
    }

    @Test
    void typeAlone() {
        assertEquals(List.of(NAVY_TROUSERS, BLUE_JEANS), types(ItemType.BOTTOM).filter(ITEMS));
    }

    @Test
    void valuesWithinOneFieldAreAlternatives() {
        assertEquals(List.of(STRIPED_TSHIRT, WHITE_SHIRT, RED_DRESS, GREEN_SWEATER),
                types(ItemType.TOP, ItemType.DRESS).filter(ITEMS));
    }

    @Test
    void colourAlone() {
        assertEquals(List.of(RED_DRESS, SILK_SCARF), colours(Colour.RED).filter(ITEMS));
    }

    @Test
    void seasonAlone() {
        assertEquals(List.of(STRIPED_TSHIRT, WHITE_SHIRT, RED_DRESS), seasons(Season.SUMMER).filter(ITEMS));
    }

    @Test
    void seasonsMatchOnAnyOverlap() {
        // the coat is winter-and-spring: «winter» alone finds it, and so does {winter, summer}
        assertTrue(seasons(Season.WINTER).matches(WINTER_COAT));
        assertTrue(seasons(Season.WINTER, Season.SUMMER).matches(WINTER_COAT));
        assertFalse(seasons(Season.SUMMER, Season.AUTUMN).matches(WINTER_COAT));
        assertEquals(List.of(NAVY_TROUSERS, WINTER_COAT, BLACK_BOOTS, GREEN_SWEATER),
                seasons(Season.WINTER).filter(ITEMS));
    }

    @Test
    void statusAlone() {
        assertEquals(List.of(WHITE_SHIRT), statuses(ItemStatus.IN_WASH).filter(ITEMS));
        assertEquals(List.of(WINTER_COAT, BLUE_JEANS),
                statuses(ItemStatus.IN_REPAIR, ItemStatus.ON_TRIP).filter(ITEMS));
    }

    @Test
    void textAlone() {
        assertEquals(List.of(RED_DRESS), text("платье").filter(ITEMS));
    }

    @Test
    void typeAndColourTogetherMustBothHold() {
        ItemQuery query = new ItemQuery(Set.of(ItemType.TOP), Set.of(Colour.WHITE), Set.of(), Set.of(), null);
        assertEquals(List.of(STRIPED_TSHIRT, WHITE_SHIRT), query.filter(ITEMS));
        ItemQuery none = new ItemQuery(Set.of(ItemType.TOP), Set.of(Colour.RED), Set.of(), Set.of(), null);
        assertEquals(List.of(), none.filter(ITEMS));
    }

    @Test
    void everyFieldTogether() {
        ItemQuery query = new ItemQuery(Set.of(ItemType.TOP), Set.of(Colour.WHITE), Set.of(Season.SPRING),
                Set.of(ItemStatus.IN_WASH), "рубашка");
        assertEquals(List.of(WHITE_SHIRT), query.filter(ITEMS));
    }

    @Test
    void yoIsReadAsYeAndWordsInAnyCase() {
        assertEquals(List.of(NAVY_TROUSERS), text("темно синие").filter(ITEMS));
        assertEquals(List.of(NAVY_TROUSERS), text("ТЁМНО-СИНИЕ").filter(ITEMS));
        assertEquals(List.of(BLACK_BOOTS), text("черные").filter(ITEMS));
    }

    @Test
    void englishTextIsCaseInsensitiveSubstring() {
        assertEquals(List.of(STRIPED_TSHIRT), text("SHIRT").filter(ITEMS));
    }

    @Test
    void everyWordMustBeFound() {
        assertEquals(List.of(STRIPED_TSHIRT), text("  striped   shirt ").filter(ITEMS));
        assertEquals(List.of(), text("striped jeans").filter(ITEMS));
    }

    @Test
    void noTransliterationOrTranslation() {
        assertEquals(List.of(WHITE_SHIRT), text("рубашка").filter(ITEMS));
        assertEquals(List.of(), text("rubashka").filter(ITEMS));
    }

    @Test
    void blankTextDoesNotFilter() {
        assertEquals(ITEMS, text("").filter(ITEMS));
        assertEquals(ITEMS, text("   ").filter(ITEMS));
        assertEquals(ITEMS, text(null).filter(ITEMS));
    }

    @Test
    void noBreakAndOtherUnicodeSpacesSeparateWords() {
        assertEquals(List.of(STRIPED_TSHIRT), text("striped\u00A0shirt").filter(ITEMS));
        assertEquals(List.of(STRIPED_TSHIRT), text("striped\u2003shirt").filter(ITEMS));
        assertEquals(List.of(NAVY_TROUSERS), text("\u00A0тёмно\u00A0синие\u202F").filter(ITEMS));
    }

    @Test
    void textOfOnlyUnicodeSpacesDoesNotFilter() {
        assertEquals(ITEMS, text("\u00A0").filter(ITEMS));
        assertEquals(ITEMS, text("\u2003 \u00A0\t").filter(ITEMS));
    }

    @Test
    void inputListIsNotChanged() {
        List<Item> input = new ArrayList<>(ITEMS);
        List<Item> result = colours(Colour.RED).filter(input);
        assertEquals(ITEMS, input);
        assertNotSame(input, result);
    }

    @Test
    void setsAreCopied() {
        Set<ItemType> types = new HashSet<>(Set.of(ItemType.TOP));
        ItemQuery query = new ItemQuery(types, EnumSet.noneOf(Colour.class), Set.of(), Set.of(), null);
        types.add(ItemType.SHOES);
        assertEquals(Set.of(ItemType.TOP), query.types());
        assertThrows(UnsupportedOperationException.class, () -> query.types().add(ItemType.DRESS));
    }
}

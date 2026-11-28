package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

class DiversifyTest {
    private static final Function<List<Item>, List<Item>> IDENTITY = c -> c;

    private static Item item(String id, ItemType type) {
        return new Item(new ItemId(id), "test " + id, type, Colour.BLACK, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
    }

    private static final Item SHIRT = item("shirt", ItemType.TOP);
    private static final Item BLOUSE = item("blouse", ItemType.TOP);
    private static final Item DRESS = item("dress", ItemType.DRESS);
    private static final Item SKIRT = item("skirt", ItemType.BOTTOM);
    private static final Item JEANS = item("jeans", ItemType.BOTTOM);
    private static final Item TROUSERS = item("trousers", ItemType.BOTTOM);
    private static final Item SHORTS = item("shorts", ItemType.BOTTOM);
    private static final Item CHINOS = item("chinos", ItemType.BOTTOM);
    private static final Item SHOES = item("shoes", ItemType.SHOES);
    private static final Item BOOTS = item("boots", ItemType.SHOES);

    @Test
    void sameTopIsTakenAtMostTwiceThenTheSkippedFillUpToLimit() {
        List<Item> a = List.of(SHIRT, JEANS);
        List<Item> b = List.of(SHIRT, TROUSERS);
        List<Item> c = List.of(SHIRT, SHORTS);
        List<Item> d = List.of(SHIRT, CHINOS);
        List<Item> e = List.of(SHIRT, SKIRT);
        List<List<Item>> ordered = List.of(a, b, c, d, e);

        assertEquals(List.of(a, b, c), Diversify.pick(ordered, IDENTITY, 3, 2));
    }

    @Test
    void anotherMainPieceMovesAheadOfTheThirdWithTheSameTop() {
        List<Item> a = List.of(SHIRT, JEANS);
        List<Item> b = List.of(SHIRT, TROUSERS);
        List<Item> c = List.of(SHIRT, SHORTS);
        List<Item> d = List.of(BLOUSE, JEANS);
        List<List<Item>> ordered = List.of(a, b, c, d);

        assertEquals(List.of(a, b, d), Diversify.pick(ordered, IDENTITY, 3, 2));
        assertEquals(List.of(a, b, d, c), Diversify.pick(ordered, IDENTITY, 4, 2));
    }

    @Test
    void aDressCountsAsMainBeforeATop() {
        // A candidate with both a top and a dress has the dress as its main piece, whatever their order.
        List<Item> a = List.of(SHIRT, DRESS);
        List<Item> b = List.of(SHIRT, DRESS, SHOES);
        List<Item> c = List.of(SHIRT, JEANS);
        List<Item> d = List.of(SHIRT, DRESS, BOOTS);
        List<List<Item>> ordered = List.of(a, b, c, d);

        // Main pieces: dress, dress, shirt, dress → maxPerMain 1 takes a and c first.
        assertEquals(List.of(a, c), Diversify.pick(ordered, IDENTITY, 2, 1));
        assertEquals(List.of(a, c, b, d), Diversify.pick(ordered, IDENTITY, 4, 1));
    }

    @Test
    void candidatesWithoutAMainPieceAreNeverLimited() {
        List<Item> a = List.of(JEANS, SHOES);
        List<Item> b = List.of(JEANS, BOOTS);
        List<Item> c = List.of(SKIRT, SHOES);
        List<Item> d = List.of();
        List<List<Item>> ordered = List.of(a, b, c, d);

        assertEquals(ordered, Diversify.pick(ordered, IDENTITY, 4, 1));
    }

    @Test
    void limitZeroGivesNothing() {
        assertEquals(List.of(), Diversify.pick(List.of(List.of(SHIRT, JEANS)), IDENTITY, 0, 2));
    }

    @Test
    void limitLargerThanTheInputGivesEveryCandidateDiversifiedFirst() {
        List<Item> a = List.of(SHIRT, JEANS);
        List<Item> b = List.of(SHIRT, TROUSERS);
        List<Item> c = List.of(SHIRT, SHORTS);
        List<Item> d = List.of(BLOUSE, JEANS);
        List<List<Item>> ordered = List.of(a, b, c, d);

        assertEquals(List.of(a, b, d, c), Diversify.pick(ordered, IDENTITY, 10, 2));
        assertEquals(List.of(), Diversify.pick(List.<List<Item>>of(), IDENTITY, 10, 2));
    }

    @Test
    void neverFewerThanLimitWhenThereAreEnoughCandidates() {
        List<List<Item>> ordered = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            ordered.add(List.of(i % 3 == 0 ? BLOUSE : SHIRT, item("bottom-" + i, ItemType.BOTTOM)));
        }
        for (int limit = 0; limit <= ordered.size(); limit++) {
            for (int max = 1; max <= 4; max++) {
                List<List<Item>> picked = Diversify.pick(ordered, IDENTITY, limit, max);
                assertEquals(limit, picked.size(), "limit " + limit + ", maxPerMain " + max);
                assertEquals(limit, picked.stream().distinct().count(), "no duplicates");
            }
        }
    }

    @Test
    void worksForAnyCandidateType() {
        record Ranked(String name, List<Item> items) {
        }
        Ranked a = new Ranked("a", List.of(SHIRT, JEANS));
        Ranked b = new Ranked("b", List.of(SHIRT, SKIRT));
        Ranked c = new Ranked("c", List.of(BLOUSE, SKIRT));

        assertEquals(List.of(a, c), Diversify.pick(List.of(a, b, c), Ranked::items, 2, 1));
    }

    @Test
    void inputIsNotChangedAndSameInputGivesSameOutput() {
        List<List<Item>> ordered = new ArrayList<>(List.of(
                List.of(SHIRT, JEANS), List.of(SHIRT, SKIRT), List.of(SHIRT, SHORTS), List.of(BLOUSE, JEANS)));
        List<List<Item>> copy = List.copyOf(ordered);

        List<List<Item>> first = Diversify.pick(ordered, IDENTITY, 3, 1);
        List<List<Item>> second = Diversify.pick(ordered, IDENTITY, 3, 1);

        assertEquals(copy, ordered);
        assertEquals(first, second);
    }

    @Test
    void badArgumentsAreRejected() {
        List<List<Item>> ordered = List.of(List.of(SHIRT));
        assertThrows(IllegalArgumentException.class, () -> Diversify.pick(ordered, IDENTITY, -1, 2));
        assertThrows(IllegalArgumentException.class, () -> Diversify.pick(ordered, IDENTITY, 3, 0));
    }
}

package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.suggest.GeneratorItems.YES;
import static wardrobe.domain.suggest.GeneratorItems.id;
import static wardrobe.domain.suggest.GeneratorItems.ids;
import static wardrobe.domain.suggest.GeneratorItems.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.Combination;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.OutfitCheck;

class OutfitGeneratorTest {

    // Catalogue order is deliberately not type order.
    private static final Item A1 = item("a1", ItemType.ACCESSORY, Colour.YELLOW);
    private static final Item S1 = item("s1", ItemType.SHOES, Colour.BLACK);
    private static final Item B2 = item("b2", ItemType.BOTTOM, Colour.GREEN);
    private static final Item T1 = item("t1", ItemType.TOP, Colour.WHITE);
    private static final Item D1 = item("d1", ItemType.DRESS, Colour.PINK);
    private static final Item T2 = item("t2", ItemType.TOP, Colour.RED);
    private static final Item B1 = item("b1", ItemType.BOTTOM, Colour.BLUE);
    private static final List<Item> SEVEN = List.of(A1, S1, B2, T1, D1, T2, B1);

    private static final OutfitGenerator STANDARD = new OutfitGenerator(Combination.standard());
    private static final OutfitGenerator ANYTHING = new OutfitGenerator(YES);

    private static GenerateRequest plain(int limit) {
        return new GenerateRequest(limit, Optional.empty(), false);
    }

    private static GenerateRequest around(String anchor) {
        return new GenerateRequest(1000, Optional.of(id(anchor)), false);
    }

    @Test
    void sevenItemCatalogueGivesExactlyTheseOutfitsInThisOrder() {
        // t2 (red) goes with neither bottom; green and pink do not go with the yellow accessory.
        assertEquals(List.of("t1+b2+s1", "t1+b1+s1", "t1+b1+s1+a1", "d1+s1"),
                ids(STANDARD.generate(SEVEN, plain(1000))));
    }

    @Test
    void everyOutfitPassesOutfitCheck() {
        Combination standard = Combination.standard();
        for (Outfit outfit : STANDARD.generate(SEVEN, plain(1000))) {
            assertEquals(List.of(), OutfitCheck.check(outfit, standard), outfit.toString());
        }
    }

    @Test
    void sameInputGivesSameOutfitsAndTheInputIsNotChanged() {
        List<Item> input = new ArrayList<>(SEVEN);
        List<Outfit> first = STANDARD.generate(input, plain(1000));
        List<Outfit> second = STANDARD.generate(input, plain(1000));
        assertEquals(first, second);
        assertEquals(SEVEN, input);
    }

    @Test
    void everyShapeIsWalkedInTheFixedOrderWhenEverythingGoes() {
        Item o1 = item("o1", ItemType.OUTERWEAR, Colour.GREY);
        Item s2 = item("s2", ItemType.SHOES, Colour.BROWN);
        List<Item> items = List.of(T1, B1, D1, S1, s2, o1, A1);
        List<String> got = ids(ANYTHING.generate(items, plain(1000)));
        // bodies (t1+b1, d1) × shoes (s1, s2) × outerwear (none, o1) × accessory (none, a1)
        assertEquals(List.of(
                "t1+b1+s1", "t1+b1+s1+a1", "t1+b1+o1+s1", "t1+b1+o1+s1+a1",
                "t1+b1+s2", "t1+b1+s2+a1", "t1+b1+o1+s2", "t1+b1+o1+s2+a1",
                "d1+s1", "d1+s1+a1", "d1+o1+s1", "d1+o1+s1+a1",
                "d1+s2", "d1+s2+a1", "d1+o1+s2", "d1+o1+s2+a1"), got);
    }

    @Test
    void limitIsKeptAndGivesTheFirstOutfits() {
        List<String> all = ids(STANDARD.generate(SEVEN, plain(1000)));
        assertEquals(all.subList(0, 2), ids(STANDARD.generate(SEVEN, plain(2))));
        assertEquals(all.subList(0, 1), ids(STANDARD.generate(SEVEN, plain(1))));
    }

    @Test
    void limitOutsideOneToAThousandIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> plain(0));
        assertThrows(IllegalArgumentException.class, () -> plain(1001));
        assertEquals(1000, plain(1000).limit());
    }

    @Test
    void itemsThatAreNotCleanNeverAppear() {
        List<Item> items = new ArrayList<>(SEVEN);
        items.set(items.indexOf(T1), T1.withStatus(ItemStatus.IN_WASH));
        items.set(items.indexOf(A1), A1.withStatus(ItemStatus.ON_TRIP));
        List<Outfit> outfits = ANYTHING.generate(items, plain(1000));
        assertTrue(!outfits.isEmpty());
        for (Outfit outfit : outfits) {
            for (Item item : outfit.items()) {
                assertTrue(item.availableForOutfit(), item.id() + " in " + outfit);
                assertTrue(items.contains(item), item.id() + " is not from the input");
            }
        }
        Set<String> seen = outfits.stream().flatMap(o -> o.items().stream())
                .map(i -> i.id().value()).collect(Collectors.toSet());
        assertTrue(!seen.contains("t1") && !seen.contains("a1"), seen.toString());
    }

    @Test
    void outerwearRequiredDropsTheOutfitsWithoutIt() {
        Item o1 = item("o1", ItemType.OUTERWEAR, Colour.GREY);
        List<Item> items = List.of(T1, B1, S1, o1);
        assertEquals(List.of("t1+b1+s1", "t1+b1+o1+s1"), ids(ANYTHING.generate(items, plain(1000))));
        assertEquals(List.of("t1+b1+o1+s1"),
                ids(ANYTHING.generate(items, new GenerateRequest(1000, Optional.empty(), true))));
        assertEquals(List.of(),
                ids(ANYTHING.generate(List.of(T1, B1, S1), new GenerateRequest(1000, Optional.empty(), true))));
    }

    private static final Item O1 = item("o1", ItemType.OUTERWEAR, Colour.GREY);
    private static final Item S2 = item("s2", ItemType.SHOES, Colour.BROWN);
    private static final Item A2 = item("a2", ItemType.ACCESSORY, Colour.BEIGE);
    private static final List<Item> WIDE = List.of(T1, T2, B1, B2, D1, S1, S2, O1, A1, A2);

    @Test
    void topAnchorPairsThatTopWithEachBottomAndNoDress() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("t1"));
        assertEquals(2 * 2 * 2 * 3, outfits.size());
        for (Outfit o : outfits) {
            assertEquals(T1, o.items().get(0));
            assertEquals(ItemType.BOTTOM, o.items().get(1).type());
        }
        assertEquals("t1+b1+s1", ids(outfits).get(0));
        assertEquals("t1+b2+s1", ids(outfits).get(12));
    }

    @Test
    void bottomAnchorPairsEachTopWithThatBottom() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("b2"));
        assertEquals(2 * 2 * 2 * 3, outfits.size());
        for (Outfit o : outfits) {
            assertEquals(ItemType.TOP, o.items().get(0).type());
            assertEquals(B2, o.items().get(1));
        }
        assertEquals("t1+b2+s1", ids(outfits).get(0));
        assertEquals("t2+b2+s1", ids(outfits).get(12));
    }

    @Test
    void dressAnchorUsesOnlyThatDress() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("d1"));
        assertEquals(2 * 2 * 3, outfits.size());
        outfits.forEach(o -> assertEquals(D1, o.items().get(0)));
    }

    @Test
    void shoesAnchorUsesOnlyThoseShoes() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("s2"));
        assertEquals(5 * 2 * 3, outfits.size());
        outfits.forEach(o -> assertTrue(o.items().contains(S2) && !o.items().contains(S1), o.toString()));
    }

    @Test
    void outerwearAnchorIsAlwaysWorn() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("o1"));
        assertEquals(5 * 2 * 3, outfits.size());
        outfits.forEach(o -> assertTrue(o.items().contains(O1), o.toString()));
    }

    @Test
    void accessoryAnchorIsAlwaysWorn() {
        List<Outfit> outfits = ANYTHING.generate(WIDE, around("a2"));
        assertEquals(5 * 2 * 2, outfits.size());
        outfits.forEach(o -> assertTrue(o.items().contains(A2) && !o.items().contains(A1), o.toString()));
    }

    @Test
    void anchorStillObeysTheRules() {
        // red t2 goes with no bottom in the seven-item catalogue
        assertEquals(List.of(), STANDARD.generate(SEVEN, around("t2")));
        assertEquals(List.of("t1+b1+s1+a1"), ids(STANDARD.generate(SEVEN, around("a1"))));
    }

    @Test
    void anchorThatIsNotCleanIsRefusedNamingItsStatus() {
        List<Item> items = List.of(T1.withStatus(ItemStatus.IN_REPAIR), B1, S1);
        ItemNotClean e = assertThrows(ItemNotClean.class, () -> ANYTHING.generate(items, around("t1")));
        assertEquals(id("t1"), e.id());
        assertEquals(ItemStatus.IN_REPAIR, e.status());
        assertTrue(e.getMessage().contains("t1") && e.getMessage().contains("IN_REPAIR"), e.getMessage());
    }

    @Test
    void anchorThatIsNotAmongTheItemsIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ANYTHING.generate(SEVEN, around("nowhere")));
    }

    @Test
    void nothingGoesGivesAnEmptyAnswer() {
        assertEquals(List.of(), ANYTHING.generate(List.of(), plain(10)));
        assertEquals(List.of(), ANYTHING.generate(List.of(T1, B1, D1), plain(10)));          // no shoes
        assertEquals(List.of(), ANYTHING.generate(List.of(T1, S1, A1), plain(10)));          // a top, no bottom
        assertEquals(List.of(), STANDARD.generate(List.of(T2, B1, S1), plain(10)));          // red and blue clash
    }
}

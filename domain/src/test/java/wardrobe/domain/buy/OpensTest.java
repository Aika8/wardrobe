package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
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
import wardrobe.domain.match.Combination;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.match.Verdict;

class OpensTest {

    private static final Set<Season> SUMMER_SPRING = EnumSet.of(Season.SUMMER, Season.SPRING);

    private static Candidate candidate(ItemType type, Colour colour, Formality formality) {
        return new Candidate(Optional.of("idea"), type, colour, Pattern.PLAIN, Fabric.COTTON, SUMMER_SPRING,
                formality);
    }

    private static Item item(String id, ItemType type, Colour colour, Formality formality, Set<Season> seasons,
                             ItemStatus status) {
        return new Item(new ItemId(id), "owned " + id, type, colour, Pattern.PLAIN, Fabric.COTTON, seasons,
                formality, status);
    }

    private static Item item(String id, ItemType type, Colour colour, Formality formality) {
        return item(id, type, colour, formality, SUMMER_SPRING, ItemStatus.CLEAN);
    }

    private static Item item(String id, ItemType type) {
        return item(id, type, Colour.BLACK, Formality.CASUAL);
    }

    private static Item dirty(String id, ItemType type) {
        return item(id, type, Colour.BLACK, Formality.CASUAL, SUMMER_SPRING, ItemStatus.IN_WASH);
    }

    /** Goes unless both items are in {@code clash} (by id). */
    private static CombinationRule stub(String... clash) {
        Set<ItemId> ids = new java.util.HashSet<>();
        for (String id : clash) {
            ids.add(new ItemId(id));
        }
        return (a, b) -> !a.id().equals(b.id()) && ids.contains(a.id()) && ids.contains(b.id())
                ? Verdict.no("clash")
                : Verdict.yes("ok");
    }

    private static final String CAND = Candidate.ID.value();

    private static List<Item> ids(List<Opens.Pair> pairs) {
        return pairs.stream().map(Opens.Pair::item).toList();
    }

    /*
     * Hand-checked wardrobe for Combination.standard(). Candidate: a plain red casual TOP, summer + spring.
     * Every owned item is plain, summer + spring, casual, clean, unless said otherwise.
     *
     *   b1 BOTTOM black            pair (black is neutral)
     *   b2 BOTTOM green            no: red and green are not friends
     *   b3 BOTTOM pink, summer     pair (red and pink are friends)
     *   b4 BOTTOM navy, FORMAL     no: casual to formal is 3 steps
     *   b5 BOTTOM beige, IN_WASH   not clean: takes no part
     *   s1 SHOES white             pair
     *   s2 SHOES brown, SMART_CASUAL, spring   pair (one step; shares spring)
     *   s3 SHOES green             no: red and green
     *   t1 TOP white               no: two tops
     *   d1 DRESS black             no: a dress with a top
     *   o1 OUTERWEAR grey          pair
     *   a1 ACCESSORY yellow        no: red and yellow are not friends
     *   a2 ACCESSORY black, WINTER no: no shared season
     *   s4 SHOES black             pair
     *
     * Pairs, catalogue order: b1, b3, s1, s2, o1, s4.
     * Outfits {cand, bottom, shoes}: bottoms that go with cand {b1, b3}, shoes {s1, s2, s4}:
     *   b1+s1 yes, b1+s2 yes, b1+s4 yes, b3+s1 yes, b3+s2 NO (summer vs spring), b3+s4 yes → 5.
     * First three, nested loops: (b1,s1), (b1,s2), (b1,s4).
     */
    @Test
    void handCheckedWardrobeWithTheStandardRule() {
        Candidate red = candidate(ItemType.TOP, Colour.RED, Formality.CASUAL);
        Item b1 = item("b1", ItemType.BOTTOM, Colour.BLACK, Formality.CASUAL);
        Item b2 = item("b2", ItemType.BOTTOM, Colour.GREEN, Formality.CASUAL);
        Item b3 = item("b3", ItemType.BOTTOM, Colour.PINK, Formality.CASUAL, EnumSet.of(Season.SUMMER),
                ItemStatus.CLEAN);
        Item b4 = item("b4", ItemType.BOTTOM, Colour.NAVY, Formality.FORMAL);
        Item b5 = item("b5", ItemType.BOTTOM, Colour.BEIGE, Formality.CASUAL, SUMMER_SPRING, ItemStatus.IN_WASH);
        Item s1 = item("s1", ItemType.SHOES, Colour.WHITE, Formality.CASUAL);
        Item s2 = item("s2", ItemType.SHOES, Colour.BROWN, Formality.SMART_CASUAL, EnumSet.of(Season.SPRING),
                ItemStatus.CLEAN);
        Item s3 = item("s3", ItemType.SHOES, Colour.GREEN, Formality.CASUAL);
        Item t1 = item("t1", ItemType.TOP, Colour.WHITE, Formality.CASUAL);
        Item d1 = item("d1", ItemType.DRESS, Colour.BLACK, Formality.CASUAL);
        Item o1 = item("o1", ItemType.OUTERWEAR, Colour.GREY, Formality.CASUAL);
        Item a1 = item("a1", ItemType.ACCESSORY, Colour.YELLOW, Formality.CASUAL);
        Item a2 = item("a2", ItemType.ACCESSORY, Colour.BLACK, Formality.CASUAL, EnumSet.of(Season.WINTER),
                ItemStatus.CLEAN);
        Item s4 = item("s4", ItemType.SHOES, Colour.BLACK, Formality.CASUAL);
        Combination rule = Combination.standard();

        Opens opens = Opens.with(red, List.of(b1, b2, b3, b4, b5, s1, s2, s3, t1, d1, o1, a1, a2, s4), rule);

        assertEquals(List.of(b1, b3, s1, s2, o1, s4), ids(opens.pairs()));
        assertEquals("goes: formality, colour, pattern, season", opens.pairs().get(0).reason());
        assertEquals(rule.judge(red.asItem(), b3).reason(), opens.pairs().get(1).reason());
        assertEquals(OptionalInt.of(5), opens.outfits());
        Item cand = red.asItem();
        assertEquals(List.of(List.of(cand, b1, s1), List.of(cand, b1, s2), List.of(cand, b1, s4)),
                opens.outfitExamples());
    }

    /*
     * Shoes candidate with a stub rule; clash set {cand, b2, d2}.
     * Tops t1, t2 (t3 in the wash); bottoms b1, b2; dresses d1, d2; another pair of shoes s1; accessory a1.
     * Pairs: t1, t2, b1, d1, a1 (not b2/d2: clash; not s1: two shoes; not t3: not clean).
     * {TOP, BOTTOM, cand}: tops {t1, t2} x bottoms {b1} = 2 (b2 clashes with cand). {DRESS, cand}: d1 = 1. Total 3.
     * Three-piece outfits come first, then dresses.
     */
    @Test
    void shoesTakePartInBothBasicOutfits() {
        Candidate shoes = candidate(ItemType.SHOES, Colour.BLACK, Formality.CASUAL);
        Item t1 = item("t1", ItemType.TOP);
        Item b1 = item("b1", ItemType.BOTTOM);
        Item d1 = item("d1", ItemType.DRESS);
        Item t2 = item("t2", ItemType.TOP);
        Item b2 = item("b2", ItemType.BOTTOM);
        Item d2 = item("d2", ItemType.DRESS);
        Item t3 = dirty("t3", ItemType.TOP);
        Item s1 = item("s1", ItemType.SHOES);
        Item a1 = item("a1", ItemType.ACCESSORY);

        Opens opens = Opens.with(shoes, List.of(t1, b1, d1, t2, b2, d2, t3, s1, a1), stub(CAND, "b2", "d2"));

        assertEquals(List.of(t1, b1, d1, t2, a1), ids(opens.pairs()));
        assertTrue(opens.pairs().stream().allMatch(p -> p.reason().equals("ok")));
        assertEquals(OptionalInt.of(3), opens.outfits());
        Item cand = shoes.asItem();
        assertEquals(List.of(List.of(t1, b1, cand), List.of(t2, b1, cand), List.of(d1, cand)),
                opens.outfitExamples());
    }

    @Test
    void anOutfitCountsOnlyWhenEveryPairInItGoes() {
        // Both b1 and s1 go with the candidate, but not with each other.
        Candidate top = candidate(ItemType.TOP, Colour.BLACK, Formality.CASUAL);
        Item b1 = item("b1", ItemType.BOTTOM);
        Item s1 = item("s1", ItemType.SHOES);
        Item s2 = item("s2", ItemType.SHOES);

        Opens opens = Opens.with(top, List.of(b1, s1, s2), stub("b1", "s1"));

        assertEquals(List.of(b1, s1, s2), ids(opens.pairs()));
        assertEquals(OptionalInt.of(1), opens.outfits());
        assertEquals(List.of(List.of(top.asItem(), b1, s2)), opens.outfitExamples());
    }

    @Test
    void aDressNeedsOnlyShoes() {
        Candidate dress = candidate(ItemType.DRESS, Colour.BLACK, Formality.CASUAL);
        Item t1 = item("t1", ItemType.TOP);
        Item s1 = item("s1", ItemType.SHOES);
        Item s2 = item("s2", ItemType.SHOES);
        Item s3 = dirty("s3", ItemType.SHOES);

        Opens opens = Opens.with(dress, List.of(t1, s1, s2, s3), stub());

        assertEquals(List.of(s1, s2), ids(opens.pairs()));
        assertEquals(OptionalInt.of(2), opens.outfits());
        assertEquals(List.of(List.of(dress.asItem(), s1), List.of(dress.asItem(), s2)), opens.outfitExamples());
    }

    @Test
    void outerwearAndAccessoriesHavePairsButNoOutfitCount() {
        Item t1 = item("t1", ItemType.TOP);
        Item s1 = item("s1", ItemType.SHOES);
        Item o1 = item("o1", ItemType.OUTERWEAR);
        for (ItemType type : List.of(ItemType.OUTERWEAR, ItemType.ACCESSORY)) {
            Opens opens = Opens.with(candidate(type, Colour.BLACK, Formality.CASUAL), List.of(t1, s1, o1), stub());

            List<Item> expected = type == ItemType.OUTERWEAR ? List.of(t1, s1) : List.of(t1, s1, o1);
            assertEquals(expected, ids(opens.pairs()), type.name());
            assertEquals(OptionalInt.empty(), opens.outfits(), type.name());
            assertTrue(opens.outfitExamples().isEmpty(), type.name());
        }
    }

    @Test
    void noMatchingItemsMeansZeroOutfitsNotEmpty() {
        Opens opens = Opens.with(candidate(ItemType.BOTTOM, Colour.BLACK, Formality.CASUAL),
                List.of(item("t1", ItemType.TOP)), stub());

        assertEquals(OptionalInt.of(0), opens.outfits());
        assertTrue(opens.outfitExamples().isEmpty());
    }

    @Test
    void theCountIsExactPastAThousand() {
        // 40 bottoms x 40 shoes = 1600 outfits for a top, more than OutfitGenerator's cap.
        List<Item> owned = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            owned.add(item("b" + i, ItemType.BOTTOM));
            owned.add(item("s" + i, ItemType.SHOES));
        }

        Opens opens = Opens.with(candidate(ItemType.TOP, Colour.BLACK, Formality.CASUAL), owned, stub());

        assertEquals(OptionalInt.of(1600), opens.outfits());
        assertEquals(Opens.EXAMPLES, opens.outfitExamples().size());
        assertEquals(80, opens.pairs().size());
    }

    @Test
    void nullsAreRefused() {
        Candidate top = candidate(ItemType.TOP, Colour.BLACK, Formality.CASUAL);
        assertThrows(NullPointerException.class, () -> Opens.with(null, List.of(), stub()));
        assertThrows(NullPointerException.class, () -> Opens.with(top, null, stub()));
        assertThrows(NullPointerException.class, () -> Opens.with(top, List.of(), null));
    }
}

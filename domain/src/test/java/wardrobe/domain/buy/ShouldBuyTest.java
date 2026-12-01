package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.buy.BuyItems.candidate;
import static wardrobe.domain.buy.BuyItems.owned;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.buy.BuyVerdict.Answer;
import wardrobe.domain.buy.BuyVerdict.BuyReason;
import wardrobe.domain.buy.BuyVerdict.BuyReason.Code;

class ShouldBuyTest {

    private static final Gap NO_BUSINESS_SHOES = Gaps.find(List.of(GapItems.WHITE_SHIRT)).stream()
            .filter(gap -> gap.slot() == ItemType.SHOES)
            .findFirst()
            .orElseThrow();

    private static final Candidate BUSINESS_SHOES = candidate(ItemType.SHOES, Colour.BLACK, Formality.BUSINESS);
    private static final Candidate SPORT_SHOES = candidate(ItemType.SHOES, Colour.BLACK, Formality.SPORT);
    private static final Candidate TOP = candidate(ItemType.TOP, Colour.BLUE, Formality.CASUAL);

    private static final Item SIMILAR_ONE = owned("one", ItemType.SHOES, Colour.NAVY, Formality.BUSINESS);
    private static final Item SIMILAR_TWO = owned("two", ItemType.SHOES, Colour.GREY, Formality.BUSINESS);

    @Test
    void rule1NoPairsIsSkipEvenWhenItFillsAGap() {
        BuyVerdict verdict = ShouldBuy.judge(BUSINESS_SHOES, List.of(), 0, List.of(NO_BUSINESS_SHOES));

        assertEquals(Answer.SKIP, verdict.answer());
        assertEquals(List.of(NO_BUSINESS_SHOES), verdict.fills());
        assertEquals(List.of(Code.NO_SIMILAR, Code.OPENS_NO_PAIRS, Code.FILLS_GAP), codes(verdict));
        assertEquals("nothing clean to wear it with", verdict.reasons().get(1).text());
    }

    @Test
    void rule2FillingAGapIsBuyEvenWithTwoSimilarOwned() {
        BuyVerdict verdict =
                ShouldBuy.judge(BUSINESS_SHOES, List.of(SIMILAR_ONE, SIMILAR_TWO), 3, List.of(NO_BUSINESS_SHOES));

        assertEquals(Answer.BUY, verdict.answer());
        assertEquals(List.of(Code.ALREADY_HAVE_SIMILAR, Code.OPENS_PAIRS, Code.FILLS_GAP), codes(verdict));
        assertTrue(verdict.reasons().get(0).text().contains("2"));
        assertTrue(verdict.reasons().get(0).text().contains("owned one"));
        assertTrue(verdict.reasons().get(0).text().contains("owned two"));
        assertTrue(verdict.reasons().get(1).text().contains("3"));
        assertTrue(verdict.reasons().get(2).text().contains(NO_BUSINESS_SHOES.message()));
    }

    @Test
    void rule3TwoSimilarAndNoGapIsSkip() {
        BuyVerdict verdict = ShouldBuy.judge(TOP, List.of(SIMILAR_ONE, SIMILAR_TWO), 4, List.of(NO_BUSINESS_SHOES));

        assertEquals(Answer.SKIP, verdict.answer());
        assertTrue(verdict.fills().isEmpty());
        assertEquals(List.of(Code.ALREADY_HAVE_SIMILAR, Code.OPENS_PAIRS, Code.FILLS_NO_GAP), codes(verdict));
    }

    @Test
    void rule4OneSimilarNoGapAndSomePairsIsThink() {
        BuyVerdict verdict = ShouldBuy.judge(TOP, List.of(SIMILAR_ONE), 1, List.of());

        assertEquals(Answer.THINK, verdict.answer());
        assertEquals(List.of(Code.ALREADY_HAVE_SIMILAR, Code.OPENS_PAIRS, Code.FILLS_NO_GAP), codes(verdict));
    }

    @Test
    void rule4NothingSimilarNoGapIsThink() {
        assertEquals(Answer.THINK, ShouldBuy.judge(TOP, List.of(), 2, List.of()).answer());
    }

    @Test
    void businessShoesFillTheNoBusinessShoesGapButSportShoesDoNot() {
        assertEquals(List.of(NO_BUSINESS_SHOES),
                ShouldBuy.judge(BUSINESS_SHOES, List.of(), 1, List.of(NO_BUSINESS_SHOES)).fills());

        BuyVerdict sport = ShouldBuy.judge(SPORT_SHOES, List.of(), 1, List.of(NO_BUSINESS_SHOES));
        assertTrue(sport.fills().isEmpty());
        assertEquals(Answer.THINK, sport.answer());
    }

    @Test
    void aGapOfAnotherSlotIsNotFilled() {
        Candidate businessTop = candidate(ItemType.TOP, Colour.WHITE, Formality.BUSINESS);

        assertTrue(ShouldBuy.judge(businessTop, List.of(), 1, List.of(NO_BUSINESS_SHOES)).fills().isEmpty());
    }

    @Test
    void oneReasonPerFilledGap() {
        Gap smartShoes = Gaps.find(List.of(GapItems.GREEN_DRESS)).get(0);

        BuyVerdict verdict =
                ShouldBuy.judge(BUSINESS_SHOES, List.of(), 1, List.of(smartShoes, NO_BUSINESS_SHOES));

        assertEquals(List.of(smartShoes, NO_BUSINESS_SHOES), verdict.fills());
        assertEquals(List.of(Code.NO_SIMILAR, Code.OPENS_PAIRS, Code.FILLS_GAP, Code.FILLS_GAP), codes(verdict));
    }

    @Test
    void everyAnswerHasAtLeastThreeNonBlankReasons() {
        for (List<Item> similar : List.of(List.<Item>of(), List.of(SIMILAR_ONE), List.of(SIMILAR_ONE, SIMILAR_TWO))) {
            for (int pairs : new int[] {0, 1, 5}) {
                for (List<Gap> gaps : List.of(List.<Gap>of(), List.of(NO_BUSINESS_SHOES))) {
                    BuyVerdict verdict = ShouldBuy.judge(BUSINESS_SHOES, similar, pairs, gaps);
                    assertTrue(verdict.reasons().size() >= 3, verdict.toString());
                    verdict.reasons().forEach(r -> assertFalse(r.text().isBlank(), verdict.toString()));
                }
            }
        }
    }

    @Test
    void negativePairsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ShouldBuy.judge(TOP, List.of(), -1, List.of()));
    }

    @Test
    void aVerdictWithoutReasonsCannotBeMade() {
        assertThrows(IllegalArgumentException.class, () -> new BuyVerdict(Answer.BUY, List.of(), List.of()));
    }

    @Test
    void aBlankReasonCannotBeMade() {
        assertThrows(IllegalArgumentException.class, () -> new BuyReason(Code.NO_SIMILAR, " "));
    }

    private static List<Code> codes(BuyVerdict verdict) {
        return verdict.reasons().stream().map(BuyReason::code).toList();
    }
}

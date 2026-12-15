package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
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
import wardrobe.domain.match.ReasonCode;
import wardrobe.domain.outfit.WhyLine.Rule;

/**
 * The season rule judges pairs: three items that share a season pair by pair pass, although no one season holds
 * all three (DECISIONS.md, AUTO-20261202-12). Items are invented (no brands, no real things).
 */
class SeasonPairwiseTest {

    static Item item(String id, ItemType type, Colour colour, Fabric fabric, Set<Season> seasons) {
        return new Item(new ItemId(id), "test " + id, type, colour, Pattern.PLAIN, fabric, seasons,
                Formality.CASUAL, ItemStatus.CLEAN);
    }

    static final Item COAT = item("coat", ItemType.OUTERWEAR, Colour.BLACK, Fabric.COTTON,
            Set.of(Season.SPRING, Season.AUTUMN));
    static final Item DRESS = item("dress", ItemType.DRESS, Colour.BLUE, Fabric.LINEN,
            Set.of(Season.SUMMER, Season.AUTUMN));
    static final Item SANDALS = item("sandals", ItemType.SHOES, Colour.BLACK, Fabric.LEATHER,
            Set.of(Season.SPRING, Season.SUMMER));

    static final Outfit OUTFIT = new Outfit(List.of(COAT, DRESS, SANDALS));

    @Test
    void noOneSeasonHoldsAllThree() {
        EnumSet<Season> common = EnumSet.allOf(Season.class);
        OUTFIT.items().forEach(i -> common.retainAll(i.seasons()));
        assertTrue(common.isEmpty(), common.toString());
    }

    @Test
    void theSeasonLineIsATickBecauseEveryPairSharesASeason() {
        List<WhyLine> lines = Explain.outfit(OUTFIT);
        lines.forEach(l -> assertTrue(l.goes(), l.toString()));
        WhyLine season = lines.stream().filter(l -> l.rule() == Rule.SEASON).findFirst().orElseThrow();
        assertEquals(ReasonCode.SHARED_SEASON, season.code());
        assertEquals(List.of(COAT.id(), DRESS.id(), SANDALS.id()), season.items());
    }

    @Test
    void theCheckFindsNoProblemAboutSeason() {
        List<OutfitProblem> problems = OutfitCheck.check(OUTFIT, Combination.standard());
        assertFalse(problems.stream().anyMatch(p -> p instanceof OutfitProblem.Clash), problems.toString());
        assertEquals(List.of(), problems);
    }
}

package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.suggest.GeneratorItems.YES;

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
import wardrobe.domain.match.FormalityRule;

class OrphansTest {

    private static Item item(String id, ItemType type, Formality formality, ItemStatus status) {
        return new Item(new ItemId(id), "test " + id, type, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), formality, status);
    }

    private static Item item(String id, ItemType type, Formality formality) {
        return item(id, type, formality, ItemStatus.CLEAN);
    }

    private static List<String> ids(List<Orphan> orphans) {
        return orphans.stream().map(o -> o.item().id().value()).toList();
    }

    @Test
    void aLonelyFormalItemAmongSportThingsLacksABottomAndShoes() {
        Item formal = item("formal-top", ItemType.TOP, Formality.FORMAL);
        List<Item> catalogue = List.of(
                item("sport-top", ItemType.TOP, Formality.SPORT),
                formal,
                item("sport-bottom", ItemType.BOTTOM, Formality.SPORT),
                item("sport-shoes", ItemType.SHOES, Formality.SPORT));

        List<Orphan> orphans = new Orphans(new FormalityRule()).find(catalogue);

        assertEquals(List.of(new Orphan(formal, List.of(ItemType.BOTTOM, ItemType.SHOES),
                "no clean bottom or shoes go with it")), orphans);
    }

    @Test
    void aTopWhoseOnlyBottomIsInTheWashLacksABottom() {
        Item top = item("t1", ItemType.TOP, Formality.CASUAL);
        Item shoes = item("s1", ItemType.SHOES, Formality.CASUAL);
        List<Item> catalogue = List.of(top, item("b1", ItemType.BOTTOM, Formality.CASUAL, ItemStatus.IN_WASH), shoes);

        List<Orphan> orphans = new Orphans(YES).find(catalogue);

        // The shoes lack a bottom too; the bottom in the wash is not reported, it is not offered at all.
        assertEquals(List.of(
                new Orphan(top, List.of(ItemType.BOTTOM), "no clean bottom goes with it"),
                new Orphan(shoes, List.of(ItemType.BOTTOM, ItemType.DRESS), "no clean bottom or dress go with it")),
                orphans);
    }

    @Test
    void anItemWithAPartnerForEveryPartButNoWholeOutfitHasNothingMissing() {
        // The top goes with both; the bottom and the shoes are two formality steps apart.
        Item top = item("t1", ItemType.TOP, Formality.CASUAL);
        Item bottom = item("b1", ItemType.BOTTOM, Formality.SPORT);
        Item shoes = item("s1", ItemType.SHOES, Formality.SMART_CASUAL);

        List<Orphan> orphans = new Orphans(new FormalityRule()).find(List.of(top, bottom, shoes));

        assertEquals(new Orphan(top, List.of(), "each part goes with it, but no whole outfit does"), orphans.get(0));
        assertEquals(List.of("t1", "b1", "s1"), ids(orphans));
        assertEquals(List.of(ItemType.SHOES), orphans.get(1).missing());
        assertEquals("no clean shoes go with it", orphans.get(1).reason());
    }

    @Test
    void aDressNeverLacksATopOrBottomAndATopNeverLacksADress() {
        Item dress = item("d1", ItemType.DRESS, Formality.CASUAL);
        Item top = item("t1", ItemType.TOP, Formality.CASUAL);

        List<Orphan> orphans = new Orphans(YES).find(List.of(dress, top));

        assertEquals(List.of(
                new Orphan(dress, List.of(ItemType.SHOES), "no clean shoes go with it"),
                new Orphan(top, List.of(ItemType.BOTTOM, ItemType.SHOES), "no clean bottom or shoes go with it")),
                orphans);
    }

    @Test
    void aCompleteCatalogueHasNoOrphans() {
        List<Item> catalogue = List.of(
                item("a1", ItemType.ACCESSORY, Formality.CASUAL),
                item("t1", ItemType.TOP, Formality.CASUAL),
                item("o1", ItemType.OUTERWEAR, Formality.CASUAL),
                item("b1", ItemType.BOTTOM, Formality.CASUAL),
                item("d1", ItemType.DRESS, Formality.CASUAL),
                item("s1", ItemType.SHOES, Formality.CASUAL),
                item("t2", ItemType.TOP, Formality.CASUAL, ItemStatus.IN_REPAIR));

        assertTrue(new Orphans(Combination.standard()).find(catalogue).isEmpty());
    }

    @Test
    void reasonsNameEveryMissingPart() {
        assertEquals("no clean top, bottom, dress or shoes go with it",
                Orphans.reason(List.of(ItemType.TOP, ItemType.BOTTOM, ItemType.DRESS, ItemType.SHOES)));
        assertEquals("no clean top goes with it", Orphans.reason(List.of(ItemType.TOP)));
    }
}

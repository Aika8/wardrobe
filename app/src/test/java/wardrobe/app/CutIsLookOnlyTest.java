package wardrobe.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import wardrobe.domain.Cut;
import wardrobe.domain.Item;

/**
 * The cut is the look; the rules read the type (ADR-0005, {@code docs/adr/0005-item-cut.md}). No class that decides
 * what goes together, what to wear, pack, buy or draw depends on {@link Cut} or asks an item for its cut.
 */
@AnalyzeClasses(packages = {"wardrobe"}, importOptions = ImportOption.DoNotIncludeTests.class)
class CutIsLookOnlyTest {

    @ArchTest
    static final ArchRule rulesNeverReadTheCut = noClasses().that().resideInAnyPackage(
                    "wardrobe.domain.match..", "wardrobe.domain.outfit..", "wardrobe.domain.suggest..",
                    "wardrobe.domain.occasion..", "wardrobe.domain.trip..", "wardrobe.domain.buy..",
                    "wardrobe.domain.wear..", "wardrobe.domain.weather..", "wardrobe.domain.avatar..",
                    "wardrobe.domain.collection..", "wardrobe.domain.history..")
            .should().dependOnClassesThat().areAssignableTo(Cut.class)
            .orShould().callMethod(Item.class, "cut")
            .allowEmptyShould(true);
}

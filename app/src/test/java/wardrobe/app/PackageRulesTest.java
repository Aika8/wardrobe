package wardrobe.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

/** Package rules inside app and domain, next to {@link ArchitectureTest} (domain ← app). */
@AnalyzeClasses(packages = {"wardrobe"}, importOptions = ImportOption.DoNotIncludeTests.class)
class PackageRulesTest {

    /** A controller talks to a domain port ({@code ItemCatalog}), never to the in-memory adapter. */
    @ArchTest
    static final ArchRule controllersUsePorts = noClasses().that().resideInAPackage("wardrobe.app.web..")
            .should().dependOnClassesThat().resideInAPackage("wardrobe.app.catalog..");

    @ArchTest
    static final ArchRule domainPackagesHaveNoCycles = slices().matching("wardrobe.domain.(*)..")
            .should().beFreeOfCycles()
            .allowEmptyShould(true);

    /** A card is parsed without knowing the rules. */
    @ArchTest
    static final ArchRule cardKnowsNoRules = noClasses().that().resideInAPackage("wardrobe.domain.card..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "wardrobe.domain.match..", "wardrobe.domain.outfit..", "wardrobe.domain.avatar..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule restControllersLiveInWeb = classes().that().areAnnotatedWith(RestController.class)
            .should().resideInAPackage("wardrobe.app.web..")
            .andShould().haveSimpleNameEndingWith("Controller");
}

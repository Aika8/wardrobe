package wardrobe.app;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.type;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.ItemCatalog;

/**
 * Every status change in the app goes through the one {@link ChangeStatus} bean of {@link StatusConfig}, so each
 * change is recorded in the status history. A class that builds its own with {@code new} would skip the history
 * silently; {@link StatusWiringTest} only counts beans and would not notice.
 */
@AnalyzeClasses(packages = {"wardrobe"}, importOptions = ImportOption.DoNotIncludeTests.class)
class ChangeStatusRulesTest {

    /** Any constructor of {@link ChangeStatus} counts, the history-recording one included. */
    @ArchTest
    static final ArchRule onlyStatusConfigBuildsChangeStatus = noClasses()
            .that().resideInAPackage("wardrobe.app..")
            .and().doNotHaveFullyQualifiedName(StatusConfig.class.getName())
            .should().callConstructorWhere(target(owner(type(ChangeStatus.class))))
            .because("every status change goes through the one bean of StatusConfig, which records the history");

    /** A controller that builds its own, as StatusController did before WR-077. */
    static final class BuildsItsOwnChangeStatus {
        ChangeStatus changeStatus(ItemCatalog catalog) {
            return new ChangeStatus(catalog);
        }
    }

    @Test
    void ruleReportsAClassThatBuildsItsOwnChangeStatus() {
        JavaClasses fixture = new ClassFileImporter().importClasses(BuildsItsOwnChangeStatus.class);

        EvaluationResult result = onlyStatusConfigBuildsChangeStatus.evaluate(fixture);

        assertTrue(result.hasViolation(), "the rule must report a class in wardrobe.app that calls new ChangeStatus");
        assertTrue(result.getFailureReport().toString().contains(BuildsItsOwnChangeStatus.class.getName()),
                result.getFailureReport().toString());
    }
}

package wardrobe.app;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

/**
 * The app reads "today" only through the one {@link Clock} bean of {@link ClockConfig} (local date in Almaty, see
 * {@code DECISIONS.md}). A {@code LocalDate.now()} would use the container's zone (UTC) and put an evening wear in
 * Almaty on the wrong day. The {@code now(Clock)} overloads stay allowed.
 */
@AnalyzeClasses(packages = {"wardrobe"}, importOptions = ImportOption.DoNotIncludeTests.class)
class ClockRulesTest {

    @ArchTest
    static final ArchRule APP_READS_TIME_ONLY_THROUGH_THE_CLOCK_BEAN = noClasses().that().resideInAPackage("wardrobe.app..")
            .should().callMethod(LocalDate.class, "now")
            .orShould().callMethod(LocalDate.class, "now", ZoneId.class)
            .orShould().callMethod(LocalDateTime.class, "now")
            .orShould().callMethod(LocalDateTime.class, "now", ZoneId.class)
            .orShould().callMethod(ZonedDateTime.class, "now")
            .orShould().callMethod(ZonedDateTime.class, "now", ZoneId.class)
            .orShould().callMethod(OffsetDateTime.class, "now")
            .orShould().callMethod(OffsetDateTime.class, "now", ZoneId.class)
            .orShould().callMethod(LocalTime.class, "now")
            .orShould().callMethod(LocalTime.class, "now", ZoneId.class)
            .orShould().callMethod(Instant.class, "now")
            .orShould().callMethod(System.class, "currentTimeMillis")
            .orShould().callMethod(Clock.class, "systemDefaultZone")
            .orShould().callMethod(Clock.class, "systemUTC");

    @ArchTest
    static final ArchRule ONLY_CLOCK_CONFIG_BUILDS_THE_SYSTEM_CLOCK = noClasses().that().resideInAPackage("wardrobe.app..")
            .and().doNotHaveFullyQualifiedName(ClockConfig.class.getName())
            .should().callMethod(Clock.class, "system", ZoneId.class);

    /** Not part of the app: only here to show the rules are not vacuous. */
    static class Fixture {
        LocalDate today() {
            return LocalDate.now();
        }

        Clock clock() {
            return Clock.system(ZoneId.of("UTC"));
        }
    }

    /** Allowed calls, to show the rules do not fire on the right way of reading the day. */
    static class AllowedFixture {
        LocalDate today(Clock clock) {
            return LocalDate.now(clock);
        }
    }

    @Test
    void theRuleReportsALocalDateNowWithoutTheClock() {
        JavaClasses classes = new ClassFileImporter().importClasses(Fixture.class);

        assertThrows(AssertionError.class, () -> APP_READS_TIME_ONLY_THROUGH_THE_CLOCK_BEAN.check(classes));
        assertThrows(AssertionError.class, () -> ONLY_CLOCK_CONFIG_BUILDS_THE_SYSTEM_CLOCK.check(classes));
    }

    @Test
    void theRuleAllowsNowWithTheClock() {
        JavaClasses classes = new ClassFileImporter().importClasses(AllowedFixture.class);

        APP_READS_TIME_ONLY_THROUGH_THE_CLOCK_BEAN.check(classes);
        ONLY_CLOCK_CONFIG_BUILDS_THE_SYSTEM_CLOCK.check(classes);
    }
}

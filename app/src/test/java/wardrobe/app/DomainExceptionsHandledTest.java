package wardrobe.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Every exception the domain throws reaches the client as a mapped answer, never as a bare 500: each
 * {@code RuntimeException} in {@code wardrobe.domain..} is handled by some {@code @ExceptionHandler} in
 * {@code wardrobe.app.web} (by its own class or a superclass below the generic JDK ones), or is on the allow-list
 * with the reason it does not need one. {@code DuplicateItem} once reached the client as a 500 (AUTO-20261210-3).
 */
class DomainExceptionsHandledTest {

    /** Domain exceptions that no handler needs to name, with the reason. */
    private static final Map<String, String> ALLOWED_WITHOUT_HANDLER = Map.of(
            "wardrobe.domain.avatar.InvalidMeasurement",
            "caught by name in AvatarController and answered there");

    /** Handling one of these does not count: it is too generic to say the domain exception was thought of. */
    private static final Set<String> TOO_GENERIC = Set.of(
            RuntimeException.class.getName(),
            IllegalArgumentException.class.getName(),
            IllegalStateException.class.getName(),
            Exception.class.getName(),
            Throwable.class.getName());

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("wardrobe.domain", "wardrobe.app.web");

    @Test
    void everyDomainExceptionIsHandledOrAllowed() {
        Set<String> unhandled = unhandled(domainExceptions(), handledTypes(), ALLOWED_WITHOUT_HANDLER.keySet());
        assertThat(unhandled)
                .as("domain exceptions no @ExceptionHandler in wardrobe.app.web handles; add a handler, "
                        + "or put them on the allow-list with a reason")
                .isEmpty();
    }

    @Test
    void theScanFindsTheDomainExceptionsAndTheirHandlers() {
        Set<String> domain = names(domainExceptions());
        assertThat(domain).contains("wardrobe.domain.DuplicateItem", "wardrobe.domain.avatar.InvalidMeasurement");
        assertThat(handledTypes()).contains("wardrobe.domain.DuplicateItem");
    }

    @Test
    void withoutTheDuplicateItemHandlerTheCheckNamesIt() {
        Set<String> handled = new HashSet<>(handledTypes());
        handled.remove("wardrobe.domain.DuplicateItem");
        assertThat(unhandled(domainExceptions(), handled, ALLOWED_WITHOUT_HANDLER.keySet()))
                .containsExactly("wardrobe.domain.DuplicateItem");
    }

    @Test
    void everyAllowListEntryIsADomainExceptionWithAReason() {
        assertThat(names(domainExceptions())).containsAll(ALLOWED_WITHOUT_HANDLER.keySet());
        assertThat(ALLOWED_WITHOUT_HANDLER.values()).allSatisfy(reason -> assertThat(reason).isNotBlank());
    }

    private static Set<String> unhandled(List<JavaClass> exceptions, Set<String> handled, Set<String> allowed) {
        Set<String> result = new TreeSet<>();
        for (JavaClass exception : exceptions) {
            if (allowed.contains(exception.getName())) {
                continue;
            }
            boolean isHandled = handled.contains(exception.getName())
                    || exception.getAllRawSuperclasses().stream()
                            .map(JavaClass::getName)
                            .filter(name -> !TOO_GENERIC.contains(name))
                            .anyMatch(handled::contains);
            if (!isHandled) {
                result.add(exception.getName());
            }
        }
        return result;
    }

    private static List<JavaClass> domainExceptions() {
        return CLASSES.stream()
                .filter(c -> c.getPackageName().equals("wardrobe.domain")
                        || c.getPackageName().startsWith("wardrobe.domain."))
                .filter(c -> c.isAssignableTo(RuntimeException.class))
                .toList();
    }

    /** The exception types named by every {@code @ExceptionHandler} in the web layer. */
    private static Set<String> handledTypes() {
        Set<String> handled = new HashSet<>();
        for (JavaClass type : CLASSES) {
            if (!type.getPackageName().equals("wardrobe.app.web")) {
                continue;
            }
            for (JavaMethod method : type.getMethods()) {
                Optional<? extends JavaAnnotation<?>> annotation =
                        method.tryGetAnnotationOfType(ExceptionHandler.class.getName());
                if (annotation.isEmpty()) {
                    continue;
                }
                JavaClass[] named = (JavaClass[]) annotation.get().get("value").orElse(new JavaClass[0]);
                if (named.length > 0) {
                    for (JavaClass exception : named) {
                        handled.add(exception.getName());
                    }
                } else {
                    method.getRawParameterTypes().stream()
                            .filter(p -> p.isAssignableTo(Throwable.class))
                            .forEach(p -> handled.add(p.getName()));
                }
            }
        }
        return handled;
    }

    private static Set<String> names(List<JavaClass> classes) {
        Set<String> names = new TreeSet<>();
        classes.forEach(c -> names.add(c.getName()));
        return names;
    }
}

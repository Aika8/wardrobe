package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Slugs;

/**
 * Every fixed path segment of {@code api/openapi.yaml} that sits beside an {@code {id}} segment of the same parent
 * (today {@code /items/orphans} beside {@code /items/{id}}) is in {@link Slugs#RESERVED}, so no new id can be
 * shadowed by a fixed route; and {@code RESERVED} holds no word that is not such a segment. Read as text: the path
 * keys are the lines {@code ^  /…:$}.
 */
class ReservedIdsContractTest {

    private static final Pattern PATH_KEY = Pattern.compile("^  (/[^:]+):$");

    @Test
    void fixedSiblingsOfAnIdPathAreReserved() throws IOException {
        Set<String> siblings = fixedSiblingsOfIdPaths(pathKeys());
        for (String word : siblings) {
            assertTrue(Slugs.RESERVED.contains(word), () -> "api/openapi.yaml has the fixed path segment '"
                    + word + "' beside an {id} path, but Slugs.RESERVED does not hold '" + word + "'");
        }
    }

    @Test
    void everyReservedWordIsAFixedSiblingToday() throws IOException {
        Set<String> siblings = fixedSiblingsOfIdPaths(pathKeys());
        for (String word : Slugs.RESERVED) {
            assertTrue(siblings.contains(word), () -> "Slugs.RESERVED holds '" + word
                    + "', but api/openapi.yaml has no such fixed segment beside an {id} path");
        }
    }

    private static Set<String> fixedSiblingsOfIdPaths(List<String> paths) {
        Set<String> parentsWithId = new TreeSet<>();
        for (String path : paths) {
            int slash = path.lastIndexOf('/');
            if (path.substring(slash + 1).startsWith("{")) {
                parentsWithId.add(path.substring(0, slash));
            }
        }
        Set<String> words = new TreeSet<>();
        for (String path : paths) {
            int slash = path.lastIndexOf('/');
            String last = path.substring(slash + 1);
            if (!last.startsWith("{") && parentsWithId.contains(path.substring(0, slash))) {
                words.add(last);
            }
        }
        return words;
    }

    private static List<String> pathKeys() throws IOException {
        String text;
        try (InputStream in = ReservedIdsContractTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<String> paths = new ArrayList<>();
        for (String line : text.split("\\R")) {
            Matcher m = PATH_KEY.matcher(line);
            if (m.matches()) {
                paths.add(m.group(1));
            }
        }
        assertTrue(!paths.isEmpty(), "no path keys found in openapi.yaml");
        return paths;
    }
}

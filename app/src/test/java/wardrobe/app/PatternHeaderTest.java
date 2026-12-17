package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * CLAUDE.md: a class implementing a named pattern starts with {@code Pattern: <name> — <why>. See
 * docs/adr/NNNN-….md}. Every Javadoc block of the main sources with a line starting {@code Pattern: } must name an
 * ADR in that same block ({@code See docs/adr/NNNN-<slug>.md}), and that file must exist. The block's lines are
 * joined first, so a header written over two lines is read as one.
 */
class PatternHeaderTest {

    private static final java.util.regex.Pattern JAVADOC =
            java.util.regex.Pattern.compile("/\\*\\*(.*?)\\*/", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern SEE_ADR =
            java.util.regex.Pattern.compile("See (docs/adr/\\d{4}-[a-z0-9-]+\\.md)");

    private static final Path APP = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
    private static final Path ROOT = APP.getParent();

    @Test
    void everyPatternHeaderNamesAnAdrThatExists() throws IOException {
        List<String> problems = new ArrayList<>();
        List<String> withHeader = new ArrayList<>();
        for (Path tree : List.of(APP.resolve("src/main/java"), ROOT.resolve("domain/src/main/java").normalize())) {
            assertTrue(Files.isDirectory(tree), "source tree not found: " + tree);
            List<Path> files;
            try (Stream<Path> walk = Files.walk(tree)) {
                files = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
            }
            for (Path file : files) {
                String name = file.getFileName().toString().replaceFirst("\\.java$", "");
                String source = Files.readString(file, StandardCharsets.UTF_8);
                if (countHeaders(source) > 0) {
                    withHeader.add(name);
                }
                problems.addAll(problems(name, source, ROOT));
            }
        }

        assertTrue(withHeader.containsAll(List.of("WholeRule", "Combination", "CombinationRule")),
                "expected the known Pattern: headers, found only " + withHeader);
        assertEquals(List.of(), problems, "Pattern: headers without an existing ADR");
    }

    @Test
    void aHeaderWithoutAnAdrOrWithAMissingAdrIsReported() {
        String noSee = """
                /**
                 * Pattern: Strategy — one rule per way of judging.
                 */
                interface NoSee {}
                """;
        List<String> noSeeProblems = problems("NoSee", noSee, ROOT);
        assertEquals(1, noSeeProblems.size(), noSeeProblems.toString());
        assertTrue(noSeeProblems.get(0).contains("NoSee"), noSeeProblems.get(0));
        assertTrue(noSeeProblems.get(0).contains("See docs/adr/"), noSeeProblems.get(0));

        String missing = """
                /**
                 * Pattern: Composite — several rules answer as one, over
                 * two lines. See docs/adr/9999-none.md.
                 */
                final class Missing {}
                """;
        List<String> missingProblems = problems("Missing", missing, ROOT);
        assertEquals(1, missingProblems.size(), missingProblems.toString());
        assertTrue(missingProblems.get(0).contains("Missing"), missingProblems.get(0));
        assertTrue(missingProblems.get(0).contains("docs/adr/9999-none.md"), missingProblems.get(0));

        String fine = """
                /**
                 * Pattern: Strategy — one rule per way of judging a whole outfit.
                 * See docs/adr/0002-stack-and-hexagon.md.
                 */
                interface Fine {}
                """;
        assertEquals(List.of(), problems("Fine", fine, ROOT));
    }

    /** The Javadoc blocks of {@code source}, each joined into one line with the leading {@code *} stripped. */
    private static List<List<String>> javadocLines(String source) {
        List<List<String>> blocks = new ArrayList<>();
        Matcher m = JAVADOC.matcher(source);
        while (m.find()) {
            List<String> lines = new ArrayList<>();
            for (String line : m.group(1).split("\\R")) {
                lines.add(line.strip().replaceFirst("^\\*+", "").strip());
            }
            blocks.add(lines);
        }
        return blocks;
    }

    private static long countHeaders(String source) {
        return javadocLines(source).stream().filter(PatternHeaderTest::hasHeader).count();
    }

    private static boolean hasHeader(List<String> lines) {
        return lines.stream().anyMatch(l -> l.startsWith("Pattern: "));
    }

    /** What is wrong with the {@code Pattern:} headers of one source file; empty when nothing is. */
    static List<String> problems(String className, String source, Path repoRoot) {
        List<String> problems = new ArrayList<>();
        for (List<String> lines : javadocLines(source)) {
            if (!hasHeader(lines)) {
                continue;
            }
            Matcher see = SEE_ADR.matcher(String.join(" ", lines));
            if (!see.find()) {
                problems.add(className + ": Pattern: header has no 'See docs/adr/NNNN-<slug>.md'");
            } else if (!Files.exists(repoRoot.resolve(see.group(1)))) {
                problems.add(className + ": Pattern: header names " + see.group(1) + ", which does not exist");
            }
        }
        return problems;
    }
}

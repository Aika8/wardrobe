package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Intent 01, invariant 6 and CLAUDE.md: nothing the domain compares is floating point. Scans the domain sources for
 * {@code double}, {@code float}, {@code Double} or {@code Float} outside comments and string or char literals.
 */
class NoFloatingPointTest {

    private static final Pattern FLOATING = Pattern.compile("\\b(double|float|Double|Float)\\b");

    @Test
    void domainSourcesUseNoFloatingPointType() throws IOException {
        // Gradle runs the tests with the module directory as the working directory.
        Path main = Path.of("src", "main", "java");
        assertTrue(Files.isDirectory(main),
                "domain sources not found at " + main.toAbsolutePath() + "; run this test from the domain module");
        List<String> found = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(main)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        assertTrue(!files.isEmpty(), "no .java files under " + main.toAbsolutePath());
        for (Path file : files) {
            for (int line : floatingPointLines(Files.readString(file))) {
                found.add(main.relativize(file) + ":" + line);
            }
        }
        assertEquals(List.of(), found, "floating point used in the domain (file:line)");
    }

    @Test
    void scannerFindsATypeAndIgnoresCommentsAndLiterals() {
        assertEquals(List.of(2), floatingPointLines("class A {\n  double x = 1;\n}\n"));
        assertEquals(List.of(1, 3), floatingPointLines("Float a;\nint b;\nList<Double> c;\n"));

        assertEquals(List.of(), floatingPointLines("class A {\n  // a double is not allowed here\n  int x;\n}\n"));
        assertEquals(List.of(), floatingPointLines("/* no float,\n   no Double */ int x;\n"));
        assertEquals(List.of(), floatingPointLines("/** Never a {@code double}. */\nint x;\n"));
        assertEquals(List.of(), floatingPointLines("String s = \"double \\\" float\";\nchar c = '\"';\n"));
        assertEquals(List.of(), floatingPointLines("String t = \"\"\"\n  double\n  \"\"\";\n"));
        assertEquals(List.of(), floatingPointLines("int doubled = 2; int floater = 3;\n"));
        assertEquals(List.of(4), floatingPointLines("String t = \"\"\"\n  x\n  \"\"\";\nfloat f;\n"));
    }

    /** Lines (1-based) where a floating-point type name appears in code, outside comments and literals. */
    static List<Integer> floatingPointLines(String source) {
        String code = stripCommentsAndLiterals(source);
        List<Integer> lines = new ArrayList<>();
        String[] split = code.split("\n", -1);
        for (int i = 0; i < split.length; i++) {
            Matcher m = FLOATING.matcher(split[i]);
            if (m.find()) {
                lines.add(i + 1);
            }
        }
        return lines;
    }

    /** Replaces comments and string, text-block and char literals with spaces, keeping every line break. */
    static String stripCommentsAndLiterals(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (s.startsWith("//", i)) {
                while (i < n && s.charAt(i) != '\n') {
                    out.append(' ');
                    i++;
                }
            } else if (s.startsWith("/*", i)) {
                int end = s.indexOf("*/", i + 2);
                int stop = end < 0 ? n : end + 2;
                blank(s, i, stop, out);
                i = stop;
            } else if (s.startsWith("\"\"\"", i)) {
                int j = i + 3;
                while (j < n && !s.startsWith("\"\"\"", j)) {
                    j += s.charAt(j) == '\\' ? 2 : 1;
                }
                int stop = Math.min(n, j + 3);
                blank(s, i, stop, out);
                i = stop;
            } else if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && s.charAt(j) != c && s.charAt(j) != '\n') {
                    j += s.charAt(j) == '\\' ? 2 : 1;
                }
                int stop = Math.min(n, j + 1);
                blank(s, i, stop, out);
                i = stop;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static void blank(String s, int from, int to, StringBuilder out) {
        for (int k = from; k < to; k++) {
            out.append(s.charAt(k) == '\n' ? '\n' : ' ');
        }
    }
}

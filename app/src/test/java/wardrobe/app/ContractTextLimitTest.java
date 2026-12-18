package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import wardrobe.app.web.ItemsController;

/**
 * The {@code maxLength} of the {@code q} parameter of {@code GET /items} in {@code api/openapi.yaml} equals
 * {@code ItemsController.MAX_TEXT}: the limit is written on both sides, and a change to one alone would make the
 * server refuse what the contract allows, or the reverse. {@code MAX_TEXT} is package-private, so it is read by
 * reflection, by name. A mismatch names the contract line.
 */
class ContractTextLimitTest {

    /** The {@code maxLength} found in the contract: its 1-based line and its value. */
    record Found(int line, int value) {}

    private static final Pattern MAX_LENGTH = Pattern.compile("\\bmaxLength:\\s*(\\d+)");
    private static final Pattern NAME = Pattern.compile("^-\\s*name:\\s*(\\S+)\\s*$");

    @Test
    void theContractsQLengthIsTheControllersMaxText() throws Exception {
        assertNull(problem(contract(), maxText()));
    }

    @Test
    void aDifferentLengthIsReportedWithItsLine() {
        String yaml = """
                paths:
                  /items:
                    get:
                      parameters:
                        - name: status
                          schema: { type: string, maxLength: 7 }
                        - name: q
                          in: query
                          schema: { type: string, maxLength: 50 }
                      responses:
                        '200':
                          description: ok
                    post:
                      parameters:
                        - name: q
                          schema: { type: string, maxLength: 100 }
                """;
        assertEquals("api/openapi.yaml:9 GET /items q maxLength is 50 but ItemsController.MAX_TEXT is 100",
                problem(yaml, 100));
        assertNull(problem(yaml.replace("maxLength: 50", "maxLength: 100"), 100));
        String block = yaml.replace("schema: { type: string, maxLength: 50 }",
                "schema:\n              type: string\n              maxLength: 50");
        assertEquals("api/openapi.yaml:11 GET /items q maxLength is 50 but ItemsController.MAX_TEXT is 100",
                problem(block, 100));
        assertEquals("api/openapi.yaml: GET /items q has no maxLength; ItemsController.MAX_TEXT is 100",
                problem(yaml.replace("schema: { type: string, maxLength: 50 }", "schema: { type: string }"), 100));
    }

    /** {@code null} when the contract's length equals {@code maxText}; otherwise what differs, with the line. */
    static String problem(String yaml, int maxText) {
        Found found = qMaxLength(yaml);
        if (found == null) {
            return "api/openapi.yaml: GET /items q has no maxLength; ItemsController.MAX_TEXT is " + maxText;
        }
        if (found.value() != maxText) {
            return "api/openapi.yaml:" + found.line() + " GET /items q maxLength is " + found.value()
                    + " but ItemsController.MAX_TEXT is " + maxText;
        }
        return null;
    }

    /** The {@code maxLength} inside the {@code - name: q} entry of {@code /items → get → parameters}, or null. */
    static Found qMaxLength(String yaml) {
        List<String> lines = yaml.lines().toList();
        int path = child(lines, -1, 0, lines.size(), "/items:");
        if (path < 0) {
            return null;
        }
        int get = child(lines, path, indent(lines.get(path)), end(lines, path), "get:");
        if (get < 0) {
            return null;
        }
        int parameters = child(lines, get, indent(lines.get(get)), end(lines, get), "parameters:");
        if (parameters < 0) {
            return null;
        }
        int parametersEnd = end(lines, parameters);
        for (int i = parameters + 1; i < parametersEnd; i++) {
            Matcher name = NAME.matcher(lines.get(i).trim());
            if (!name.matches() || !name.group(1).equals("q")) {
                continue;
            }
            int entryIndent = indent(lines.get(i));
            for (int j = i + 1; j < parametersEnd; j++) {
                String line = lines.get(j);
                if (line.isBlank()) {
                    continue;
                }
                if (indent(line) <= entryIndent) {
                    break;
                }
                Matcher m = MAX_LENGTH.matcher(line);
                if (m.find()) {
                    return new Found(j + 1, Integer.parseInt(m.group(1)));
                }
            }
            return null;
        }
        return null;
    }

    /**
     * The line reading {@code key} among the direct children of {@code parent} (until {@code end}); with no parent
     * ({@code -1}), among the lines indented 2, the entries under {@code paths:}. -1 when there is none.
     */
    private static int child(List<String> lines, int parent, int parentIndent, int end, String key) {
        int childIndent = -1;
        for (int i = parent + 1; i < end; i++) {
            String line = lines.get(i);
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            int indent = indent(line);
            if (parent >= 0 && indent <= parentIndent) {
                break;
            }
            if (childIndent < 0 && parent >= 0) {
                childIndent = indent;
            }
            boolean direct = parent < 0 ? indent == 2 : indent == childIndent;
            if (direct && line.trim().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    /** The first line after {@code start} that is not deeper than it (or the end). */
    private static int end(List<String> lines, int start) {
        int own = indent(lines.get(start));
        for (int i = start + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.isBlank() && indent(line) <= own) {
                return i;
            }
        }
        return lines.size();
    }

    private static int indent(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static int maxText() throws ReflectiveOperationException {
        Field field = ItemsController.class.getDeclaredField("MAX_TEXT");
        field.setAccessible(true);
        return field.getInt(null);
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractTextLimitTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (qMaxLength(yaml) == null) {
                fail("api/openapi.yaml: GET /items has no q parameter with a maxLength");
            }
            return yaml;
        }
    }
}

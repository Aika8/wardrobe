package wardrobe.app.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The defaults of query parameters in {@code api/openapi.yaml} are the controllers' constants: the client reads the
 * contract, the server reads the constant, and both must mean the same thing by an absent parameter. Read as text,
 * without a YAML library, as {@code ContractEnumsTest} does: the block of a path (or of a shared parameter under
 * {@code components.parameters}), then the parameter's lines, then its {@code default:} — or, for a parameter whose
 * schema is a reference, the word after "Absent means" in its description.
 */
class ContractDefaultsTest {

    private static final Pattern DEFAULT = Pattern.compile("default:\\s*([^,}\\s]+)");
    private static final Pattern ABSENT_MEANS = Pattern.compile("Absent means ([A-Za-z_]+)");

    @Test
    void suggestionLimitDefaultIsSuggestionsControllerDefaultLimit() throws IOException {
        Found found = find(componentParameter(contract(), "Limit"), DEFAULT);
        assertEquals(String.valueOf(SuggestionsController.DEFAULT_LIMIT), found.value(), () -> "api/openapi.yaml line "
                + found.line() + " (components.parameters.Limit default: " + found.value()
                + ") differs from SuggestionsController.DEFAULT_LIMIT = " + SuggestionsController.DEFAULT_LIMIT);
    }

    @Test
    void forgottenDaysDefaultIsWearHighlightsControllerDefaultDays() throws IOException {
        Found found = find(pathParameter(contract(), "/stats/forgotten", "days"), DEFAULT);
        assertEquals(String.valueOf(WearHighlightsController.DEFAULT_DAYS), found.value(), () -> "api/openapi.yaml line "
                + found.line() + " (/stats/forgotten days default: " + found.value()
                + ") differs from WearHighlightsController.DEFAULT_DAYS = " + WearHighlightsController.DEFAULT_DAYS);
    }

    @Test
    void stuckDaysDefaultIsStuckControllerDefaultDays() throws IOException {
        Found found = find(pathParameter(contract(), "/stats/stuck", "days"), DEFAULT);
        assertEquals(String.valueOf(StuckController.DEFAULT_DAYS), found.value(), () -> "api/openapi.yaml line "
                + found.line() + " (/stats/stuck days default: " + found.value()
                + ") differs from StuckController.DEFAULT_DAYS = " + StuckController.DEFAULT_DAYS);
    }

    @Test
    void stuckStatusDefaultIsStuckControllerDefaultStatus() throws IOException {
        Found found = find(pathParameter(contract(), "/stats/stuck", "status"), ABSENT_MEANS);
        assertEquals(StuckController.DEFAULT_STATUS.name(), found.value(), () -> "api/openapi.yaml line "
                + found.line() + " (/stats/stuck status \"Absent means " + found.value()
                + "\") differs from StuckController.DEFAULT_STATUS = " + StuckController.DEFAULT_STATUS);
    }

    @Test
    void theParameterOfTheNamedPathIsRead() {
        String yaml = """
                paths:
                  /a:
                    get:
                      parameters:
                        - name: days
                          in: query
                          schema: { type: integer, minimum: 0, default: 7 }
                  /b:
                    get:
                      parameters:
                        - name: status
                          description: The status. Absent means CLEAN.
                          schema: { $ref: '#/components/schemas/ItemStatus' }
                        - name: days
                          in: query
                          description: Some days.
                          schema:
                            type: integer
                            default: 12
                components:
                  parameters:
                    Other:
                      name: limit
                      schema: { type: integer, default: 99 }
                    Limit:
                      name: limit
                      schema: { type: integer, minimum: 1, maximum: 20, default: 4 }
                """;
        assertEquals(new Found("7", 7), find(pathParameter(yaml, "/a", "days"), DEFAULT));
        assertEquals(new Found("12", 19), find(pathParameter(yaml, "/b", "days"), DEFAULT));
        assertEquals(new Found("CLEAN", 12), find(pathParameter(yaml, "/b", "status"), ABSENT_MEANS));
        assertEquals(new Found("4", 27), find(componentParameter(yaml, "Limit"), DEFAULT));
    }

    /** A value found in the contract and its 1-based line number in the file. */
    record Found(String value, int line) {
    }

    /** A line of the contract with its 1-based number. */
    record Line(int number, String text) {
    }

    private static String contract() throws IOException {
        try (InputStream in = ContractDefaultsTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** The first match of {@code pattern} in the lines, with its line number; fails when there is none. */
    static Found find(List<Line> lines, Pattern pattern) {
        for (Line line : lines) {
            Matcher m = pattern.matcher(line.text());
            if (m.find()) {
                return new Found(m.group(1), line.number());
            }
        }
        throw new AssertionError("no " + pattern.pattern() + " in api/openapi.yaml lines "
                + (lines.isEmpty() ? "(none)" : lines.get(0).number() + "–" + lines.get(lines.size() - 1).number()));
    }

    /** The lines of the item {@code - name: <name>} inside the block of the path {@code "  <path>:"}. */
    static List<Line> pathParameter(String yaml, String path, String name) {
        List<Line> block = block(numbered(yaml), "  " + path + ":", 0);
        for (int i = 0; i < block.size(); i++) {
            String text = block.get(i).text();
            if (text.strip().equals("- name: " + name)) {
                int itemIndent = indent(text);
                int end = i + 1;
                while (end < block.size() && !endsItem(block.get(end).text(), itemIndent)) {
                    end++;
                }
                return block.subList(i, end);
            }
        }
        throw new AssertionError("no parameter " + name + " under " + path + " in api/openapi.yaml");
    }

    /** The lines of {@code components.parameters.<name>}. */
    static List<Line> componentParameter(String yaml, String name) {
        List<Line> components = block(numbered(yaml), "components:", 0);
        List<Line> parameters = block(components, "  parameters:", 0);
        return block(parameters, "    " + name + ":", 1);
    }

    /** From the line equal to {@code header} to the next non-blank line indented no deeper than it. */
    private static List<Line> block(List<Line> lines, String header, int from) {
        int start = -1;
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).text().equals(header)) {
                start = i;
                break;
            }
        }
        assertTrue(start >= 0, "no line \"" + header + "\" in api/openapi.yaml");
        int headerIndent = indent(header);
        int end = start + 1;
        while (end < lines.size()
                && (lines.get(end).text().isBlank() || indent(lines.get(end).text()) > headerIndent)) {
            end++;
        }
        return lines.subList(start, end);
    }

    private static boolean endsItem(String text, int itemIndent) {
        if (text.isBlank()) {
            return false;
        }
        int at = indent(text);
        return at < itemIndent || (at == itemIndent && text.strip().startsWith("- "));
    }

    private static List<Line> numbered(String yaml) {
        List<String> raw = yaml.lines().toList();
        return java.util.stream.IntStream.range(0, raw.size()).mapToObj(i -> new Line(i + 1, raw.get(i))).toList();
    }

    private static int indent(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }
}
